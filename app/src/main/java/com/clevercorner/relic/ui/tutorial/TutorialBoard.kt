package com.clevercorner.relic.ui.tutorial

import androidx.compose.animation.core.EaseOutBack
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.ui.common.CrossWeightNormal
import com.clevercorner.relic.ui.common.CrossWeightStrong
import com.clevercorner.relic.ui.daily.drawLineFrame
import com.clevercorner.relic.ui.puzzle.BoardPalette
import com.clevercorner.relic.ui.puzzle.asColumnText
import com.clevercorner.relic.ui.puzzle.asRowText
import com.clevercorner.relic.ui.puzzle.drawCellCross
import com.clevercorner.relic.ui.puzzle.rememberBoardPalette
import kotlin.math.PI
import kotlin.math.sin

/**
 * A lesson's board, drawn from a [TutorialScene] at whatever beat [clock]
 * says it is.
 *
 * [clock] is a [State] read **inside the draw lambda**, not here: the
 * animation redraws the canvas sixty times a second without recomposing
 * anything, which is the whole reason it is cheap enough to loop forever.
 */
@Composable
internal fun TutorialBoard(
    scene: TutorialScene,
    clock: State<Float>,
    description: String,
    modifier: Modifier = Modifier,
) {
    val palette = rememberBoardPalette()
    val measurer = rememberTextMeasurer()
    val clue = MaterialTheme.typography.titleMedium.copy(color = palette.clueInk, textAlign = TextAlign.Center)
    val ink = BoardInk(palette, measurer, clue, clue.copy(fontWeight = FontWeight.ExtraBold))
    val across = GutterLeftCells + scene.size
    val down = GutterTopCells + scene.size

    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(across / down)
            .semantics { contentDescription = description },
    ) {
        val t = clock.value
        val cell = size.width / across
        val geo = BoardGeometry(cell, left = cell * GutterLeftCells, top = cell * GutterTopCells, size = scene.size)
        val pulse = 0.5f + 0.5f * sin(t * 2f * PI.toFloat())

        drawClues(scene, geo, ink, pulse)
        drawCells(scene, geo, ink, t)
        drawGrid(geo, ink.palette)
        drawFocus(scene, geo, ink.palette, pulse)
        drawGhost(scene, geo, ink.palette, t)
        drawHintRings(scene, geo, ink.palette, t, pulse)
        drawShine(geo, ink.palette, scene.celebration(t))
        scene.fingerAt(t)?.let { drawFinger(it, geo) }
    }
}

private class BoardInk(
    val palette: BoardPalette,
    val measurer: TextMeasurer,
    val clue: TextStyle,
    val focusClue: TextStyle,
)

/** Where the squares are, in pixels. Units below are cells, so a script never mentions a pixel. */
private class BoardGeometry(val cell: Float, val left: Float, val top: Float, val size: Int) {
    val board = Rect(left, top, left + size * cell, top + size * cell)

    fun rect(x: Int, y: Int) = Rect(left + x * cell, top + y * cell, left + (x + 1) * cell, top + (y + 1) * cell)

    fun point(x: Float, y: Float) = Offset(left + x * cell, top + y * cell)
}

private fun DrawScope.drawClues(scene: TutorialScene, geo: BoardGeometry, ink: BoardInk, pulse: Float) {
    val pad = geo.cell * 0.18f
    scene.clues.rows.forEachIndexed { y, clue ->
        val lit = y == scene.focusRow
        val m = ink.measurer.measure(clue.asRowText(), if (lit) ink.focusClue else ink.clue)
        val topLeft = Offset(geo.left - pad - m.size.width, geo.top + y * geo.cell + (geo.cell - m.size.height) / 2f)
        drawClue(m, topLeft, lit, geo, ink, pulse)
    }
    scene.clues.columns.forEachIndexed { x, clue ->
        val lit = x == scene.focusColumn
        val m = ink.measurer.measure(clue.asColumnText(), if (lit) ink.focusClue else ink.clue)
        val topLeft = Offset(geo.left + x * geo.cell + (geo.cell - m.size.width) / 2f, geo.top - pad - m.size.height)
        drawClue(m, topLeft, lit, geo, ink, pulse)
    }
}

/** One clue's numbers; the one a lesson is talking about gets a pulsing gold chip behind it. */
private fun DrawScope.drawClue(
    text: TextLayoutResult,
    topLeft: Offset,
    lit: Boolean,
    geo: BoardGeometry,
    ink: BoardInk,
    pulse: Float,
) {
    if (lit) {
        val chip = Rect(topLeft, Size(text.size.width.toFloat(), text.size.height.toFloat())).inflate(geo.cell * 0.08f)
        drawRoundRect(
            color = ink.palette.frame.copy(alpha = 0.18f + 0.18f * pulse),
            topLeft = chip.topLeft,
            size = chip.size,
            cornerRadius = CornerRadius(geo.cell * 0.18f),
        )
    }
    drawText(text, topLeft = topLeft)
}

private fun DrawScope.drawCells(scene: TutorialScene, geo: BoardGeometry, ink: BoardInk, t: Float) {
    val palette = ink.palette
    for (y in 0 until scene.size) {
        for (x in 0 until scene.size) {
            val rect = geo.rect(x, y)
            drawRect(palette.cell, rect.topLeft, rect.size)
            when (scene.start[y][x]) {
                '#' -> drawFill(rect, 1f, palette.solidFill)
                'x' -> drawCellCross(rect, palette.cross, CrossWeightNormal)
            }
        }
    }
    scene.marks.forEachIndexed { index, mark ->
        val pop = scene.landed(index, t)
        if (pop == 0f) return@forEachIndexed
        val rect = geo.rect(mark.x, mark.y)
        when (mark.kind) {
            MarkKind.FILL, MarkKind.HINT -> drawFill(rect, pop, palette.solidFill)
            MarkKind.CROSS -> drawCellCross(rect, palette.cross.faded(pop), CrossWeightNormal)
            MarkKind.MISTAKE -> drawMistake(rect, pop, scene.sinceLanding(index, t), palette)
        }
    }

    val overlap = scene.overlapGlow(t)
    scene.ghost?.takeIf { overlap > 0f }?.let { run ->
        for (x in (scene.size - run.length) until run.length) {
            val rect = geo.rect(x, run.row).deflate(geo.cell * 0.12f)
            drawRoundRect(
                color = palette.frame.copy(alpha = 0.55f * overlap),
                topLeft = rect.topLeft,
                size = rect.size,
                cornerRadius = CornerRadius(geo.cell * 0.14f),
            )
        }
    }
}

/** A square dropping into place: it overshoots a hair, which is what makes it feel placed rather than switched. */
private fun DrawScope.drawFill(rect: Rect, pop: Float, color: Color) {
    val scale = 0.55f + 0.45f * EaseOutBack.transform(pop)
    val half = rect.width * scale / 2f
    drawRect(color, Offset(rect.center.x - half, rect.center.y - half), Size(half * 2f, half * 2f))
}

/** A wrong fill: red with a cut-out X, then the game withdraws it and leaves the cross a player would have drawn. */
private fun DrawScope.drawMistake(rect: Rect, pop: Float, sinceLanding: Float, palette: BoardPalette) {
    val gone = ((sinceLanding - MistakeHoldBeats) / MistakeFadeBeats).coerceIn(0f, 1f)
    if (gone < 1f) {
        drawFill(rect, pop, palette.mistake.faded(1f - gone))
        drawCellCross(rect, palette.onMistake.faded(1f - gone), CrossWeightStrong)
    }
    if (gone > 0f) drawCellCross(rect, palette.cross.faded(gone), CrossWeightNormal)
}

private fun DrawScope.drawGrid(geo: BoardGeometry, palette: BoardPalette) {
    val thin = 1.dp.toPx()
    for (i in 1 until geo.size) {
        val offset = i * geo.cell
        drawLine(palette.gridLine, Offset(geo.left + offset, geo.top), Offset(geo.left + offset, geo.board.bottom), thin)
        drawLine(palette.gridLine, Offset(geo.left, geo.top + offset), Offset(geo.board.right, geo.top + offset), thin)
    }
    drawRect(palette.rule, geo.board.topLeft, geo.board.size, style = Stroke(thin * 1.5f))
}

private fun DrawScope.drawFocus(scene: TutorialScene, geo: BoardGeometry, palette: BoardPalette, pulse: Float) {
    val color = palette.frame.copy(alpha = 0.6f + 0.4f * pulse)
    scene.focusRow?.let { row ->
        val frame = Rect(geo.left, geo.top + row * geo.cell, geo.board.right, geo.top + (row + 1) * geo.cell)
        drawLineFrame(frame.deflate(geo.cell * 0.06f), geo.cell, color)
    }
    scene.focusColumn?.let { column ->
        val frame = Rect(geo.left + column * geo.cell, geo.top, geo.left + (column + 1) * geo.cell, geo.board.bottom)
        drawLineFrame(frame.deflate(geo.cell * 0.06f), geo.cell, color)
    }
}

/** The clue's run, slid along its row to show everywhere it could be. */
private fun DrawScope.drawGhost(scene: TutorialScene, geo: BoardGeometry, palette: BoardPalette, t: Float) {
    val run = scene.ghost ?: return
    val pose = scene.ghostAt(t) ?: return
    val rect = Rect(
        left = geo.left + pose.left * geo.cell,
        top = geo.top + run.row * geo.cell,
        right = geo.left + (pose.left + run.length) * geo.cell,
        bottom = geo.top + (run.row + 1) * geo.cell,
    ).deflate(geo.cell * 0.1f)
    val corner = CornerRadius(geo.cell * 0.2f)
    drawRoundRect(palette.frame.copy(alpha = 0.3f * pose.alpha), rect.topLeft, rect.size, corner)
    drawRoundRect(palette.frame.copy(alpha = pose.alpha), rect.topLeft, rect.size, corner, style = Stroke(geo.cell * 0.07f))
}

private fun DrawScope.drawHintRings(scene: TutorialScene, geo: BoardGeometry, palette: BoardPalette, t: Float, pulse: Float) {
    scene.marks.forEachIndexed { index, mark ->
        val strength = scene.hintStrength(index, t)
        if (strength == 0f) return@forEachIndexed
        val rect = geo.rect(mark.x, mark.y)
        drawRect(palette.frame.copy(alpha = 0.28f * strength), rect.topLeft, rect.size)
        drawCircle(
            color = palette.frame.copy(alpha = strength),
            radius = geo.cell * (0.52f + 0.1f * pulse),
            center = rect.center,
            style = Stroke(geo.cell * 0.07f),
        )
    }
}

/** A band of gold light sweeping across a finished board. */
private fun DrawScope.drawShine(geo: BoardGeometry, palette: BoardPalette, progress: Float) {
    if (progress == 0f || progress == 1f) return
    val band = geo.board.width * 0.3f
    val centre = geo.board.left - band + (geo.board.width + band * 2f) * progress
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, palette.frame.copy(alpha = 0.6f), Color.Transparent),
            startX = centre - band,
            endX = centre + band,
        ),
        topLeft = geo.board.topLeft,
        size = geo.board.size,
    )
}

/** A fingertip: a soft disc that squeezes and sends out a ripple when it touches down. */
private fun DrawScope.drawFinger(finger: Finger, geo: BoardGeometry) {
    val centre = geo.point(finger.x, finger.y)
    val radius = geo.cell * 0.32f * (1f - 0.2f * finger.pressed)
    val ink = Color(FingerInk)
    drawCircle(ink.copy(alpha = 0.35f * finger.alpha), radius, centre)
    drawCircle(Color.White.copy(alpha = 0.9f * finger.alpha), radius, centre, style = Stroke(geo.cell * 0.05f))
    if (finger.pressed > 0f) {
        drawCircle(
            Color.White.copy(alpha = 0.5f * finger.pressed * finger.alpha),
            radius + geo.cell * 0.3f * (1f - finger.pressed),
            centre,
            style = Stroke(geo.cell * 0.04f),
        )
    }
}

private fun Color.faded(by: Float): Color = copy(alpha = alpha * by)

// Dark enough to read on the pale board sheet, with a white rim to read on the dark one.
private const val FingerInk = 0xFF202020

private const val MistakeHoldBeats = 0.8f
private const val MistakeFadeBeats = 0.25f

// Gutters in cells: room for "1 1 1" on the left and three stacked digits above.
private const val GutterLeftCells = 1.5f
private const val GutterTopCells = 1.8f
