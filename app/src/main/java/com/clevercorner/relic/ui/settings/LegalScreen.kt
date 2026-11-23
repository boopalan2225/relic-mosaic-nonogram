package com.clevercorner.relic.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.LaurelFlourish
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * One legal page: the Privacy Policy or the Terms of Service.
 *
 * Reads like the rest of the app on purpose. Each clause is a
 * [SettingsSection] -- the same gold-ruled card with a ribbon heading that
 * Settings and About use -- so a long page is a stack of short, scannable
 * cards rather than a wall of grey text. The words live in `legal.xml` and
 * the structure in [LegalDocument]; this file only knows how to lay one out.
 *
 * The text is plain [Text], so it scales with the system font size and is
 * read straight through by TalkBack.
 */
@Composable
internal fun LegalScreen(
    document: LegalDocument,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onHome: (() -> Unit)? = null,
) {
    val colors = RelicTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        ScreenHeader(
            title = stringResource(document.title),
            subtitle = stringResource(R.string.legal_updated),
            onBack = onBack,
            onHome = onHome,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            document.sections.forEach { section ->
                SettingsSection(stringResource(section.heading)) {
                    LegalBody(
                        text = stringResource(section.body),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    )
                }
            }

            LaurelFlourish(Modifier.padding(top = 4.dp)) {
                Text(
                    text = stringResource(R.string.legal_footer),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** What `legal.xml` starts a list item with. The only markup the legal text uses. */
private const val BULLET = "\u2022 "

/**
 * A clause's prose. Blank lines separate paragraphs; a line that starts with
 * [BULLET] becomes a list item whose wrapped lines hang under its own text
 * instead of sliding back under the dot, which a plain multi-line [Text]
 * cannot do.
 */
@Composable
private fun LegalBody(text: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        text.split("\n\n").forEach { paragraph ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                paragraph.lines().forEach { line ->
                    if (line.startsWith(BULLET)) {
                        BulletLine(line.removePrefix(BULLET))
                    } else {
                        LegalText(line)
                    }
                }
            }
        }
    }
}

@Composable
private fun BulletLine(text: String) {
    // One spoken item, without TalkBack announcing "bullet" for the dot.
    Row(Modifier.semantics(mergeDescendants = true) {}) {
        LegalText("\u2022", Modifier.width(16.dp).clearAndSetSemantics {})
        LegalText(text, Modifier.weight(1f))
    }
}

@Composable
private fun LegalText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = RelicTheme.colors.textPrimary,
        modifier = modifier,
    )
}
