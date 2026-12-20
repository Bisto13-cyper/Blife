package com.blife_os.bisto.ui.roadmap

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.blife_os.bisto.R
import com.blife_os.bisto.ui.components.BlifeTopBar

/**
 * Roadmap is his idea and he has not described it yet, so this page says exactly that and does
 * nothing else. No invented feature, no placeholder data.
 */
@Composable
fun RoadmapScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.side_roadmap),
                subtitle = stringResource(R.string.roadmap_subtitle),
                onBack = onBack
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Text(
                text = stringResource(R.string.roadmap_empty_title),
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.roadmap_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
