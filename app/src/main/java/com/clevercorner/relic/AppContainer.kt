package com.clevercorner.relic

import androidx.compose.runtime.Stable
import android.content.Context
import android.content.res.Configuration
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import com.clevercorner.relic.ads.InterstitialPacer
import com.clevercorner.relic.analytics.Telemetry
import com.clevercorner.relic.analytics.describe
import com.clevercorner.relic.consent.ConsentManager
import com.clevercorner.relic.data.art.ArtImageCache
import com.clevercorner.relic.data.art.ChromeAssets
import com.clevercorner.relic.data.art.ChromeImageCache
import com.clevercorner.relic.data.art.thumbnailBudgetBytes
import com.clevercorner.relic.data.content.ContentRepository
import com.clevercorner.relic.data.games.PlayGamesSignIn
import com.clevercorner.relic.data.purchase.EntitlementSync
import com.clevercorner.relic.data.purchase.PlayBillingGateway
import com.clevercorner.relic.data.purchase.PurchaseGateway
import com.clevercorner.relic.data.purchase.SimulatedPurchaseGateway
import com.clevercorner.relic.data.purchase.UnavailablePurchaseGateway
import com.clevercorner.relic.data.save.AdFreeRepository
import com.clevercorner.relic.data.save.AndroidDeviceClock
import com.clevercorner.relic.data.save.DeviceClock
import com.clevercorner.relic.data.save.GameSaveDto
import com.clevercorner.relic.data.save.GameSaveSerializer
import com.clevercorner.relic.data.save.DailySaveRepository
import com.clevercorner.relic.data.save.InterstitialRepository
import com.clevercorner.relic.data.save.NudgeRepository
import com.clevercorner.relic.data.save.Preferences
import com.clevercorner.relic.data.save.ReviewRepository
import com.clevercorner.relic.data.save.SaveRecovery
import com.clevercorner.relic.data.save.SaveRepository
import com.clevercorner.relic.data.save.WalletRepository
import com.clevercorner.relic.data.studio.FirebaseStudioList
import com.clevercorner.relic.data.studio.StudioAppsRepository
import com.clevercorner.relic.data.studio.bundledStudioApps
import com.clevercorner.relic.nudge.NudgeCoordinator
import com.clevercorner.relic.review.ReviewPrompter
import com.clevercorner.relic.ui.catalog.CatalogStore
import com.clevercorner.relic.update.AppUpdateCoordinator
import com.clevercorner.relic.update.MockUpdateEngine
import com.clevercorner.relic.update.PlayUpdateEngine
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The object graph, assembled by hand.
 *
 * A handful of singletons and no cycles. A dependency-injection framework
 * would add a compiler plugin and a layer of indirection to solve a problem
 * this app does not have yet. If the graph ever grows teeth, revisit --
 * until then, you can read the whole thing in one screen.
 *
 * `@Stable` rather than `@Immutable`: this object holds mutable internals,
 * but the *reference* handed to composables never changes, and every piece
 * of state it exposes is observable.
 */
@Stable
class AppContainer(context: Context) {

    private val applicationContext = context.applicationContext

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * The app's long-lived IO scope, for work that must outlive any screen.
     *
     * Exposed so `RelicApplication` can get the ads SDK's synchronous init
     * off the main thread without inventing a second scope to do it in.
     */
    val background: CoroutineScope get() = scope

    private val saveFile = applicationContext.dataStoreFile(SAVE_FILE)

    /** Analytics and crash reporting behind two interfaces; see [Telemetry]. */
    val telemetry = Telemetry.create(applicationContext)

    /**
     * Consent, gathered before the first ad request and before the first
     * report. See [ConsentManager]; the form is shown from `MainActivity`,
     * which is the only thing here that owns a window.
     */
    val consent = ConsentManager(applicationContext)

    /**
     * The safety net under the save file. Built before the store it protects,
     * because the store takes it as its corruption handler.
     */
    val saveRecovery = SaveRecovery(saveFile, telemetry.crashReporter)

    private val saveStore: DataStore<GameSaveDto> = DataStoreFactory.create(
        serializer = GameSaveSerializer,
        // An unreadable save is quarantined, restored from the mirror where
        // possible, and always reported -- never silently swapped for an
        // empty game. See [SaveRecovery].
        corruptionHandler = ReplaceFileCorruptionHandler { cause -> saveRecovery.recover(cause) },
        scope = scope,
        produceFile = { saveFile },
    )

    val content = ContentRepository(applicationContext.assets)

    val artwork = ArtImageCache(
        assets = applicationContext.assets,
        // Sized to what this device can actually spare, not to one number
        // that happened to suit the phone it was written on.
        thumbnailBudgetBytes = applicationContext.thumbnailBudgetBytes(),
    )

    val chrome = ChromeImageCache(applicationContext.resources)

    /** The monotonic clock ad-free time is measured on -- see `ClockReading`. */
    val clock: DeviceClock = AndroidDeviceClock(applicationContext)

    val saves = SaveRepository(saveStore, clock)

    val dailySaves = DailySaveRepository(saveStore)

    /** The ad-free entitlement and its daily stipend. */
    val adFree = AdFreeRepository(saveStore, clock)

    /** The purse, for the small spends: refills. */
    val wallet = WalletRepository(saveStore)

    /**
     * The real till, or null in a debug build where the simulation stands in.
     * Constructing it does no work and opens no connection; the first call
     * does both.
     */
    private val billing: PlayBillingGateway? =
        if (BuildConfig.DEBUG) null else PlayBillingGateway(applicationContext)

    /**
     * Where the ad-free purchase is made.
     *
     * Release takes real money through Play. Debug simulates a successful
     * store so the whole flow can be played with without a Play Console
     * listing or a test account -- and so an emulator image with no Play
     * Services is not a dead end.
     */
    val purchases: PurchaseGateway =
        if (BuildConfig.DEBUG) SimulatedPurchaseGateway() else billing ?: UnavailablePurchaseGateway

    /**
     * Play is the authority on what the player owns; the save file is only
     * a cache of it. Null in debug, where the simulated store has nothing
     * to reconcile against. See [EntitlementSync].
     */
    val entitlements: EntitlementSync? = billing?.let {
        EntitlementSync(gateway = it, adFree = adFree, scope = scope)
    }

    val playGames = PlayGamesSignIn()

    /**
     * The studio's other apps for Settings: bundled, then Remote Config when
     * Firebase is live. See [StudioAppsRepository].
     */
    val studioApps = StudioAppsRepository(
        bundled = bundledStudioApps(applicationContext),
        ownPackage = applicationContext.packageName,
        remote = if (BuildConfig.FIREBASE_ENABLED && FirebaseApp.getApps(applicationContext).isNotEmpty()) {
            FirebaseStudioList()
        } else {
            null
        },
    )

    /** Counts finished levels and decides when the between-levels ad is due. */
    val interstitials = InterstitialPacer(
        repository = InterstitialRepository(saveStore),
        scope = scope,
        // Before the first read the switch is unknown; ads are the default, so on.
        adsEnabled = { preferences.value?.adsEnabled != false },
    )

    /** Decides when a happy player is asked to rate the app. */
    val reviews = ReviewPrompter(ReviewRepository(saveStore), telemetry.analytics, scope)

    /**
     * Every UI-facing preference, `null` only until the save file has been
     * read once. Hot for the life of the process, so any screen reads the
     * current value synchronously -- see [Preferences].
     */
    val preferences: StateFlow<Preferences?> =
        saves.preferences.stateIn(scope, SharingStarted.Eagerly, initialValue = null)

    /** The catalogue and the player's standing in it, joined once for every screen. */
    val catalog = CatalogStore(content, saves, scope)

    /** Local reminders: serverless, from a single alarm. See [NudgeCoordinator]. */
    val nudges = NudgeCoordinator(
        context = applicationContext,
        repository = NudgeRepository(saveStore),
        catalog = catalog,
        dailySaves = dailySaves,
        crashReporter = telemetry.crashReporter,
        scope = scope,
        // Before the first read the switch is unknown; reminders default to on.
        isEnabled = { preferences.value?.remindersEnabled != false },
    )

    private val _homeReady = MutableStateFlow(false)

    /**
     * App updates: the store's flexible flow, with a developer-tools mock
     * behind the same buttons. See [AppUpdateCoordinator].
     */
    val appUpdates = AppUpdateCoordinator(
        play = PlayUpdateEngine(applicationContext),
        mock = MockUpdateEngine(scope),
        scope = scope,
    )

    /**
     * True once Home can draw its first frame *complete*: preferences read,
     * catalogue joined, and Home's own artwork decoded. `MainActivity` holds
     * the splash until then, so the player goes from the splash straight to
     * a finished Home -- never to a spinner or a page assembling itself.
     */
    val homeReady: StateFlow<Boolean> = _homeReady.asStateFlow()

    init {
        studioApps.refresh()
        // One switch, two subjects: whatever the player told the consent
        // form governs ads *and* reporting. Collection starts off, so a
        // decline simply never turns it on.
        scope.launch {
            consent.canRequestAds.collect(telemetry::setCollectionEnabled)
        }
        // Keep a second copy of the last known-good save, rate-limited.
        // `conflate` plus a trailing delay is the whole throttle: every
        // intermediate value is dropped and only the newest is ever
        // mirrored, so a frantic solving session costs one extra write a
        // minute rather than one per tap.
        scope.launch {
            saveStore.data.conflate().collect { save ->
                saveRecovery.mirror(save)
                delay(MIRROR_INTERVAL_MS)
            }
        }
        // Every report can then be split by theme, ads on or off and so on.
        scope.launch { preferences.filterNotNull().collect(telemetry.analytics::describe) }
        scope.launch {
            val dark = preferences.filterNotNull().first().themeMode
                .resolvesDark(systemDark = applicationContext.isSystemInDarkMode())
            // Home's art first, for the theme actually being shown. The
            // catalogue joins concurrently (it is already running eagerly),
            // so this only waits for whichever finishes last.
            chrome.prewarm(ChromeAssets.home(dark))
            catalog.state.first { !it.isLoading }
            _homeReady.value = true
            // Then the rest, while the player reads Home. Nobody is waiting on
            // it, so it runs at background priority and stays out of the way
            // of the first screen transition.
            chrome.prewarm(ChromeAssets.beyondHome(dark), background = true)
        }
    }

    private companion object {
        const val SAVE_FILE = "relic_save.json"

        /**
         * The shortest gap between two mirror writes.
         *
         * A minute of lost work is an annoyance; the whole save is a
         * catastrophe. This buys the second at the price of the first.
         */
        const val MIRROR_INTERVAL_MS = 60_000L
    }
}

private fun Context.isSystemInDarkMode(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
