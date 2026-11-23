package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.catalog.CatalogViewModel
import com.clevercorner.relic.ui.common.LaurelFlourish
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.RelicWordmark
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.theme.RelicTheme
import java.time.LocalDate

/**
 * What Relic is, how it plays, and who made it.
 *
 * Laid out as the game itself is: a hero that shows the idea (a puzzle that
 * digs itself up), then the same gold-ruled cards Settings uses for the
 * detail, then a flourish to end on a note instead of blank paper.
 *
 * Nothing here is typed in twice. The collection counts come from the live
 * catalogue, the rules' numbers from the game's own constants, and the
 * version from [com.clevercorner.relic.BuildConfig] -- so adding an
 * expedition or retuning a reward cannot leave this page quietly wrong.
 *
 * Privacy Policy and Terms of Service stay in Settings, beside the other
 * legal rows. Linking them here as well would be two entry points to keep
 * in step for no extra reader.
 */
@Composable
fun AboutScreen(
    viewModel: CatalogViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onHome: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val facts = remember(state) { state.toAboutFacts(LocalDate.now().toEpochDay()) }
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RelicTheme.colors.background),
    ) {
        ScreenHeader(title = stringResource(R.string.about_title), onBack = onBack, onHome = onHome)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            RelicWordmark()
            AboutHeroCard()
            // Absent, not zeroed, until the catalogue has loaded: a row of
            // "0 expeditions" is a lie the player would actually read.
            facts?.let { CollectionSection(it) }
            MuseumSection(facts?.museumFact)
            HowADigWorksSection()
            FieldNotesSection()
            DailyTwistsSection()
            facts?.let { WorldsSection(it.worlds) }
            GoodToKnowSection()
            AboutFooter(onRate = { openPlayStoreListing(context) })
        }
    }
}

@Composable
private fun AboutFooter(onRate: () -> Unit) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        PrimaryActionPill(
            label = stringResource(R.string.settings_rate),
            onClick = onRate,
            pulsing = false,
            // The closing flourish below carries the laurels; two pairs
            // stacked a few dp apart would be a wedding invitation.
            laurels = false,
            modifier = Modifier.fillMaxWidth(),
        )
        LaurelFlourish {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.settings_footer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.about_credit),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
            }
        }
    }
}
