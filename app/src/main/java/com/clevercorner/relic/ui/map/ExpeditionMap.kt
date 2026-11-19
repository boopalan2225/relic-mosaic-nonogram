package com.clevercorner.relic.ui.map

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.plotUv
import com.clevercorner.relic.domain.model.Expedition
import com.clevercorner.relic.domain.model.ExpeditionProgress
import com.clevercorner.relic.domain.model.PlotState
import com.clevercorner.relic.domain.model.plotState
import com.clevercorner.relic.ui.art.ArtPlacement
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.common.drawCheckGlyph
import com.clevercorner.relic.ui.common.rememberMotionEnabled
import com.clevercorner.relic.ui.theme.RelicColors
import com.clevercorner.relic.ui.theme.RelicTheme

/**
 * The excavation: one artwork, with everything unfinished still buried.
 *
 * The drawing order is the whole trick, and it comes straight from section 5:
 * **draw the image once, then cover what has not been restored.** Not "draw 36
 * tiles, some of them pictures". One continuous image means restored
 * neighbours cannot fail to line up, because there is nothing to line up -- it
 * is the same draw call seen through different holes.
 *
 * A plot reveals its patch **only when its puzzle is finished**. Work in
 * progress stays buried and wears the open-dig highlight instead; there is no
 * partial reveal anywhere in this screen.
 *
 * What the covers are *made of* lives in [ExcavationMaterials]; this file owns
 * the mapping from `PlotState` to treatment, and nothing else.
 *
 * Nothing here knows how big the grid is. Every radius, gutter and glyph is a
 * fraction of the measured tile, because expeditions ship as 6x6, 5x6, 4x6 and
 * whatever the next pack brings.
 */
@Composable
fun ExpeditionMap(
    expedition: Expedition,
    progress: ExpeditionProgress,
    artwork: ImageBitmap?,
    onPlotTap: (PlotCoord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val lampPhase = rememberLampPhase()
    val chroma = rememberPlotChroma(artwork, expedition.grid)

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(expedition.id) {
                    detectTapGestures { point ->
                        val placement = digPlacement(
                            source = expedition.art.size,
                            area = size.toSize(),
                            kerb = digKerbWidth(size.toSize()),
                        )
                        placement.plotAt(point, expedition.grid)?.let(onPlotTap)
                    }
                }
        ) {
            drawExcavation(
                expedition = expedition,
                progress = progress,
                artwork = artwork,
                chroma = chroma,
                colors = colors,
                staged = true,
                lampPhase = lampPhase,
            )
        }
    }
}

/**
 * The lamp over the open dig, breathing.
 *
 * Exactly one thing on this slab is allowed to move, and it is the one plot
 * the player may touch -- the same rule Home's CTA follows. Thirty-five
 * stones hold still; the invitation does not.
 *
 * Gated on [rememberMotionEnabled] so that the system-wide "remove
 * animations" switch stops it, as WCAG 2.2 SC 2.2.2 requires of anything
 * that starts by itself and never ends.
 */
@Composable
private fun rememberLampPhase(): Float {
    if (!rememberMotionEnabled()) return LampRest
    val transition = rememberInfiniteTransition(label = "dig-lamp")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(LampPeriodMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dig-lamp-phase",
    )
    return phase
}

/**
 * A non-interactive, markless rendering of the same excavation -- the exact
 * artwork-plus-covers picture [ExpeditionMap] draws, without the tap target,
 * the locks, the badges or the open-dig ring.
 *
 * Built for hero cards that want to show the player's *real* progress rather
 * than a decorative stand-in. Deliberately reuses [drawExcavation] rather
 * than a second implementation of "which plots are covered" -- and it works
 * correctly against a cheap thumbnail bitmap, not just the full-resolution
 * artwork, because every measurement here is in normalised UV space.
 */
@Composable
fun ExpeditionMapPreview(
    expedition: Expedition,
    progress: ExpeditionProgress,
    artwork: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    val colors = RelicTheme.colors
    val chroma = rememberPlotChroma(artwork, expedition.grid)

    Canvas(modifier = modifier) {
        drawExcavation(expedition, progress, artwork, chroma, colors, staged = false)
    }
}

/**
 * The whole excavation picture, in the one order it is allowed to happen:
 * artwork, then the opaque earth field, then the blocks set into it, then the
 * seams over what has been revealed, then the marks, then the trench's own
 * shade, and finally the kerb around the lip of it.
 *
 * The clip is a rounded *path*, not a rect, because rounding only the border
 * stroke would leave the corner plots' covers poking out past it.
 *
 * [staged] is the difference between the dig and a picture of the dig. The
 * real screen wants the whole set -- kerb, locks, seals, the lamp over the
 * open plot. A hero card wants the artwork and its covers and nothing else,
 * because at 120dp a kerb is most of the card and a lock is a smudge. One
 * flag rather than four, because there is only one question being asked.
 */
private fun DrawScope.drawExcavation(
    expedition: Expedition,
    progress: ExpeditionProgress,
    artwork: ImageBitmap?,
    chroma: PlotChroma?,
    colors: RelicColors,
    staged: Boolean,
    lampPhase: Float = LampRest,
) {
    // The kerb is a wall around the dig, not a border on top of it, so the
    // dig has to give up the room first.
    val kerb = if (staged) digKerbWidth(size) else 0f
    val placement = digPlacement(expedition.art.size, size, kerb)

    val metrics = TileMetrics.of(this, placement, expedition.grid.columns, expedition.grid.rows)
    val materials = DigMaterials.of(colors)
    val slab = Path().apply {
        addRoundRect(RoundRect(placement.bounds, CornerRadius(metrics.slabCorner)))
    }

    clipPath(slab) {
        if (artwork == null) {
            // Still decoding. Draw the ground, not a spinner on top of a
            // blank rectangle -- the map should feel like it is already
            // there and merely dusty.
            drawRect(
                color = materials.soil,
                topLeft = placement.origin,
                size = Size(placement.width, placement.height),
            )
        } else {
            drawArtwork(artwork, placement)
        }

        drawPlotCovers(expedition, progress, placement, metrics, materials, chroma, colors, staged, lampPhase)
        drawRestoredSeams(expedition, progress, placement, colors)
        drawTrenchShade(placement, materials)
    }

    if (staged) drawDigKerb(placement.bounds, kerb, metrics.slabCorner, materials)
    else drawPath(slab, colors.heroFrame.copy(alpha = SlabRimAlpha), style = Stroke(metrics.slabRim))
}

/**
 * Covers every plot that is not restored: earth, then a cut block sunk into
 * it, then whatever the plot's state has to say about itself.
 *
 * Two passes per plot on purpose -- see [drawSoilPatch] for why the earth has
 * to be opaque and edge-to-edge while the block is inset.
 *
 * Edges are overlapped by half a pixel: adjacent float rectangles that merely
 * touch can leave a visible hairline after rasterisation. Order matters:
 * `uvToRect` -> `inflate(0.5)` -> `deflate(gutter)`.
 */
private fun DrawScope.drawPlotCovers(
    expedition: Expedition,
    progress: ExpeditionProgress,
    placement: ArtPlacement,
    metrics: TileMetrics,
    materials: DigMaterials,
    chroma: PlotChroma?,
    colors: RelicColors,
    staged: Boolean,
    lampPhase: Float,
) {
    for (plot in expedition.grid.allPlots()) {
        val state = expedition.plotState(progress, plot)
        if (state == PlotState.RESTORED) continue

        val patch = placement.uvToRect(expedition.grid.plotUv(plot)).inflate(0.5f)
        drawSoilPatch(patch, materials, plot, chroma)

        val open = staged && state != PlotState.LOCKED
        // The open plot's block is loosened and standing a touch proud of
        // its socket; the rest are bedded flush, each at its own depth.
        //
        // A *fraction* of the bedding, not the bedding minus a bevel. The
        // subtraction went negative the moment the gutters tightened, and a
        // block inset by a negative number is a block drawn over its
        // neighbours -- which is exactly how the one plot the player may
        // touch ended up as a pale rectangle lying across four of them.
        val bedding = metrics.beddingFor(plot)
        val block = patch.deflate(if (open) bedding * OpenBlockProud else bedding)
        val corner = CornerRadius(metrics.corner)
        drawStoneBlock(
            block = block,
            corner = corner,
            materials = materials,
            metrics = metrics,
            plot = plot,
            chroma = chroma,
            lift = if (open) OpenBlockLift else 0f,
        )
        drawTesserae(patch, block, corner, materials, metrics)

        if (!staged) continue
        when (state) {
            // Nothing. Thirty-five padlocks were thirty-five captions saying
            // the same word, and the word was already being said by the one
            // plot that *does* wear a mark. A buried plot is buried; the
            // honest picture of that is undisturbed ground.
            PlotState.LOCKED -> Unit
            PlotState.AVAILABLE -> drawOpenDig(block, corner, metrics, colors, lampPhase, started = false)
            PlotState.IN_PROGRESS -> drawOpenDig(block, corner, metrics, colors, lampPhase, started = true)
            PlotState.RESTORED -> Unit // unreachable: skipped above
        }
    }

    if (!staged) return
    for (plot in expedition.grid.allPlots()) {
        if (expedition.plotState(progress, plot) != PlotState.RESTORED) continue
        drawRestoredBadge(
            patch = placement.uvToRect(expedition.grid.plotUv(plot)),
            metrics = metrics,
            colors = colors,
        )
    }
}

/**
 * The one open dig: lamplight on a loosened block.
 *
 * The halo is what carries it across a board of near-identical stones at a
 * glance; the rim is what survives when the halo is lost against a bright
 * artwork. The halo is three concentric strokes with falling alpha rather
 * than a blur -- Compose has no cheap blur on a `Canvas`, and three strokes
 * at quadratic falloff is indistinguishable from one at this radius.
 *
 * **Two golds, deliberately.** The rim is `gold`, which is a dark bronze in
 * light and a bright leaf in dark -- so it always has an edge against pale
 * stone. The lamplight is `goldSoft`, which is the *same bright value in both
 * themes* and so always has an edge against dark earth. Painting both in one
 * gold is how this ended up invisible in light: bronze glow on brown soil.
 *
 * [started] adds a single pip marking saved work, which is the only
 * difference a part-finished puzzle is allowed to make here -- the patch
 * itself stays buried until the puzzle is actually solved.
 */
private fun DrawScope.drawOpenDig(
    block: Rect,
    corner: CornerRadius,
    metrics: TileMetrics,
    colors: RelicColors,
    lampPhase: Float,
    started: Boolean,
) {
    val lamp = OpenDigHaloAlpha * (1f - LampSwing + LampSwing * lampPhase)
    for (step in HaloSteps downTo 1) {
        val spread = metrics.ring * step * HaloSpread
        val halo = block.inflate(spread)
        drawRoundRect(
            color = colors.goldSoft.copy(alpha = lamp / (step * step)),
            topLeft = halo.topLeft,
            size = halo.size,
            cornerRadius = CornerRadius(corner.x + spread),
            style = Stroke(metrics.ring * 2f),
        )
    }

    drawRoundRect(
        color = colors.goldSoft.copy(alpha = OpenDigWashAlpha),
        topLeft = block.topLeft,
        size = block.size,
        cornerRadius = corner,
    )

    // A gold frame set *onto* the block rather than a stroke around it.
    // Hugging the outline put the rim hard against the neighbouring
    // gutters, so the lit plot lost its own edge and read as a pale square
    // lying across the lattice. Pulled inboard by half its width it reads
    // as the marker it is: this one is open, and here is where to press.
    val rim = metrics.ring * OpenDigRimScale
    val frame = block.deflate(rim / 2f)
    val frameCorner = CornerRadius((corner.x - rim / 2f).coerceAtLeast(0f))
    drawRoundRect(
        color = colors.gold,
        topLeft = frame.topLeft,
        size = frame.size,
        cornerRadius = frameCorner,
        style = Stroke(rim),
    )
    // The one lit edge inside the frame. A single hairline is the whole
    // difference between a drawn rectangle and a piece of metal.
    val inner = frame.deflate(rim * 0.8f)
    drawRoundRect(
        color = colors.goldSoft.copy(alpha = OpenDigSheenAlpha),
        topLeft = inner.topLeft,
        size = inner.size,
        cornerRadius = CornerRadius((frameCorner.x - rim * 0.8f).coerceAtLeast(0f)),
        style = Stroke(metrics.hairline),
    )

    if (started) {
        drawCircle(colors.gold, metrics.pip, block.center)
    }
}

/**
 * The seal on a finished plot: a disc of oxidised bronze pressed into the
 * patch's top-right corner.
 *
 * In the corner rather than the centre because the patch is the reward. A
 * centred badge at any legible size lands on whatever the artwork put in the
 * middle of that plot -- an eye, a hand -- and twelve of them turn the
 * uncovered picture into a checklist.
 *
 * [RelicColors.plotSeal] rather than the action teal it used to wear. Half
 * this catalogue is blue-green tesserae, and a teal seal on teal mosaic is a
 * seal nobody can find; green is the one saturated colour the period owns
 * that this palette was not already spending. It does not flip with the
 * theme, and neither does the cream ring: both are read against the
 * artwork, which is the one surface a theme is not allowed to touch.
 */
private fun DrawScope.drawRestoredBadge(
    patch: Rect,
    metrics: TileMetrics,
    colors: RelicColors,
) {
    val inset = metrics.badge * BadgeInsetScale
    val center = Offset(patch.right - inset, patch.top + inset)
    // A seal is struck metal, so it gets the lighting everything else on
    // this slab gets: a shadow under it and a lit crown across the face.
    drawCircle(Color.Black.copy(alpha = SealShadowAlpha), metrics.badge * BadgeRingScale, center + Offset(0f, metrics.badge * SealDropScale))
    drawCircle(colors.onScenery, metrics.badge * BadgeRingScale, center)
    drawCircle(
        brush = Brush.linearGradient(
            listOf(lerp(colors.plotSeal, Color.White, SealCrownLift), colors.plotSeal),
            start = Offset(center.x - metrics.badge, center.y - metrics.badge),
            end = Offset(center.x + metrics.badge, center.y + metrics.badge),
        ),
        radius = metrics.badge,
        center = center,
    )
    drawCheckGlyph(center, metrics.badge * BadgeCheckScale, colors.plotSealOn)
}

/**
 * Gold seams around every revealed patch.
 *
 * Drawn per restored plot rather than as a grid across the whole slab: the
 * buried half already has earth gutters doing this job, and a hairline across
 * a locked block would just be a scratch on it.
 *
 * Gold rather than the cream it used to be. A restored patch is a piece of
 * mosaic put back, and this app already says "mosaic" in gold everywhere
 * else it says it at all -- so the seam is the grout the tesserae are set
 * in, and a finished region visibly rejoins the picture instead of merely
 * losing its cover. Cream read as a cut line; gold reads as a join.
 */
private fun DrawScope.drawRestoredSeams(
    expedition: Expedition,
    progress: ExpeditionProgress,
    placement: ArtPlacement,
    colors: RelicColors,
) {
    val stroke = 1.dp.toPx()
    for (plot in expedition.grid.allPlots()) {
        if (expedition.plotState(progress, plot) != PlotState.RESTORED) continue
        val patch = placement.uvToRect(expedition.grid.plotUv(plot))
        drawRect(
            color = colors.gold.copy(alpha = SeamAlpha),
            topLeft = patch.topLeft,
            size = patch.size,
            style = Stroke(stroke),
        )
    }
}

/**
 * The shade a hole in the ground has at its edges.
 *
 * One radial wash, transparent in the middle and dark at the rim. It is the
 * cheapest honest way to say "this is a trench, not a tray": without it the
 * slab is uniformly lit to its very corners, which nothing excavated has ever
 * been. Drawn over the artwork as well as the covers on purpose -- a restored
 * patch is at the bottom of the same hole as everything else.
 */
private fun DrawScope.drawTrenchShade(placement: ArtPlacement, materials: DigMaterials) {
    val bounds = placement.bounds
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                TrenchShadeStart to Color.Transparent,
                1f to materials.soilDeep.copy(alpha = TrenchShadeAlpha),
            ),
            center = bounds.center,
            radius = maxOf(bounds.width, bounds.height) * TrenchShadeRadius,
        ),
        topLeft = bounds.topLeft,
        size = bounds.size,
    )
}

/**
 * How far the open plot's block is raised toward the light, and how much of
 * its bedding it is lifted out of. Both are gentle: the halo and the gold
 * rim are what find this plot across the board, and a block bleached to the
 * highlight colour loses the grain that makes it stone at all.
 */
private const val OpenBlockLift = 0.15f
private const val OpenBlockProud = 0.8f

private const val SeamAlpha = 0.6f
private const val SlabRimAlpha = 0.45f
private const val OpenDigWashAlpha = 0.14f
private const val OpenDigSheenAlpha = 0.55f
private const val OpenDigHaloAlpha = 0.6f

/** The open plot's rim, as a multiple of every other stroke on the slab. */
private const val OpenDigRimScale = 1.35f

/** Concentric strokes standing in for a blur. Alpha falls as `1 / step^2`. */
private const val HaloSteps = 3

/**
 * How far each halo step stands off the block, in rings.
 *
 * Was 1.7, which put the outermost stroke most of a gutter's width into the
 * neighbouring plots. That was invisible while the gutters were wide and
 * dark; once they tightened, the lamp stopped reading as light on one stone
 * and started reading as a pale rectangle laid across four of them.
 */
private const val HaloSpread = 0.85f

/** Phase the lamp sits at when motion is off: the bright end, not the mean. */
private const val LampRest = 1f

/** How much of the halo's alpha the breath is allowed to take away. */
private const val LampSwing = 0.45f
private const val LampPeriodMillis = 1600

private const val TrenchShadeStart = 0.45f
private const val TrenchShadeRadius = 0.72f
// Was 0.42, which on a dark theme stacked a near-black vignette on top of
// earth that is already nearly black and sank the outer two rings of plots
// into the frame. The shade is there to say "this is a hole", not to be the
// loudest thing in it.
private const val TrenchShadeAlpha = 0.28f

/** The cream ring around a badge, and the check inside it, as badge multiples. */
private const val BadgeRingScale = 1.16f
private const val BadgeCheckScale = 0.92f

/** The seal's own lighting: a drop under the disc, a lit crown across it. */
private const val SealShadowAlpha = 0.3f
private const val SealDropScale = 0.22f
private const val SealCrownLift = 0.28f

/** How far the seal's centre sits in from the patch's corner, in badges. */
private const val BadgeInsetScale = 1.9f
