package com.clevercorner.relic.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.common.ArtworkFitted
import com.clevercorner.relic.ui.common.labelRes
import com.clevercorner.relic.ui.common.rememberThumbnail
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * Home: brand, the expedition in progress, and one obvious way forward.
 *
 * Section 3 asks for exactly one Continue call to action. Everything else here
 * is a shortcut, styled quieter on purpose — a player returning mid-expedition
 * should not have to find the thing they were doing.
 */
@Composable
fun HomeScreen(
    viewModel: CatalogViewModel,
    onContinue: (String) -> Unit,
    onCollection: () -> Unit,
    onMuseum: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = RelicTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        if (state.isLoading) {
            CircularProgressIndicator(Modifier.align(Alignment.Center))
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "RELIC",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = MaterialTheme.typography.headlineMedium.fontSize * 0.08f,
                    ),
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.home_tagline),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }

            val current = state.current
            if (current != null) {
                val density = LocalDensity.current
                val targetPx = with(density) { 320.dp.roundToPx() }
                val image by rememberThumbnail(viewModel.artwork, current.expedition.art, targetPx)

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ArtworkFitted(
                        image = image,
                        asset = current.expedition.art,
                        placeholder = colors.plotCover,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.3f),
                    )
                    Text(
                        text = stringResource(current.category.labelRes()).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                    )
                    Text(
                        text = current.expedition.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = stringResource(R.string.map_count, current.restored, current.total),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                    LinearProgressIndicator(
                        progress = { current.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clearAndSetSemantics { },
                        color = colors.action,
                        trackColor = colors.gridLine,
                    )

                    Button(
                        onClick = { onContinue(current.expedition.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.action),
                    ) {
                        Text(
                            stringResource(
                                if (current.isStarted) R.string.home_continue
                                else R.string.home_start
                            )
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HomeShortcut(R.string.home_collection, onCollection, Modifier.weight(1f))
                HomeShortcut(R.string.home_museum, onMuseum, Modifier.weight(1f))
                HomeShortcut(R.string.home_settings, onSettings, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HomeShortcut(labelRes: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelLarge,
            color = RelicTheme.colors.textPrimary,
        )
    }
}
