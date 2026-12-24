package com.blife_os.bisto.ui.notes

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.PageDefaults
import com.blife_os.bisto.core.PageField
import com.blife_os.bisto.core.PageNav
import com.blife_os.bisto.core.PageOverrides
import com.blife_os.bisto.core.PageSeparator
import com.blife_os.bisto.core.PaperStyle
import com.blife_os.bisto.core.TextInk

/**
 * The page's own settings, opened from the page itself.
 *
 * Every setting says whether it is inherited from the document or chosen for this page, and every
 * one of them can be put back to inherited with one tap - which is what makes "this page is
 * different" a safe thing to do.
 */
@Composable
fun PageSettingsContent(
    overrides: PageOverrides,
    defaults: PageDefaults.Document,
    onOverride: (PageField, String?) -> Unit,
    onDefaults: ((PageDefaults.Document) -> PageDefaults.Document) -> Unit,
    modifier: Modifier = Modifier
) {
    val overridden = PageDefaults.overridden(overrides)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = stringResource(R.string.page_settings_this_page),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = stringResource(R.string.page_settings_inherit_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(10.dp))

        SettingRow(
            title = stringResource(R.string.page_paper),
            inherited = PageField.PAPER !in overridden,
            onReset = { onOverride(PageField.PAPER, null) }
        ) {
            PaperStyle.entries.forEach { paper ->
                FilterChip(
                    selected = overrides.paper == paper.key,
                    onClick = { onOverride(PageField.PAPER, paper.key) },
                    label = { Text(stringResource(paperLabel(paper))) }
                )
            }
        }

        SettingRow(
            title = stringResource(R.string.page_text_colour),
            inherited = PageField.INK !in overridden,
            onReset = { onOverride(PageField.INK, null) }
        ) {
            TextInk.entries.take(6).forEach { ink ->
                FilterChip(
                    selected = overrides.ink == ink.key,
                    onClick = { onOverride(PageField.INK, ink.key) },
                    label = { Text(ink.key) }
                )
            }
        }

        SettingRow(
            title = stringResource(R.string.page_font_size),
            inherited = PageField.SIZE !in overridden,
            onReset = { onOverride(PageField.SIZE, null) }
        ) {
            listOf(14f, 16f, 18f, 20f, 24f).forEach { size ->
                FilterChip(
                    selected = overrides.fontSp == size,
                    onClick = { onOverride(PageField.SIZE, size.toString()) },
                    label = { Text("${size.toInt()}") }
                )
            }
        }

        SettingRow(
            title = stringResource(R.string.page_lettering),
            inherited = PageField.FONT !in overridden,
            onReset = { onOverride(PageField.FONT, null) }
        ) {
            listOf("sans" to R.string.page_font_sans, "serif" to R.string.page_font_serif, "mono" to R.string.page_font_mono)
                .forEach { (key, label) ->
                    FilterChip(
                        selected = overrides.font == key,
                        onClick = { onOverride(PageField.FONT, key) },
                        label = { Text(stringResource(label)) }
                    )
                }
        }

        Spacer(Modifier.size(14.dp))
        Text(
            text = stringResource(R.string.page_settings_defaults),
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = stringResource(R.string.page_settings_defaults_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.page_nav), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(PageNav.HORIZONTAL to R.string.page_nav_horizontal, PageNav.VERTICAL to R.string.page_nav_vertical)
                .forEach { (nav, label) ->
                    FilterChip(
                        selected = defaults.nav == nav,
                        onClick = { onDefaults { it.copy(nav = nav) } },
                        label = { Text(stringResource(label)) }
                    )
                }
        }
        Spacer(Modifier.size(8.dp))
        Text(stringResource(R.string.page_separator), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                PageSeparator.VERTICAL to R.string.page_separator_vertical,
                PageSeparator.HORIZONTAL to R.string.page_separator_horizontal,
                PageSeparator.NONE to R.string.page_separator_none
            ).forEach { (separator, label) ->
                FilterChip(
                    selected = defaults.separator == separator,
                    onClick = { onDefaults { it.copy(separator = separator) } },
                    label = { Text(stringResource(label)) }
                )
            }
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    inherited: Boolean,
    onReset: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(
                text = stringResource(if (inherited) R.string.page_inherited else R.string.page_overridden),
                style = MaterialTheme.typography.labelSmall,
                color = if (inherited) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary
            )
            if (!inherited) {
                TextButton(onClick = onReset) { Text(stringResource(R.string.page_reset)) }
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) { content() }
    }
}

private fun paperLabel(paper: PaperStyle): Int = when (paper) {
    PaperStyle.BLANK -> R.string.paper_blank
    PaperStyle.RULED -> R.string.paper_ruled
    PaperStyle.WIDE_RULED -> R.string.paper_wide_ruled
    PaperStyle.GRID -> R.string.paper_grid
    PaperStyle.DOTS -> R.string.paper_dots
}
