package com.clevercorner.relic.data.purchase

import com.clevercorner.relic.data.save.AdFreeRepository
import com.clevercorner.relic.log.AppLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps the stored entitlement honest against the store.
 *
 * ## Why this is a separate object
 *
 * Three situations that look different to a player are the same thing here:
 *
 * - **Reinstall or new device.** The save is empty, Play says the account
 *   owns the product, so it is granted. That is "restore purchases", with
 *   no button to find and no support email to write.
 * - **Refund or chargeback.** Play stops listing the purchase, so it is
 *   revoked and the ads come back.
 * - **A tampered save.** A backup edited to claim the entitlement is
 *   corrected on the next launch, because the file was never the authority.
 *
 * ## The one rule that matters
 *
 * **Silence is not a "no".** `queryOwnedAdFree()` returns `null` when the
 * store could not be reached, and that case must change nothing. A player
 * on a plane, behind a captive portal, or on an emulator image without Play
 * Services keeps exactly what they paid for. Only a store that actually
 * answered can revoke anything.
 */
class EntitlementSync(
    private val gateway: PlayBillingGateway,
    private val adFree: AdFreeRepository,
    private val scope: CoroutineScope,
) {

    /**
     * Reconciles once, in the background. Safe to call on every foreground:
     * when the answer matches what is already stored, nothing is written.
     */
    fun sync() {
        scope.launch {
            try {
                val ownedByStore = gateway.queryOwnedAdFree()
                if (ownedByStore == null) {
                    AppLog.i(TAG) { "Store did not answer; leaving the entitlement alone" }
                    return@launch
                }

                val ownedLocally = adFree.owned.first()
                when {
                    ownedByStore && !ownedLocally -> {
                        AppLog.i(TAG) { "Store says owned; granting" }
                        adFree.grant()
                    }
                    !ownedByStore && ownedLocally -> {
                        AppLog.i(TAG) { "Store says not owned; revoking" }
                        adFree.revoke()
                    }
                    // Agreement. Deliberately no write: this runs on every
                    // foreground, and a no-op write would still rewrite the
                    // whole save document.
                    else -> Unit
                }

                // While connected anyway, fetch the price so the paywall opens
                // with a real figure instead of blank.
                gateway.warmPrice()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                AppLog.w(TAG, error) { "Entitlement sync failed" }
            }
        }
    }

    private companion object {
        const val TAG = "EntitlementSync"
    }
}
