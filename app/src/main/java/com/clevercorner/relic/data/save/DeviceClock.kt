package com.clevercorner.relic.data.save

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.clevercorner.relic.domain.model.ClockReading

/**
 * Where the app reads "now" for ad-free time. An interface so a test can wind
 * it by hand instead of waiting.
 */
fun interface DeviceClock {
    fun read(): ClockReading
}

/**
 * The real thing: the monotonic clock, plus the boot count that says which
 * boot it belongs to. See [ClockReading] for why not the calendar.
 *
 * `BOOT_COUNT` exists on every Android from API 24 and the app's floor is 26.
 * If a vendor build still fails to supply it, the reading carries -1 and
 * [com.clevercorner.relic.domain.model.PassDeadline] refuses to honour any
 * time against it: ads, never free time.
 */
class AndroidDeviceClock(private val context: Context) : DeviceClock {
    override fun read() = ClockReading(
        elapsedMs = SystemClock.elapsedRealtime(),
        bootCount = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1),
    )
}
