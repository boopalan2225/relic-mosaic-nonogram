package com.clevercorner.relic.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.clevercorner.relic.BuildConfig
import com.clevercorner.relic.R
import com.clevercorner.relic.ui.common.FrameWidth
import com.clevercorner.relic.ui.common.HeroCardCorner
import com.clevercorner.relic.ui.common.goldFrame
import com.clevercorner.relic.ui.common.heroSurfaceGradient
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.theme.RelicTheme
import kotlinx.coroutines.delay

/**
 * The About screen's centrepiece: a tiny nonogram that solves itself.
 *
 * It is the whole game in one glance -- numbers down the side, squares
 * filling in, a picture appearing -- so a first-time reader understands
 * what Relic is before they read a word. The clues are **computed** from
 * the picture ([MosaicPicture]), never typed in, so changing the amphora
 * for something else cannot leave a wrong number on screen.
 *
 * It honours the system "remove animations" switch like every other
 * flourish in the app: with motion off, the picture is simply already
 * dug. Tapping it digs it again.
 */
@Composable
internal fun MiniNonogram(picture: MosaicPicture, modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(if (motion) 0f else 1f) }
    var round by remember { mutableIntStateOf(0) }

    LaunchedEffect(round, motion) {
        if (!motion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        // Let the screen transition finish first; a dig that starts while
        // the page is still sliding in is a dig nobody watched.
        delay(StartDelayMillis)
        progress.animateTo(1f, tween(DigMillis, easing = LinearEasing))
    }

    val description = stringResource(R.string.about_hero_cd)
    val replayLabel = stringResource(R.string.about_hero_replay)
    val panel = RoundedCornerShape(PanelCorner)
    val maxColumnRuns = picture.columnClues.maxOf { it.size }
    val clueStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp)

    Column(
        modifier = modifier
            .clip(panel)
            .background(colors.heroOnSurface.copy(alpha = PanelWashAlpha), panel)
            .clickable(onClickLabel = replayLabel) { round++ }
            // The clue digits are decoration for a screen reader; what it
            // needs is one sentence and the replay action.
            .clearAndSetSemantics {
                contentDescription = description
                onClick(label = replayLabel) {
                    round++
                    true
                }
            }
            .padding(PanelPadding),
    ) {
        Row {
            Spacer(Modifier.width(RowClueWidth))
            picture.columnClues.forEach { clue ->
                Column(
                    modifier = Modifier.width(CellSize).height(ClueLine * maxColumnRuns),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    clue.forEach { run ->
                        Box(Modifier.height(ClueLine), contentAlignment = Alignment.Center) {
                            Text(run.toString(), style = clueStyle, color = colors.heroOnSurfaceMuted)
                        }
                    }
                }
            }
        }
        Row {
            Column(Modifier.width(RowClueWidth)) {
                picture.rowClues.forEach { clue ->
                    Box(
                        modifier = Modifier.fillMaxWidth().height(CellSize).padding(end = 6.dp),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Text(clue.joinToString(" "), style = clueStyle, color = colors.heroOnSurfaceMuted)
                    }
                }
            }
            Canvas(Modifier.size(CellSize * picture.width, CellSize * picture.height)) {
                val cell = CellSize.toPx()
                val gap = CellGap.toPx()
                val corner = CornerRadius(CellCorner.toPx())
                val squares = picture.width * picture.height
                // Read here, in the draw phase, so each animation frame
                // repaints the grid without recomposing anything.
                val sweep = progress.value * (squares + WaveTail)
                for (row in 0 until picture.height) {
                    for (column in 0 until picture.width) {
                        val topLeft = Offset(column * cell + gap, row * cell + gap)
                        val size = Size(cell - gap * 2, cell - gap * 2)
                        drawRoundRect(
                            color = colors.heroOnSurface.copy(alpha = EmptyCellAlpha),
                            topLeft = topLeft,
                            size = size,
                            cornerRadius = corner,
                        )
                        if (picture.isFilled(row, column)) {
                            val reached = ((sweep - (row * picture.width + column)) / WaveTail).coerceIn(0f, 1f)
                            if (reached > 0f) {
                                drawRoundRect(
                                    color = colors.gold.copy(alpha = reached),
                                    topLeft = topLeft,
                                    size = size,
                                    cornerRadius = corner,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The top card: what Relic is, the puzzle that shows it, and the version.
 *
 * Cut from the same material and ruled in the same gold as Home's hero card,
 * so the two read as one family.
 */
@Composable
internal fun AboutHeroCard(modifier: Modifier = Modifier) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(HeroCardCorner)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(heroSurfaceGradient(), shape)
            .border(FrameWidth, goldFrame(), shape)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.titleLarge,
            color = colors.heroOnSurface,
            textAlign = TextAlign.Center,
        )
        MiniNonogram(AmphoraPicture)
        Text(
            text = stringResource(R.string.about_hero_blurb),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.heroOnSurfaceMuted,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            style = MaterialTheme.typography.labelMedium,
            color = colors.gold,
            modifier = Modifier
                .border(1.dp, colors.gold.copy(alpha = VersionRuleAlpha), RoundedCornerShape(percent = 50))
                .padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

/**
 * A picture as rows of text -- `X` is a filled square, anything else is
 * empty -- plus the clues that picture implies.
 *
 * The clues are derived, exactly as the real puzzles' are: the length of
 * every run of filled squares along a row or a column. An empty line reads
 * `0`, which is the nonogram convention.
 */
internal class MosaicPicture(private val rows: List<String>) {
    val height: Int = rows.size
    val width: Int = rows.first().length

    init {
        require(rows.all { it.length == width }) { "Every row of a picture must be the same width" }
    }

    fun isFilled(row: Int, column: Int): Boolean = rows[row][column] == FilledMark

    val rowClues: List<List<Int>> = List(height) { row ->
        runLengths(List(width) { column -> isFilled(row, column) })
    }

    val columnClues: List<List<Int>> = List(width) { column ->
        runLengths(List(height) { row -> isFilled(row, column) })
    }
}

private fun runLengths(line: List<Boolean>): List<Int> {
    val runs = mutableListOf<Int>()
    var run = 0
    for (filled in line) {
        if (filled) {
            run++
        } else if (run > 0) {
            runs += run
            run = 0
        }
    }
    if (run > 0) runs += run
    return runs.ifEmpty { listOf(0) }
}

private const val FilledMark = 'X'

/** The first Relic ever dug: a two-handled vessel, in nine by nine. */
private val AmphoraPicture = MosaicPicture(
    listOf(
        "..XXXXX..",
        "...XXX...",
        "...XXX...",
        ".XXXXXXX.",
        "XXXXXXXXX",
        "X.XXXXX.X",
        "..XXXXX..",
        "...XXX...",
        "..XXXXX..",
    ),
)

private const val StartDelayMillis = 450L
private const val DigMillis = 2_400

/** How many squares the "freshly dug" wave trails behind the digger. */
private const val WaveTail = 6f

private const val PanelWashAlpha = 0.06f
private const val EmptyCellAlpha = 0.12f
private const val VersionRuleAlpha = 0.6f

private val CellSize = 22.dp
private val CellGap = 1.5.dp
private val CellCorner = 4.dp
private val ClueLine = 12.dp
private val RowClueWidth = 36.dp
private val PanelCorner = 16.dp
private val PanelPadding = 10.dp
