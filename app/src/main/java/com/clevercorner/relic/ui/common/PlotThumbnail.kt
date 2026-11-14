package com.clevercorner.relic.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.clevercorner.relic.domain.art.MapGrid
import com.clevercorner.relic.domain.art.PlotCoord
import com.clevercorner.relic.domain.art.SourceSize
import com.clevercorner.relic.ui.art.drawArtwork
import com.clevercorner.relic.ui.art.plotArtwork

/**
 * A small crop of exactly one plot's patch, for headers and list rows.
 *
 * Reuses [plotArtwork]/[drawArtwork] — the same continuous-sampling placement
 * the puzzle board itself draws through — aimed at a thumbnail-sized
 * rectangle instead of the full board. That keeps one source of truth for
 * where a plot sits in the artwork, and it costs no extra decode: callers
 * pass in whichever [ImageBitmap] they already hold.
 */
@Composable
fun PlotThumbnail(
    artwork: ImageBitmap?,
    source: SourceSize,
    grid: MapGrid,
    plot: PlotCoord,
    placeholder: Color,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
) {
    Box(modifier.clip(shape).background(placeholder)) {
        if (artwork != null) {
            Canvas(Modifier.matchParentSize()) {
                val boardRect = Rect(Offset.Zero, Size(size.width, size.height))
                val placement = plotArtwork(source, grid, plot, boardRect)
                clipRect { drawArtwork(artwork, placement) }
            }
        }
    }
}
