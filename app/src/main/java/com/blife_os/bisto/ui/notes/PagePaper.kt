package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.core.PaperStyle

/**
 * The paper behind the words: ruled lines, a grid, dots, or nothing at all. Drawn faintly so the
 * writing always wins, and never over the text.
 */
@Composable
fun PagePaper(
    style: PaperStyle,
    colour: Color,
    modifier: Modifier = Modifier
) {
    if (style == PaperStyle.BLANK) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val step = 26.dp.toPx()
        when (style) {
            PaperStyle.RULED -> {
                var y = step
                while (y < size.height) {
                    drawLine(colour, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
            }
            PaperStyle.WIDE_RULED -> {
                val wide = step * 1.6f
                var y = wide
                while (y < size.height) {
                    drawLine(colour, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += wide
                }
            }
            PaperStyle.GRID -> {
                var y = step
                while (y < size.height) {
                    drawLine(colour, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
                var x = step
                while (x < size.width) {
                    drawLine(colour, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
            }
            PaperStyle.DOTS -> {
                var y = step
                while (y < size.height) {
                    var x = step
                    while (x < size.width) {
                        drawCircle(colour, radius = 1.6f, center = Offset(x, y))
                        x += step
                    }
                    y += step
                }
            }
            PaperStyle.BLANK -> Unit
        }
    }
}
