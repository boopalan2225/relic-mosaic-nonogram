package com.clevercorner.relic.data.purchase

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.clevercorner.relic.log.AppLog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * The ad-free product id, as listed in Play Console.
 *
 * One managed (non-consumable) in-app product. If this string and the
 * console ever disagree, the store answers "item unavailable" and the
 * paywall correctly reports that there is nothing to buy.
 */
const val AD_FREE_PRODUCT_ID = "relic_ad_free"

/**
 * Play Billing behind [PurchaseGateway].
 *
 * ## What this is responsible for, and what it is not
 *
 * It takes the money and reports what the store said. It does **not** decide
 * what the player is then entitled to -- [com.clevercorner.relic.data.save.AdFreeRepository]
 * owns that, and [EntitlementSync] is what carries an answer from here to
 * there. Keeping those apart is what lets a refund, a reinstall and a device
 * change all be the same code path.
 *
 * ## The three rules this implementation exists to honour
 *
 * 1. **Acknowledge within 72 hours.** Play automatically refunds any purchase
 *    that is never acknowledged. [acknowledge] runs on every purchase seen,
 *    whether it arrived from a live flow or from a sync at launch, which
 *    covers the case where the app was killed between paying and granting.
 * 2. **Play is the source of truth, never the save file.** The entitlement
 *    stored on disk is a cache. [queryOwnedAdFree] asks the store, and the
 *    answer wins -- which is also why a backup edited to say "ad free" does
 *    not survive a launch.
 * 3. **Never block the game on the store.** Every call fails soft: no
 *    network, no Play Store, an emulator image without Play Services, all
 *    produce [PurchaseResult.UNAVAILABLE] and a logged warning, never a
 *    crash and never a hang.
 *
 * ## Why the callbacks are wrapped by hand
 *
 * `billing-ktx` would do it, but each wrapper here resumes exactly once and
 * is driven by this class's own single-purchase state machine. Billing's
 * `PurchasesUpdatedListener` is a *global* callback, not a per-call one, so
 * an in-flight flow has to be matched up to its result regardless; owning
 * that explicitly is clearer than hiding it behind someone else's extension.
 */
class PlayBillingGateway(
    context: Context,
) : PurchaseGateway {

    private val appContext = context.applicationContext

    /** Set while a purchase flow is open, so the global listener can answer it. */
    @Volatile
    private var inFlight: CompletableDeferred<PurchaseResult>? = null

    /** One connection attempt at a time, and one product-details fetch at a time. */
    private val connectionLock = Mutex()

    private var cachedDetails: ProductDetails? = null

    @Volatile
    private var cachedPrice: String? = null

    override val priceLabel: String? get() = cachedPrice

    private val purchasesUpdated = PurchasesUpdatedListener { result, purchases ->
        val pending = inFlight
        when {
            result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null -> {
                val bought = purchases.any { it.containsAdFree() && it.isUsable() }
                pending?.complete(if (bought) PurchaseResult.PURCHASED else PurchaseResult.CANCELLED)
            }
            result.responseCode == BillingClient.BillingResponseCode.USER_CANCELED ->
                pending?.complete(PurchaseResult.CANCELLED)
            // Already owned is a success from the player's point of view:
            // they have it, they just paid for it on another device or
            // before a reinstall. The sync that follows will grant it.
            result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED ->
                pending?.complete(PurchaseResult.PURCHASED)
            else -> {
                AppLog.w(TAG) { "Purchase update failed: ${result.describe()}" }
                pending?.complete(PurchaseResult.UNAVAILABLE)
            }
        }
    }

    private val client: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(purchasesUpdated)
        // Play reconnects the service itself rather than this class owning a
        // retry loop and a backoff it would have to get right.
        .enableAutoServiceReconnection()
        .enablePendingPurchases(
            // One-time products only. There is no subscription in this app
            // and declaring one that does not exist invites a config error.
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    /**
     * Asks the store what this account owns, acknowledging anything that
     * still needs it.
     *
     * `null` means "the store did not answer" and must be treated as *no
     * information* rather than as "not owned" -- revoking an entitlement
     * because a player opened the app on a plane would be unforgivable.
     */
    suspend fun queryOwnedAdFree(): Boolean? {
        if (!ensureConnected()) return null
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()

        val (result, purchases) = suspendCoroutine { continuation ->
            var resumed = false
            runCatching {
                client.queryPurchasesAsync(params) { billingResult, list ->
                    if (!resumed) {
                        resumed = true
                        continuation.resume(billingResult to list)
                    }
                }
            }.onFailure { error ->
                AppLog.w(TAG, error) { "Could not query purchases" }
                if (!resumed) {
                    resumed = true
                    continuation.resume(serviceUnavailable() to emptyList())
                }
            }
        }
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            AppLog.w(TAG) { "Could not query purchases: ${result.describe()}" }
            return null
        }

        val owned = purchases.filter { it.containsAdFree() && it.isUsable() }
        owned.forEach { acknowledge(it) }
        return owned.isNotEmpty()
    }

    override suspend fun buyAdFree(activity: Activity): PurchaseResult {
        if (activity.isFinishing || activity.isDestroyed) return PurchaseResult.UNAVAILABLE
        if (!ensureConnected()) return PurchaseResult.UNAVAILABLE
        val details = productDetails() ?: return PurchaseResult.UNAVAILABLE

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .build()
                )
            )
            .build()

        val pending = CompletableDeferred<PurchaseResult>()
        inFlight = pending
        try {
            // Play Billing requires launchBillingFlow to run on the main thread.
            val launch = withContext(Dispatchers.Main) {
                runCatching { client.launchBillingFlow(activity, flowParams) }
                    .onFailure { AppLog.w(TAG, it) { "launchBillingFlow failed" } }
                    .getOrNull()
            }
            if (launch == null || launch.responseCode != BillingClient.BillingResponseCode.OK) {
                if (launch != null) AppLog.w(TAG) { "Could not open the store sheet: ${launch.describe()}" }
                return PurchaseResult.UNAVAILABLE
            }
            // Resolved by `purchasesUpdated`. No timeout: the player may take
            // as long as they like in Play's own sheet, and a timeout here
            // would mean charging someone whose purchase we stopped watching.
            val result = pending.await()
            if (result == PurchaseResult.PURCHASED) {
                // Belt and braces: the listener path may have raced the
                // acknowledgement, and an unacknowledged purchase is
                // auto-refunded after three days.
                queryOwnedAdFree()
            }
            return result
        } finally {
            inFlight = null
        }
    }

    /**
     * Connects if needed. Returns false when there is no usable store, which
     * is the normal state on an emulator image without Play Services.
     */
    private suspend fun ensureConnected(): Boolean = connectionLock.withLock {
        if (client.connectionState == BillingClient.ConnectionState.CONNECTED) return@withLock true

        val result: BillingResult = suspendCoroutine { continuation ->
            var resumed = false
            runCatching {
                client.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(billingResult: BillingResult) {
                        // The listener can fire again on a later reconnect; the
                        // continuation may only be resumed once.
                        if (!resumed) {
                            resumed = true
                            continuation.resume(billingResult)
                        }
                    }

                    override fun onBillingServiceDisconnected() {
                        if (!resumed) {
                            resumed = true
                            continuation.resume(
                                BillingResult.newBuilder()
                                    .setResponseCode(BillingClient.BillingResponseCode.SERVICE_DISCONNECTED)
                                    .build()
                            )
                        }
                    }
                })
            }.onFailure { error ->
                AppLog.w(TAG, error) { "Billing startConnection failed" }
                if (!resumed) {
                    resumed = true
                    continuation.resume(serviceUnavailable())
                }
            }
        }

        val connected = result.responseCode == BillingClient.BillingResponseCode.OK
        if (!connected) AppLog.w(TAG) { "Billing unavailable: ${result.describe()}" }
        connected
    }

    /** The product, fetched once and kept. Also where [priceLabel] comes from. */
    private suspend fun productDetails(): ProductDetails? {
        cachedDetails?.let { return it }

        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(AD_FREE_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            )
            .build()

        val (result, details) = suspendCoroutine { continuation ->
            var resumed = false
            runCatching {
                client.queryProductDetailsAsync(params) { billingResult, queryResult ->
                    if (!resumed) {
                        resumed = true
                        continuation.resume(billingResult to queryResult.productDetailsList)
                    }
                }
            }.onFailure { error ->
                AppLog.w(TAG, error) { "Could not query product details" }
                if (!resumed) {
                    resumed = true
                    continuation.resume(serviceUnavailable() to emptyList())
                }
            }
        }
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            AppLog.w(TAG) { "Could not fetch the product: ${result.describe()}" }
            return null
        }

        val product = details.firstOrNull { it.productId == AD_FREE_PRODUCT_ID }
        if (product == null) {
            AppLog.w(TAG) { "Play has no product '$AD_FREE_PRODUCT_ID'" }
            return null
        }
        cachedDetails = product
        // Play's own formatted price: already converted, taxed and rounded
        // for the player's country. The app never computes a price.
        cachedPrice = product.oneTimePurchaseOfferDetails?.formattedPrice
        return product
    }

    /**
     * Tells Play the purchase was honoured. Unacknowledged purchases are
     * refunded automatically after 72 hours, so this is not optional.
     */
    private suspend fun acknowledge(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        val result: BillingResult = suspendCoroutine { continuation ->
            var resumed = false
            runCatching {
                client.acknowledgePurchase(params) { billingResult ->
                    if (!resumed) {
                        resumed = true
                        continuation.resume(billingResult)
                    }
                }
            }.onFailure { error ->
                AppLog.w(TAG, error) { "Could not acknowledge a purchase" }
                if (!resumed) {
                    resumed = true
                    continuation.resume(serviceUnavailable())
                }
            }
        }
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            // Worth seeing: left unacknowledged, this purchase refunds itself.
            AppLog.w(TAG) { "Could not acknowledge a purchase: ${result.describe()}" }
        }
    }

    /** Fetches the price in the background so the paywall opens with a figure. */
    suspend fun warmPrice() {
        if (cachedPrice != null) return
        if (ensureConnected()) productDetails()
    }

    private fun Purchase.containsAdFree(): Boolean = products.contains(AD_FREE_PRODUCT_ID)

    /**
     * A purchase only counts once Play says it is paid for.
     *
     * `PENDING` is a real state -- cash at a convenience store, a parent's
     * approval -- and granting on it would hand out the product for an order
     * that may never complete. The next sync picks it up when it does.
     */
    private fun Purchase.isUsable(): Boolean = purchaseState == Purchase.PurchaseState.PURCHASED

    private companion object {
        const val TAG = "PlayBilling"

        fun BillingResult.describe(): String = "code=$responseCode ${debugMessage.orEmpty()}"

        fun serviceUnavailable(): BillingResult = BillingResult.newBuilder()
            .setResponseCode(BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE)
            .build()
    }
}
