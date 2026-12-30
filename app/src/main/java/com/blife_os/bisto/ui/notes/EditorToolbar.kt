package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.blife_os.bisto.R

/**
 * The bottom editing toolbar: writing tools only. Page navigation, the page label and the
 * settings gear live in the top bar, so they are not parameters here and a stored selection
 * that still contains them (or the old code tool) is filtered by
 * [com.blife_os.bisto.core.EditorToolbarModel.editingOnly]. It scrolls sideways rather than
 * growing a second row; heading, alignment and text colour open a panel above it. Buttons
 * whose formatting is in effect at the caret (or whose panel is open) draw active.
 */
@Composable
fun EditorToolbar(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onColour: () -> Unit,
    onHeading: () -> Unit,
    onBullet: () -> Unit,
    onNumber: () -> Unit,
    onCheck: () -> Unit,
    onQuote: () -> Unit,
    onAlign: () -> Unit,
    onHighlight: () -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit = {},
    onStrike: () -> Unit,
    onDivider: () -> Unit,
    onTable: () -> Unit,
    onToggle: () -> Unit,
    onIndent: () -> Unit = {},
    onOutdent: () -> Unit = {},
    onBlock: () -> Unit,
    onImage: () -> Unit,
    actions: List<com.blife_os.bisto.core.EditorAction> = com.blife_os.bisto.core.EditorToolbarModel.notesDefault,
    activeActions: Set<com.blife_os.bisto.core.EditorAction> = emptySet(),
    /** Compact density from Notes settings: a shorter strip with smaller glyphs. */
    compact: Boolean = false,
    /** Glyph size from Toolbar settings; null keeps the density default. */
    iconSizeSp: Int? = null,
    /** Bottom-toolbar surface colour (§6); null keeps the theme surface. */
    containerColor: androidx.compose.ui.graphics.Color? = null,
    modifier: Modifier = Modifier
) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 38.dp else 52.dp)
            .background(containerColor ?: MaterialTheme.colorScheme.surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        val contentColor = containerColor?.let {
            androidx.compose.ui.graphics.Color(
                com.blife_os.bisto.core.Contrast.readable(
                    it.toArgb().toLong() and 0xFFFFFFFFL
                )
            )
        } ?: MaterialTheme.colorScheme.onSurface
        androidx.compose.runtime.CompositionLocalProvider(
            LocalToolbarContentColor provides contentColor
        ) {
        com.blife_os.bisto.core.EditorToolbarModel.editingOnly(actions).forEach { action ->
            when (action) {
                com.blife_os.bisto.core.EditorAction.COLOUR ->
                    ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onColour, tint = MaterialTheme.colorScheme.primary)
                com.blife_os.bisto.core.EditorAction.HEADING -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onHeading)
                com.blife_os.bisto.core.EditorAction.BULLET -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onBullet)
                com.blife_os.bisto.core.EditorAction.NUMBER -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onNumber)
                com.blife_os.bisto.core.EditorAction.CHECK -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onCheck)
                com.blife_os.bisto.core.EditorAction.QUOTE -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onQuote)
                com.blife_os.bisto.core.EditorAction.ALIGN -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onAlign)
                com.blife_os.bisto.core.EditorAction.HIGHLIGHT -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onHighlight)
                com.blife_os.bisto.core.EditorAction.BOLD -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onBold, weight = FontWeight.Bold)
                com.blife_os.bisto.core.EditorAction.ITALIC -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onItalic, weight = FontWeight.Normal)
                com.blife_os.bisto.core.EditorAction.UNDERLINE -> ToolButton(
                    action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16,
                    description = actionDescription(action),
                    active = action in activeActions,
                    onClick = onUnderline,
                    decoration = androidx.compose.ui.text.style.TextDecoration.Underline
                )
                com.blife_os.bisto.core.EditorAction.STRIKE -> ToolButton(
                    action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16,
                    description = actionDescription(action),
                    active = action in activeActions,
                    onClick = onStrike,
                    weight = FontWeight.SemiBold,
                    decoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                )
                com.blife_os.bisto.core.EditorAction.DIVIDER -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onDivider)
                com.blife_os.bisto.core.EditorAction.TABLE -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onTable)
                com.blife_os.bisto.core.EditorAction.TOGGLE -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onToggle)
                com.blife_os.bisto.core.EditorAction.INDENT -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onIndent)
                com.blife_os.bisto.core.EditorAction.OUTDENT -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onOutdent)
                com.blife_os.bisto.core.EditorAction.BLOCK -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onBlock)
                com.blife_os.bisto.core.EditorAction.IMAGE -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onImage)
                com.blife_os.bisto.core.EditorAction.UNDO -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onUndo, enabled = canUndo)
                com.blife_os.bisto.core.EditorAction.REDO -> ToolButton(action.glyph, glyphSp = iconSizeSp ?: if (compact) 13 else 16, description = actionDescription(action), active = action in activeActions, onClick = onRedo, enabled = canRedo)
                // Filtered out by editingOnly: page controls and the gear are top-bar
                // controls, there is no code-block tool in the writing toolbar, and
                // the manual link tool was removed — links are recognised as typed.
                com.blife_os.bisto.core.EditorAction.PREV,
                com.blife_os.bisto.core.EditorAction.NEXT,
                com.blife_os.bisto.core.EditorAction.ADD,
                com.blife_os.bisto.core.EditorAction.CODE,
                com.blife_os.bisto.core.EditorAction.LINK,
                com.blife_os.bisto.core.EditorAction.STYLE -> Unit
            }
        }
        }
    }
}

private val LocalToolbarContentColor =
    compositionLocalOf { androidx.compose.ui.graphics.Color.Unspecified }

@Composable
private fun ToolButton(
    label: String,
    glyphSp: Int = 15,
    description: String = label,
    active: Boolean = false,
    onClick: () -> Unit,
    tint: androidx.compose.ui.graphics.Color = LocalToolbarContentColor.current,
    weight: FontWeight = FontWeight.SemiBold,
    enabled: Boolean = true,
    decoration: androidx.compose.ui.text.style.TextDecoration? = null
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer
                else androidx.compose.ui.graphics.Color.Transparent
            )
            .semantics {
                contentDescription = description
                selected = active
            }
    ) {
        Text(
            text = label,
            color = if (enabled) tint else tint.copy(alpha = 0.35f),
            fontSize = glyphSp.sp,
            fontWeight = weight,
            textDecoration = decoration
        )
    }
}

/** TalkBack name for each glyph tool (Phase 9 accessibility pass). */
@Composable
private fun actionDescription(action: com.blife_os.bisto.core.EditorAction): String =
    stringResource(
        when (action) {
            com.blife_os.bisto.core.EditorAction.COLOUR -> R.string.a11y_editor_colour
            com.blife_os.bisto.core.EditorAction.HEADING -> R.string.a11y_editor_heading
            com.blife_os.bisto.core.EditorAction.BULLET -> R.string.a11y_editor_bullet
            com.blife_os.bisto.core.EditorAction.NUMBER -> R.string.a11y_editor_number
            com.blife_os.bisto.core.EditorAction.CHECK -> R.string.a11y_editor_check
            com.blife_os.bisto.core.EditorAction.QUOTE -> R.string.a11y_editor_quote
            com.blife_os.bisto.core.EditorAction.ALIGN -> R.string.a11y_editor_align
            com.blife_os.bisto.core.EditorAction.CODE -> R.string.a11y_editor_code
            com.blife_os.bisto.core.EditorAction.HIGHLIGHT -> R.string.a11y_editor_highlight
            com.blife_os.bisto.core.EditorAction.BOLD -> R.string.a11y_editor_bold
            com.blife_os.bisto.core.EditorAction.ITALIC -> R.string.a11y_editor_italic
            com.blife_os.bisto.core.EditorAction.UNDERLINE -> R.string.a11y_editor_underline
            com.blife_os.bisto.core.EditorAction.STRIKE -> R.string.a11y_editor_strike
            com.blife_os.bisto.core.EditorAction.LINK -> R.string.a11y_editor_link
            com.blife_os.bisto.core.EditorAction.DIVIDER -> R.string.a11y_editor_divider
            com.blife_os.bisto.core.EditorAction.TABLE -> R.string.a11y_editor_table
            com.blife_os.bisto.core.EditorAction.TOGGLE -> R.string.a11y_editor_toggle
            com.blife_os.bisto.core.EditorAction.INDENT -> R.string.a11y_editor_indent
            com.blife_os.bisto.core.EditorAction.OUTDENT -> R.string.a11y_editor_outdent
            com.blife_os.bisto.core.EditorAction.BLOCK -> R.string.a11y_editor_block
            com.blife_os.bisto.core.EditorAction.IMAGE -> R.string.a11y_editor_image
            com.blife_os.bisto.core.EditorAction.PREV -> R.string.a11y_editor_prev
            com.blife_os.bisto.core.EditorAction.NEXT -> R.string.a11y_editor_next
            com.blife_os.bisto.core.EditorAction.ADD -> R.string.a11y_editor_add_page
            com.blife_os.bisto.core.EditorAction.UNDO -> R.string.a11y_undo
            com.blife_os.bisto.core.EditorAction.REDO -> R.string.a11y_redo
            com.blife_os.bisto.core.EditorAction.STYLE -> R.string.a11y_editor_style
        }
    )
