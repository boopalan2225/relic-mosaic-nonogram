package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Identity, version and credits. Nothing else.
 *
 * Privacy Policy and Terms of Service used to live here as inactive rows;
 * they moved to the About section of `SettingsScreen.kt` itself, one tap
 * closer and flat like every other legal/help row there, rather than one
 * level deeper under a screen titled "About". This screen is left with
 * exactly what belongs on it: who made this, what version it is, and the
 * one piece of credit the doc asks for.
 *
 * Version/build read from [BuildConfig] rather than `PackageManager` --
 * both describe the exact same `defaultConfig` values, and the generated
 * constant needs no try/catch for a package that can never fail to resolve
 * from inside itself.
 */
@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onHome: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenHeader(title = stringResource(R.string.about_title), onBack = onBack, onHome = onHome)

        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.about_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )

            Text(
                text = stringResource(R.string.about_artwork_title).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 12.dp),
            )
            Text(
                text = stringResource(R.string.settings_about_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}
