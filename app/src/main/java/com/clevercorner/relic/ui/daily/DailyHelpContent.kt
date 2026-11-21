package com.clevercorner.relic.ui.daily

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.clevercorner.relic.R
import com.clevercorner.relic.domain.daily.ChallengeKind
import com.clevercorner.relic.domain.daily.CorruptionStyle
import com.clevercorner.relic.ui.common.CrossGlyph
import com.clevercorner.relic.ui.common.CrossWeightNormal
import com.clevercorner.relic.ui.common.HeartGlyph
import com.clevercorner.relic.ui.common.LampGlyph
import com.clevercorner.relic.ui.common.PillFill
import com.clevercorner.relic.ui.common.PrimaryActionPill
import com.clevercorner.relic.ui.puzzle.drawCellCross
import com.clevercorner.relic.ui.puzzle.rememberBoardPalette
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * How to play, as a card the player can skim: four numbered steps, each
 * with a diagram or an icon-led legend and sentences short enough to read in
 * a breath. The last step is the day's twist; the rest never change.
 */
@Composable
internal fun DailyHelpDialog(
    kind: ChallengeKind,
    corruption: CorruptionStyle?,
    onRestart: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RelicTheme.colors
    val shape = RoundedCornerShape(24.dp)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 32.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(1.dp, colors.gold.copy(alpha = 0.6f), shape),
        ) {
            Text(
                text = stringResource(R.string.daily_help_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 8.dp),
            )
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ReadStep()
                MarkStep()
                CareStep()
                TwistStep(kind, corruption)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onRestart) {
                    Text(stringResource(R.string.daily_restart), color = colors.textSecondary)
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    PrimaryActionPill(
                        label = stringResource(R.string.daily_help_got_it),
                        onClick = onDismiss,
                        fill = PillFill.ACTION,
                        pulsing = false,
                        laurels = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadStep() {
    StepCard(1, stringResource(R.string.daily_help_read_title)) {
        Bullet(stringResource(R.string.daily_help_read_1))
        Bullet(stringResource(R.string.daily_help_read_2))
        Bullet(stringResource(R.string.daily_help_read_3))
        MiniBoardView(MiniBoard(Solved, RowClues, ColumnClues, description = R.string.daily_help_cd_basics))
    }
}

@Composable
private fun MarkStep() {
    val colors = RelicTheme.colors
    StepCard(2, stringResource(R.string.daily_help_mark_title)) {
        LegendRow(
            icon = { Box(Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)).background(colors.gold)) },
            title = stringResource(R.string.puzzle_fill),
            body = stringResource(R.string.daily_help_fill_body),
        )
        LegendRow(
            icon = { CrossGlyph(colors.textPrimary, size = 18.dp) },
            title = stringResource(R.string.puzzle_cross),
            body = stringResource(R.string.daily_help_cross_body),
        )
        Bullet(stringResource(R.string.daily_help_clear))
    }
}

@Composable
private fun CareStep() {
    val colors = RelicTheme.colors
    StepCard(3, stringResource(R.string.daily_help_care_title)) {
        LegendRow(
            icon = { HeartGlyph(colors.mistake, lit = true, size = 20.dp) },
            title = stringResource(R.string.daily_help_hearts_title),
            body = stringResource(R.string.daily_help_hearts_body),
        )
        LegendRow(
            icon = { LampGlyph(colors.gold, size = 22.dp) },
            title = stringResource(R.string.daily_help_hints_title),
            body = stringResource(R.string.daily_help_hints_body),
        )
    }
}

@Composable
private fun TwistStep(kind: ChallengeKind, corruption: CorruptionStyle?) {
    val twist = kind.presentation()
    StepCard(4, stringResource(R.string.daily_help_twist_title), trailing = { KindChip(kind) }) {
        Text(
            text = stringResource(corruption?.helpBody ?: twist.helpBody),
            style = MaterialTheme.typography.bodyMedium,
            color = RelicTheme.colors.textPrimary,
        )
        MiniBoardView(twist.diagram)
        Text(
            text = stringResource(corruption?.helpCaption ?: twist.helpCaption),
            style = MaterialTheme.typography.bodySmall,
            color = RelicTheme.colors.textSecondary,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
    }
}

/** A numbered card: a gold badge, a title, then whatever explains it. */
@Composable
private fun StepCard(
    number: Int,
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = RelicTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceVariant)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(colors.gold),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = number.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.paintOnSelected,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            trailing?.invoke()
        }
        content()
    }
}

@Composable
private fun Bullet(text: String) {
    val colors = RelicTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(colors.gold))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
    }
}

/** An icon in a small tile, with a bold name and one line of explanation. */
@Composable
private fun LegendRow(icon: @Composable () -> Unit, title: String, body: String) {
    val colors = RelicTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colors.surface),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
            )
            Text(body, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        }
    }
}

@Composable
private fun MiniBoardView(board: MiniBoard) {
    val palette = rememberBoardPalette()
    val colors = RelicTheme.colors
    val measurer = rememberTextMeasurer()
    val clue = MaterialTheme.typography.labelMedium.copy(color = palette.clueInk, textAlign = TextAlign.Center)
    val missing = clue.copy(color = palette.frame, fontStyle = FontStyle.Italic)
    val materials = DailyMaterials(colors.digSoil, colors.digStone, palette.cross)
    val columns = board.rows.first().length
    val description = stringResource(board.description)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier
                .size(GutterLeft + CellSize * columns, GutterTop + CellSize * board.rows.size)
                .semantics { contentDescription = description },
        ) {
            val cell = CellSize.toPx()
            val left = GutterLeft.toPx()
            val top = GutterTop.toPx()
            val pad = cell * 0.18f
            fun rect(x: Int, y: Int) = Rect(left + x * cell, top + y * cell, left + (x + 1) * cell, top + (y + 1) * cell)

            board.rowClues.forEachIndexed { y, text ->
                val m = measurer.measure(text, if (text == MissingClue || text == MirroredClue) missing else clue)
                drawText(m, topLeft = Offset(left - pad - m.size.width, top + y * cell + (cell - m.size.height) / 2f))
            }
            board.columnClues.forEachIndexed { x, text ->
                val m = measurer.measure(text, if (text == MissingClue || text == MirroredClue) missing else clue)
                drawText(m, topLeft = Offset(left + x * cell + (cell - m.size.width) / 2f, top - pad - m.size.height))
            }

            board.rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, ch ->
                    val r = rect(x, y)
                    when (ch) {
                        '#', 'P' -> drawRect(palette.solidFill, r.topLeft, r.size)
                        'S' -> drawSediment(r, materials, 1f)
                        else -> drawRect(palette.cell, r.topLeft, r.size)
                    }
                    if (ch == 'x' || ch == 'X') drawCellCross(r, palette.cross, CrossWeightNormal)
                    if (ch == 'P' || ch == 'X') drawPencil(r, palette.cross)
                    if (ch != 'S') {
                        drawRect(palette.gridLine, r.topLeft, Size(r.width, r.height), style = Stroke(1.dp.toPx()))
                    }
                }
            }

            board.foldAfterColumn?.let { after ->
                val x = left + after * cell
                drawLine(
                    color = palette.frame,
                    start = Offset(x, top - cell * 0.1f),
                    end = Offset(x, top + board.rows.size * cell + cell * 0.1f),
                    strokeWidth = cell * 0.08f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * 0.2f, cell * 0.14f)),
                )
            }

            board.framedRow?.let { y ->
                val frame = Rect(left, top + y * cell, left + board.rows[y].length * cell, top + (y + 1) * cell)
                drawLineFrame(frame.deflate(cell * 0.06f), cell, palette.frame)
            }
        }
    }
}

private val CellSize = 32.dp
private val GutterLeft = 36.dp
private val GutterTop = 44.dp
