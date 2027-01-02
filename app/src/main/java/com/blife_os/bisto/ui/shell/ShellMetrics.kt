package com.blife_os.bisto.ui.shell

import androidx.compose.ui.unit.dp

/**
 * The shell's own measurements, in one place.
 *
 * The bottom bar is 64dp of content with 20dp of headroom above it and 4dp below, and it adds the
 * navigation-bar inset itself. Screens used to guess this number (72, 90, 96), which is why content
 * was squeezed at the bottom on some phones and floated on others: the guess was never the bar's
 * real height. Anything that has to clear the bar now asks here instead.
 */
object ShellMetrics {

    /** The bar's own content height, without the system inset. */
    val BarContent = 64.dp

    /** Headroom above the bar's content, inside the bar. */
    val BarHeadroom = 20.dp

    /** The bar's footprint on a phone with no navigation-bar inset. */
    val BarFootprint = BarContent + BarHeadroom + 4.dp

    /** What a floating action button needs so it sits above the bar rather than on it. */
    val FabClearance = BarFootprint + 16.dp
}
