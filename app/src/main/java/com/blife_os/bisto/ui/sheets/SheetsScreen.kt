package com.blife_os.bisto.ui.sheets

import androidx.compose.foundation.background
import com.blife_os.bisto.ui.components.UriImage
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.SheetCodec
import com.blife_os.bisto.core.SheetColumn
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.core.SheetType
import com.blife_os.bisto.data.entity.SheetEntity
import com.blife_os.bisto.ui.components.EmptyState

/**
 * The Sheets tab: a shelf of tables. Each one opens into its own editor; the type decides what
 * the app works out on its own.
 */
@Composable
fun SheetsScreen(
    onOpenSheet: (Long) -> Unit,
    viewModel: SheetsViewModel = viewModel()
) {
    val sheets by viewModel.sheets.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.sheet_new)) }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp
            )
        ) {
            item {
                Text(
                    text = stringResource(R.string.sheets_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                )
                Text(
                    text = stringResource(R.string.sheets_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (sheets.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.sheet_empty),
                        body = stringResource(R.string.sheet_empty_body)
                    )
                }
            }
            items(items = sheets, key = { it.id }) { sheet ->
                SheetCard(sheet = sheet, onClick = { onOpenSheet(sheet.id) })
            }
        }
    }

    if (creating) {
        NewSheetDialog(
            onDismiss = { creating = false },
            onCreate = { title, type, columns ->
                viewModel.create(title, type, columns, SheetCodec.encodeBands(SheetMath.defaultBands()))
                creating = false
            }
        )
    }
}

@Composable
private fun SheetCard(sheet: SheetEntity, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
    ) {
        // The cover shows on the card in the shelf, not only inside the sheet.
        if (sheet.coverUri != null) {
            UriImage(
                uri = sheet.coverUri,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().height(110.dp)
            )
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = sheet.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            AssistChip(onClick = onClick, label = { Text(typeLabel(sheet.type)) })
        }
        val columns = SheetCodec.decodeColumns(sheet.columnsJson).map { it.name }
        if (columns.isNotEmpty()) {
            Spacer(Modifier.size(4.dp))
            Text(
                text = columns.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (sheet.note.isNotBlank()) {
            Spacer(Modifier.size(6.dp))
            Text(
                text = sheet.note,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        }
    }
}

@Composable
fun typeLabel(type: SheetType): String = when (type) {
    SheetType.SIMPLE -> stringResource(R.string.sheet_type_simple)
    SheetType.EXAMES -> stringResource(R.string.sheet_type_exames)
    SheetType.BER -> stringResource(R.string.sheet_type_ber)
}

@Composable
private fun typeDescription(type: SheetType): String = when (type) {
    SheetType.SIMPLE -> stringResource(R.string.sheet_type_simple_desc)
    SheetType.EXAMES -> stringResource(R.string.sheet_type_exames_desc)
    SheetType.BER -> stringResource(R.string.sheet_type_ber_desc)
}

@Composable
private fun NewSheetDialog(
    onDismiss: () -> Unit,
    onCreate: (String, SheetType, List<SheetColumn>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(SheetType.SIMPLE) }
    val subject = stringResource(R.string.sheet_subject)
    val exam = stringResource(R.string.sheet_exam)
    val score = stringResource(R.string.sheet_score)
    val max = stringResource(R.string.sheet_max)
    val percent = stringResource(R.string.sheet_percent)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sheet_new)) },
        text = {
            Column {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.sheet_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(12.dp))
                SheetType.entries.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (entry == type) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surface
                            )
                            .clickable { type = entry }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(
                                selected = entry == type,
                                onClick = { type = entry },
                                label = { Text(typeLabel(entry)) }
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = typeDescription(entry),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onCreate(title, type, SheetCodec.defaultColumns(type, subject, exam, score, max, percent))
                },
                enabled = title.isNotBlank()
            ) { Text(stringResource(R.string.sheet_create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
