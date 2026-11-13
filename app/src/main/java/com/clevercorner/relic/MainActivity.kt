package com.clevercorner.relic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.ui.RelicNavHost
import com.clevercorner.relic.ui.theme.RelicTheme
import com.clevercorner.relic.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as RelicApplication).container

        setContent {
            val themeMode by container.saves.themeMode
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)

            RelicTheme(themeMode = themeMode) {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    RelicNavHost(
                        container = container,
                        themeMode = themeMode,
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }
}
