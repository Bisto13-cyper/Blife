package com.blife_os.bisto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * The bar the notebook editors wear: back on the left, the title itself as the middle (it is the
 * first thing you write, so it belongs there), and whatever actions the editor needs on the right.
 *
 * The activity is edge-to-edge and this is a custom bar, not a Material TopAppBar, so nothing
 * insets it for us: Scaffold measures the topBar slot as-is and hands the content a top padding
 * of exactly this bar's height. Without the windowInsetsPadding below the row is drawn at y=0,
 * under the status bar / display cutout. The insets are applied outside the fixed 44dp row
 * height, so the touch targets keep their size on every device instead of a hardcoded margin
 * that is wrong on the next one.
 */
@Composable
fun NoteTopBar(
    title: String,
    placeholder: String,
    onTitleChange: (String) -> Unit,
    onBack: () -> Unit,
    /** Dedicated top-toolbar colour (spec §5); null keeps the theme surface. */
    containerColor: Color? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    // Foreground that stays readable on the chosen bar colour.
    val contentColor = containerColor?.let {
        Color(com.blife_os.bisto.core.Contrast.readable(
            it.toArgb().toLong() and 0xFFFFFFFFL
        ))
    } ?: MaterialTheme.colorScheme.onBackground
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerColor ?: MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
            .height(44.dp)
            .padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = contentColor)
        }
        // TextFieldValue, not a bare String: a String field resets caret/selection on every
        // keystroke round-trip, which is especially visible with RTL titles.
        var field by remember { mutableStateOf(TextFieldValue(title, TextRange(title.length))) }
        LaunchedEffect(title) {
            if (field.text != title) {
                val caret = field.selection.min.coerceIn(0, title.length)
                field = TextFieldValue(title, TextRange(caret))
            }
        }
        BasicTextField(
            value = field,
            onValueChange = { next ->
                field = next
                if (next.text != title) onTitleChange(next.text)
            },
            singleLine = true,
            textStyle = TextStyle(
                color = contentColor,
                fontSize = MaterialTheme.typography.titleMedium.fontSize,
                fontWeight = FontWeight.SemiBold
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            decorationBox = { inner ->
                if (title.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.titleMedium,
                        color = contentColor.copy(alpha = 0.7f)
                    )
                }
                inner()
            }
        )
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentColor
        ) { actions() }
    }
}
