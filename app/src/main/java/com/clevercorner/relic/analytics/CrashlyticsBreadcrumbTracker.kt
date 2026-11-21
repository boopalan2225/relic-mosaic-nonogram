package com.clevercorner.relic.analytics

import com.clevercorner.relic.crash.CrashKeys
import com.clevercorner.relic.crash.CrashReporter

/**
 * Replays analytics events as Crashlytics breadcrumbs.
 *
 * A crash report with "opened the map, hit out-of-lives on plot 4, watched an
 * ad" attached is far easier to reproduce than one without. Wiring it as a
 * sink means no call site ever logs twice.
 */
class CrashlyticsBreadcrumbTracker(private val reporter: CrashReporter) : AnalyticsTracker {

    override fun log(event: AnalyticsEvent) {
        reporter.log(if (event.params.isEmpty()) event.name else "${event.name} ${event.params}")

        // Breadcrumbs are history; keys are "where the player was when it
        // went wrong", so they only ever hold the latest value.
        KEYED_PARAMS.forEach { (param, key) ->
            event.params[param]?.let { reporter.setKey(key, it.toString()) }
        }
    }

    private companion object {
        val KEYED_PARAMS = mapOf(
            Params.SCREEN_NAME to CrashKeys.SCREEN,
            Params.EXPEDITION_ID to CrashKeys.EXPEDITION,
            Params.PLOT_INDEX to CrashKeys.PLOT,
            Params.MODE to CrashKeys.MODE,
        )
    }
}
