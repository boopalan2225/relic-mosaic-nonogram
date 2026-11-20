package com.clevercorner.relic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.ui.RelicNavHost
import com.clevercorner.relic.ui.common.ProvideRewardedAds
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Transparent system bars. Home paints a sky behind the status bar
        // and a stone pathway behind the gesture bar; a scrim at either end
        // would cut the scene off with a grey stripe.
        enableEdgeToEdge()

        val container = (application as RelicApplication).container
        container.playGames.checkSignedIn(this)

        setContent {
            val themeMode by container.saves.themeMode
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val adsEnabled by container.saves.adsEnabled
                .collectAsStateWithLifecycle(initialValue = true)

            RelicTheme(themeMode = themeMode) {
                SystemBarIcons(dark = RelicTheme.isDark)

                // One rewarded-ad controller for the whole app, stocked in
                // the background, so a dialog opens with its ad already
                // in hand instead of fetching it in front of the player.
                ProvideRewardedAds(enabled = adsEnabled) {
                    // No Scaffold. Every screen below either insets itself or
                    // deliberately bleeds past the bars -- see RelicNavHost.
                    RelicNavHost(
                        container = container,
                        themeMode = themeMode,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/**
 * Tints the status and gesture bar glyphs to suit the resolved theme.
 *
 * Driven by Relic's own theme rather than the system's, because the user can
 * force Light while the phone is in Dark. Both bars sit on the app's own
 * painting, so the clock follows the paint, not the OS.
 */
@androidx.compose.runtime.Composable
private fun SystemBarIcons(dark: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return

    SideEffect {
        val window = (view.context as android.app.Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
