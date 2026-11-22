package com.clevercorner.relic.data.purchase

import com.clevercorner.relic.domain.model.AdFreePerks
import kotlinx.coroutines.delay

/** How a purchase attempt ended. */
enum class PurchaseResult {
    /** Paid and confirmed. The caller may now grant the entitlement. */
    PURCHASED,

    /** The player backed out. Not an error; say nothing. */
    CANCELLED,

    /** There is no store to buy from right now. Say so, plainly. */
    UNAVAILABLE,
}

/**
 * The seam between the game and whoever takes the money.
 *
 * Everything above this interface -- the paywall, the entitlement, the
 * perks -- is real and finished. Everything below it is the part that needs
 * a Play Console listing and API keys, so it is one small interface:
 * when billing is connected, a Play Billing implementation replaces the two
 * below and nothing else in the app changes.
 *
 * ### What a real implementation must also do
 *
 * Beyond [buyAdFree]: on every launch, ask the store what the player owns and
 * call `AdFreeRepository.grant()` / `revoke()` to match. That one sync is
 * what makes "restore purchases", reinstalls and refunds work without a
 * button.
 */
interface PurchaseGateway {

    /**
     * The price as the button should show it, in the player's own currency
     * -- or `null` when the store has not told us.
     *
     * Never a guess. A real implementation returns Play's
     * `ProductDetails.oneTimePurchaseOfferDetails.formattedPrice`, which is
     * already converted, taxed and rounded for the player's Play country. The
     * app holds no price and no currency of its own; the prices live in Play
     * Console. The paywall drops the figure when this is `null` rather than
     * show a dollar amount to someone who pays in rupees.
     */
    val priceLabel: String?

    /** Runs the whole purchase flow for the ad-free product. */
    suspend fun buyAdFree(): PurchaseResult
}

/**
 * Debug builds: pretends the store said yes, after a believable pause.
 *
 * Exists so the paywall, the instant switch to an ad-free app, and the
 * perks can all be exercised before billing is connected. Never wired into
 * a release build -- see `AppContainer.purchases`.
 */
class SimulatedPurchaseGateway : PurchaseGateway {
    override val priceLabel: String? = AdFreePerks.PlaceholderPrice

    override suspend fun buyAdFree(): PurchaseResult {
        delay(SimulatedStoreMillis)
        return PurchaseResult.PURCHASED
    }
}

/**
 * Release builds until billing is connected: there is nothing to buy from.
 *
 * Failing closed is the point. The alternative -- granting the entitlement
 * anyway -- would ship a free ad-free tier the first time someone built a
 * release variant and forgot this was a stand-in.
 */
object UnavailablePurchaseGateway : PurchaseGateway {
    override val priceLabel: String? = null

    override suspend fun buyAdFree(): PurchaseResult = PurchaseResult.UNAVAILABLE
}

private const val SimulatedStoreMillis = 1_200L
