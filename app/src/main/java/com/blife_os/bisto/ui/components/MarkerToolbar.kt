package com.blife_os.bisto.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ListStyle

/**
 * The list-marker toolbar shared by the idea and note editors: the three bullets, decimal numbers
 * and Roman numerals, with the number the writer wants to start from.
 */
@Composable
fun MarkerToolbar(
    startNumber: Int,
    onStartNumber: (Int) -> Unit,
    onMarker: (ListStyle) -> Unit
) {
    Column {
        Text(
            text = stringResource(R.string.ideas_style).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MarkerButton("•") { onMarker(ListStyle.DOT) }
            MarkerButton("°") { onMarker(ListStyle.RING) }
            MarkerButton("٭") { onMarker(ListStyle.STAR) }
            MarkerButton("1.") { onMarker(ListStyle.NUMBER) }
            MarkerButton("I.") { onMarker(ListStyle.ROMAN) }
            MarkerButton("a.") { onMarker(ListStyle.LOWER_ALPHA) }
            MarkerButton("A.") { onMarker(ListStyle.UPPER_ALPHA) }
            MarkerButton("أ.") { onMarker(ListStyle.ARABIC_ALPHA) }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.ideas_start_at),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(8.dp))
            OutlinedTextField(
                value = startNumber.toString(),
                onValueChange = { text ->
                    val parsed = text.filter { it.isDigit() }.take(3).toIntOrNull()
                    onStartNumber(parsed?.coerceAtLeast(1) ?: 1)
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(84.dp)
            )
            Spacer(Modifier.size(12.dp))
            Text(
                text = stringResource(R.string.ideas_start_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MarkerButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(2.dp),
        contentAlignment = Alignment.Center
    ) {
        TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
        }
    }
}
