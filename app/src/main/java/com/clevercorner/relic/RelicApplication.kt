package com.clevercorner.relic

import android.app.Application
import android.content.ComponentCallbacks2
import com.google.android.gms.ads.MobileAds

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
        // Fire-and-forget: the callback only matters for diagnostics, and an
        // ad slot that initialises a moment after first paint is normal --
        // AdBanner's own loadAd call does not wait on this finishing.
        MobileAds.initialize(this)
    }

    @Deprecated("Superseded by onTrimMemory levels, still called on older APIs")
    override fun onLowMemory() {
        super.onLowMemory()
        container.artwork.releaseAll()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // TRIM_MEMORY_UI_HIDDEN is the one level still worth acting on: the
        // player cannot see the artwork, so holding 6 MiB of it is pure cost.
        // The finer-grained levels are deprecated and no longer delivered
        // reliably, and onLowMemory already covers genuine pressure.
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            container.artwork.releaseFullArtwork()
        }
    }
}
