package com.clevercorner.relic.ui.tutorial

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.LampGlyph
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.common.ScreenHeader
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlinx.coroutines.launch

/**
 * How to play, as short lessons the player can swipe through: first what a
 * nonogram is and how to read one, then how Relic plays it.
 *
 * Every lesson is a little board that plays itself (see [TutorialScene]),
 * with a caption that follows the action, so the rules are *watched*
 * rather than read. The words on the page are the same lesson in text, for
 * anyone who has switched animations off or would rather read.
 *
 * It is a screen of its own, not a dialog like the Daily Dig's help: it
 * teaches the whole game -- the puzzle too, for players who have never met
 * a nonogram -- and that deserves the room and a Back button.
 */
@Composable
fun TutorialScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onHome: (() -> Unit)? = null,
) {
    val pager = rememberPagerState { TutorialLessons.size }
    val scope = rememberCoroutineScope()
    val onLast = pager.currentPage == TutorialLessons.lastIndex

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RelicTheme.colors.background),
    ) {
        ScreenHeader(title = stringResource(R.string.settings_how_to_play), onBack = onBack, onHome = onHome)

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            LessonPage(
                lesson = TutorialLessons[page],
                number = page + 1,
                playing = pager.currentPage == page,
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PageDots(count = TutorialLessons.size, current = pager.currentPage)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!onLast) {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.tutorial_skip), color = RelicTheme.colors.textSecondary)
                    }
                }
                PrimaryActionPill(
                    label = stringResource(if (onLast) R.string.tutorial_start else R.string.tutorial_next),
                    onClick = {
                        if (onLast) onBack() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    },
                    fill = PillFill.ACTION,
                    pulsing = onLast,
                    laurels = false,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LessonPage(lesson: Lesson, number: Int, playing: Boolean) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(
                R.string.tutorial_step_of,
                stringResource(lesson.part.label),
                number,
                TutorialLessons.size,
            ),
            style = MaterialTheme.typography.labelLarge,
            color = colors.textSecondary,
        )
        LessonStage(lesson, playing, Modifier.widthIn(max = StageMaxWidth))
        Text(
            text = stringResource(lesson.title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(lesson.body),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        lesson.tip?.let { Tip(stringResource(it)) }
    }
}

/** A side note under a lesson: the thing you would only find out by accident. */
@Composable
private fun Tip(text: String) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceVariant)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LampGlyph(colors.gold, size = 20.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
    }
}

/** Where you are in the set. Decorative: the "Step 2 of 5" above it already says so aloud. */
@Composable
private fun PageDots(count: Int, current: Int) {
    val colors = RelicTheme.colors
    Row(
        modifier = Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val width = animateDpAsState(if (index == current) 24.dp else 8.dp, label = "dot").value
            Box(
                Modifier
                    .width(width)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(if (index == current) colors.gold else colors.textSecondary.copy(alpha = 0.35f)),
            )
        }
    }
}

// Narrow enough that a lesson with a tip still fits a tall phone without the tip peeking out under the footer.
private val StageMaxWidth = 320.dp
