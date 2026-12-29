package com.blife_os.bisto.ui.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.blife_os.bisto.core.Contrast
import com.blife_os.bisto.core.LineKind
import com.blife_os.bisto.core.RichText
import com.blife_os.bisto.core.SpanKind

/** The colours the editor draws with, worked out once per page from the theme. */
data class EditorColours(
    val text: Color,
    val muted: Color,
    val accent: Color,
    val highlight: Color,
    val code: Color,
    val ground: Long
)

/**
 * Draws the note as it reads: headings are big, quotes lean, checkboxes become boxes, links are
 * links, and the markers that make them happen are hidden while the caret still lands in the right
 * place.
 */
class RichEditorTransformation(private val colours: EditorColours) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val rendered = RichText.render(text.text)
        val spans = mutableListOf<AnnotatedString.Range<SpanStyle>>()

        for (line in rendered.lines) {
            val style = when (line.kind) {
                LineKind.HEADING1 -> SpanStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold)
                LineKind.HEADING2 -> SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold)
                LineKind.HEADING3 -> SpanStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                LineKind.QUOTE -> SpanStyle(fontStyle = FontStyle.Italic, color = colours.muted)
                LineKind.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, background = colours.code)
                LineKind.CHECK_DONE -> SpanStyle(textDecoration = TextDecoration.LineThrough, color = colours.muted)
                LineKind.DIVIDER -> SpanStyle(color = colours.muted)
                LineKind.TABLE -> SpanStyle(fontFamily = FontFamily.Monospace, background = colours.code)
                else -> null
            }
            if (style != null && line.end > line.start) {
                spans += AnnotatedString.Range(style, line.start, line.end, "")
            }
        }

        for (span in rendered.spans) {
            val style = when (span.kind) {
                SpanKind.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
                SpanKind.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
                SpanKind.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
                SpanKind.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
                SpanKind.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, background = colours.code)
                // The toggle marker glyph only holds the chevron's place in the text; the
                // editor draws the real, tappable, rotating chevron over it (BlockPage).
                SpanKind.TOGGLE_MARKER -> SpanStyle(color = Color.Transparent)
                SpanKind.HIGHLIGHT -> SpanStyle(background = colours.highlight)
                SpanKind.LINK -> SpanStyle(color = colours.accent, textDecoration = TextDecoration.Underline)
                SpanKind.INK -> SpanStyle(
                    color = Color(
                        // An exact colour he picked is drawn as picked; palette
                        // ink is lifted until it can be seen on this ground.
                        span.inkHex?.let { com.blife_os.bisto.core.BlifeColor.argb(it) }
                            ?: Contrast.adjust(
                                span.ink?.argb
                                    ?: (colours.text.toArgb().toLong() and 0xFFFFFFFFL),
                                colours.ground
                            )
                    )
                )
            }
            spans += AnnotatedString.Range(style, span.start, span.end, "")
        }

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                rendered.origToVisible[offset.coerceIn(0, text.text.length)]

            override fun transformedToOriginal(offset: Int): Int =
                rendered.visibleToOrig[offset.coerceIn(0, rendered.visibleToOrig.size - 1)]
        }
        return TransformedText(AnnotatedString(rendered.text, spans), mapping)
    }
}
