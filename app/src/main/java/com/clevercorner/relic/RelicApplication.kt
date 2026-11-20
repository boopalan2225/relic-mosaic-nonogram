package com.clevercorner.relic

import android.app.Application
import android.content.ComponentCallbacks2
import com.google.android.gms.ads.MobileAds
import com.clevercorner.relic.domain.model.todayEpochDay
import kotlinx.coroutines.launch

/**
 * Owns the object graph and responds to memory pressure.
 *
 * Artwork is far and away the largest thing this app holds, so when the system
 * asks for memory back, there is one obvious thing to give it.
 */
class RelicApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Play Games signs the player in by itself once initialised. Cheap and
        // documented for Application.onCreate, so no background hop like ads.
        container.playGames.initialize(this)
        // Off the main thread, explicitly.
        //
        // `MobileAds.initialize` is documented as asynchronous, and it is --
        // for the network round trip. The call itself still does a
        // meaningful amount of synchronous work before returning: reading
        // the manifest's app id, loading the ads dynamite module, and
        // touching `WebView`'s own init. That is tens to low hundreds of
        // milliseconds of `Application.onCreate`, which the system counts
        // against cold start, with no first frame drawn for any of it.
        //
        // There is nothing to wait for: `AdBanner`'s `loadAd` queues
        // correctly against an SDK that is still coming up, which is why
        // the result was already being ignored.
        container.background.launch { MobileAds.initialize(this@RelicApplication) }
        // The Daily Dig calendar starts on the day the player joined.
        container.background.launch { container.dailySaves.ensureJoined(todayEpochDay()) }
        // There is no login screen to hang a welcome bonus on, so app start
        // stands in for it. Idempotent inside the save; once per process
        // rather than once per catalogue screen opened, which is where it
        // used to run.
        container.background.launch { container.saves.grantWelcomeBonusIfNeeded() }
    }

    @Deprecated("Superseded by onTrimMemory levels, still called on older APIs")
    override fun onLowMemory() {
        super.onLowMemory()
        container.artwork.releaseAll()
        container.chrome.releaseAll()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // TRIM_MEMORY_UI_HIDDEN is the one level still worth acting on: the
        // player cannot see the artwork, so holding 6 MiB of it is pure cost.
        // The finer-grained levels are deprecated and no longer delivered
        // reliably, and onLowMemory already covers genuine pressure.
        //
        // The chrome cache is *not* dropped here, only in onLowMemory. It
        // is the thing that makes coming back from the home screen cheap,
        // and re-decoding ~24 MiB of frames to reclaim it at UI_HIDDEN would
        // trade a background saving for a visible stall on resume.
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            container.artwork.releaseFullArtwork()
        }
    }
}
