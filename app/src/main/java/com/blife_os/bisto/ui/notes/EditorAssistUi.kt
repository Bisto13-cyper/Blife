package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.EditorCommandDef
import com.blife_os.bisto.core.EditorCommands
import com.blife_os.bisto.core.EntityKind
import com.blife_os.bisto.core.MentionCandidate
import com.blife_os.bisto.core.MentionPreview

/**
 * The slash-command and @-mention menus (Advanced Editor Upgrade Phase 2).
 *
 * Both menus are anchored in the editor's bottom bar, directly above the
 * toolbar and keyboard: typing keeps going into the block (the keyboard
 * never closes), the query the writer already typed is the filter, and a
 * tap executes. Back/Escape dismisses without touching the text.
 */

@Composable
fun commandNameRes(id: String): Int = when (id) {
    "bold" -> R.string.cmd_bold_name
    "italic" -> R.string.cmd_italic_name
    "underline" -> R.string.cmd_underline_name
    "strike" -> R.string.cmd_strike_name
    "highlight" -> R.string.cmd_highlight_name
    "color" -> R.string.cmd_color_name
    "heading1" -> R.string.cmd_heading1_name
    "heading2" -> R.string.cmd_heading2_name
    "heading3" -> R.string.cmd_heading3_name
    "text" -> R.string.cmd_text_name
    "bullet" -> R.string.cmd_bullet_name
    "number" -> R.string.cmd_number_name
    "todo" -> R.string.cmd_todo_name
    "quote" -> R.string.cmd_quote_name
    "align" -> R.string.cmd_align_name
    "toggle" -> R.string.cmd_toggle_name
    "divider" -> R.string.cmd_divider_name
    "table" -> R.string.cmd_table_name
    "image" -> R.string.cmd_image_name
    "block" -> R.string.cmd_block_name
    "mention" -> R.string.cmd_mention_name
    "undo" -> R.string.cmd_undo_name
    "redo" -> R.string.cmd_redo_name
    "help" -> R.string.cmd_help_name
    else -> R.string.editor_commands_title
}

@Composable
fun commandDescRes(id: String): Int = when (id) {
    "bold" -> R.string.cmd_bold_desc
    "italic" -> R.string.cmd_italic_desc
    "underline" -> R.string.cmd_underline_desc
    "strike" -> R.string.cmd_strike_desc
    "highlight" -> R.string.cmd_highlight_desc
    "color" -> R.string.cmd_color_desc
    "heading1" -> R.string.cmd_heading1_desc
    "heading2" -> R.string.cmd_heading2_desc
    "heading3" -> R.string.cmd_heading3_desc
    "text" -> R.string.cmd_text_desc
    "bullet" -> R.string.cmd_bullet_desc
    "number" -> R.string.cmd_number_desc
    "todo" -> R.string.cmd_todo_desc
    "quote" -> R.string.cmd_quote_desc
    "align" -> R.string.cmd_align_desc
    "toggle" -> R.string.cmd_toggle_desc
    "divider" -> R.string.cmd_divider_desc
    "table" -> R.string.cmd_table_desc
    "image" -> R.string.cmd_image_desc
    "block" -> R.string.cmd_block_desc
    "mention" -> R.string.cmd_mention_desc
    "undo" -> R.string.cmd_undo_desc
    "redo" -> R.string.cmd_redo_desc
    "help" -> R.string.cmd_help_desc
    else -> R.string.editor_commands_title
}

@Composable
fun mentionKindLabel(kind: EntityKind): String = stringResource(
    when (kind) {
        EntityKind.NOTE -> R.string.related_kind_note
        EntityKind.IDEA -> R.string.related_kind_idea
        EntityKind.SHEET -> R.string.related_kind_sheet
        EntityKind.PERSON -> R.string.related_kind_person
        EntityKind.PROJECT -> R.string.related_kind_project
        EntityKind.ROADMAP -> R.string.related_kind_roadmap
        EntityKind.THEME -> R.string.related_kind_theme
        else -> R.string.editor_mention_title
    }
)

@Composable
fun SlashCommandMenu(
    commands: List<EditorCommandDef>,
    onPick: (EditorCommandDef) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 264.dp)
            .verticalScroll(rememberScrollState())
    ) {
        if (commands.isEmpty()) {
            Text(
                text = stringResource(R.string.editor_commands_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 10.dp)
            )
        }
        commands.forEach { def ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onPick(def) }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = def.iconKey,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(width = 36.dp, height = 24.dp)
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(commandNameRes(def.id)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(commandDescRes(def.id)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "/" + def.id,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun MentionMenu(
    /** Null while the writer is still choosing a section. */
    kind: EntityKind?,
    kinds: List<EntityKind>,
    candidates: List<MentionCandidate>,
    onPickKind: (EntityKind) -> Unit,
    onBackToSections: () -> Unit,
    onPick: (MentionCandidate) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 264.dp)
            .verticalScroll(rememberScrollState())
    ) {
        if (kind == null) {
            Text(
                text = stringResource(R.string.editor_mention_pick_section),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            kinds.forEach { option ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPickKind(option) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "@",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(width = 36.dp, height = 24.dp)
                    )
                    Text(
                        text = mentionKindLabel(option),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBackToSections) {
                    Text(stringResource(R.string.editor_mention_pick_section))
                }
                Text(
                    text = mentionKindLabel(kind),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (candidates.isEmpty()) {
                Text(
                    text = stringResource(R.string.editor_mention_none),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            candidates.forEach { candidate ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(candidate) }
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "@",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(width = 36.dp, height = 24.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = candidate.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (candidate.subtitle.isNotBlank()) {
                            Text(
                                text = candidate.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/** /help: one entry per registry command, generated from the registry. */
@Composable
fun CommandHelpContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = stringResource(R.string.editor_help_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = stringResource(R.string.editor_help_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(12.dp))
        EditorCommands.helpEntries().forEach { entry ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(vertical = 3.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(commandNameRes(entry.commandId)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(commandDescRes(entry.commandId)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = entry.usage,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/**
 * Mention preview, about half the screen (height from settings): the
 * target's current title and body, with Open Original handing the
 * reference to the app's existing related-item navigation.
 */
@Composable
fun MentionPreviewContent(
    preview: MentionPreview?,
    heightFraction: Float,
    onOpenOriginal: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(heightFraction)
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        if (preview == null) {
            Text(
                text = stringResource(R.string.editor_mention_preview),
                style = MaterialTheme.typography.titleMedium
            )
            return@Column
        }
        Text(
            text = mentionKindLabel(preview.ref.kind),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.size(4.dp))
        if (preview.unavailable) {
            Text(
                text = stringResource(R.string.editor_mention_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            return@Column
        }
        Text(
            text = preview.title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        if (preview.subtitle.isNotBlank()) {
            Text(
                text = preview.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.size(10.dp))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            if (preview.colors.isNotEmpty()) {
                // A theme preview shows its actual colours as swatches
                // with hex values, in paint order.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    preview.colors.forEach { hex ->
                        val argb = com.blife_os.bisto.core.BlifeColor
                            .argb(hex)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (argb != null) Color(argb)
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(8.dp)
                                    )
                            )
                            Text(
                                text = hex,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme
                                    .colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.size(10.dp))
            }
            if (preview.body.isNotBlank()) {
                Text(
                    text = preview.body,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        if (onOpenOriginal != null) {
            TextButton(onClick = onOpenOriginal) {
                Text(
                    stringResource(
                        if (preview.ref.kind == EntityKind.THEME) {
                            R.string.editor_mention_open_theme
                        } else {
                            R.string.editor_mention_open_original
                        }
                    )
                )
            }
        }
    }
}
