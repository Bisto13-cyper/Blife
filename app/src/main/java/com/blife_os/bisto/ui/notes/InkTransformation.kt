package com.blife_os.bisto.ui.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NoteInkMarkup

/**
 * The colour a coloured word is drawn in. It is lifted towards black or white until it can be seen
 * on the page's own ground, so the same note stays readable in the dark theme and in the light one.
 */
fun inkColor(ink: NoteInk, ground: Long = 0xFF0A0B0DL): Color =
    Color(com.blife_os.bisto.core.Contrast.adjust(ink.argb, ground))

/**
 * Hides the colour markers while writing and paints the words between them, so a note reads as
 * coloured text rather than as markup. The caret mapping keeps typing in the right place.
 */
class InkVisualTransformation(private val ground: Long = 0xFF0A0B0DL) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val source = text.text
        val runs = NoteInkMarkup.runs(source)
        val visible = StringBuilder(source.length)
        val spans = mutableListOf<AnnotatedString.Range<SpanStyle>>()
        val origToVis = IntArray(source.length + 1)
        val visToOrig = IntArray(source.length + 1)
        var vi = 0
        var runIndex = 0
        var i = 0

        while (i < source.length) {
            val run = runs.getOrNull(runIndex)
            if (run != null && i == run.markerStart) {
                for (k in run.markerStart until run.contentStart) origToVis[k] = vi
                i = run.contentStart
                continue
            }
            if (run != null && i == run.contentEnd) {
                for (k in run.contentEnd until run.markerEnd) origToVis[k] = vi
                spans += AnnotatedString.Range(
                    SpanStyle(
                        color = run.hex?.let {
                            Color(com.blife_os.bisto.core.BlifeColor.argb(it) ?: run.argb)
                        } ?: inkColor(run.ink ?: NoteInk.WHITE, ground)
                    ),
                    (vi - (run.contentEnd - run.contentStart)).coerceAtLeast(0),
                    vi,
                    ""
                )
                i = run.markerEnd
                runIndex += 1
                continue
            }
            origToVis[i] = vi
            visToOrig[vi] = i
            visible.append(source[i])
            vi += 1
            i += 1
        }
        origToVis[source.length] = vi
        visToOrig[vi] = source.length
        // Monotonic maps, as in RichText: hidden markers may hold the caret still
        // in visible coordinates, never send it backwards.
        for (i in 1..source.length) {
            if (origToVis[i] < origToVis[i - 1]) origToVis[i] = origToVis[i - 1]
        }
        for (i in 1..vi) {
            if (visToOrig[i] < visToOrig[i - 1]) visToOrig[i] = visToOrig[i - 1]
        }

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                origToVis[offset.coerceIn(0, source.length)]

            override fun transformedToOriginal(offset: Int): Int =
                visToOrig[offset.coerceIn(0, vi)]
        }
        return TransformedText(AnnotatedString(visible.toString(), spans), mapping)
    }
}
