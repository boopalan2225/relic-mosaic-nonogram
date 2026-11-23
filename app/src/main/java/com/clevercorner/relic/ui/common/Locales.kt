package com.clevercorner.relic.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/**
 * The locale the UI is currently in, for formatting dates and weekday names.
 *
 * Read from the Configuration, which is what changes when the player changes
 * language, so whatever formats with it recomposes. `Locale.getDefault()` in
 * a composable does not: nothing tells Compose it moved.
 */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]
