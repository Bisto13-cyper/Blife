package com.blife_os.bisto.ui.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.blife_os.bisto.core.NoteInk
import com.blife_os.bisto.core.NoteInkMarkup

fun inkColor(ink: NoteInk): Color = when (ink) {
    NoteInk.RED -> Color(0xFFE4574F)
    NoteInk.GREEN -> Color(0xFF4CB782)
    NoteInk.BLUE -> Color(0xFF5B8DEF)
    NoteInk.AMBER -> Color(0xFFE7B24B)
    NoteInk.PURPLE -> Color(0xFF9B7BE0)
    NoteInk.ORANGE -> Color(0xFFE8863C)
}

/**
 * Hides the colour markers while writing and paints the words between them, so a note reads as
 * coloured text rather than as markup. The caret mapping keeps typing in the right place.
 */
class InkVisualTransformation : VisualTransformation {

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
                    SpanStyle(color = inkColor(run.ink)),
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

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                origToVis[offset.coerceIn(0, source.length)]

            override fun transformedToOriginal(offset: Int): Int =
                visToOrig[offset.coerceIn(0, vi)]
        }
        return TransformedText(AnnotatedString(visible.toString(), spans), mapping)
    }
}
