package com.blife_os.bisto.ui.review

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.R
import com.blife_os.bisto.core.ReviewTask
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.SectionHeader

@Composable
fun ReviewScreen(onBack: () -> Unit, viewModel: ReviewViewModel = viewModel()) {
    val review by viewModel.review.collectAsStateWithLifecycle()
    val summary = review

    // Resolved here, in composable scope: the LazyColumn content is not a composable context.
    val doneTitle = stringResource(R.string.review_done)
    val missedTitle = stringResource(R.string.review_missed)
    val openTitle = stringResource(R.string.review_open)
    val rolledTitle = stringResource(R.string.review_rolled)
    val tomorrowTitle = stringResource(R.string.review_tomorrow)

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.review_title),
                subtitle = stringResource(R.string.review_subtitle),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 24.dp
            )
        ) {
            when {
                summary == null -> item {
                    EmptyState(
                        title = stringResource(R.string.review_title),
                        body = stringResource(R.string.review_loading)
                    )
                }

                !summary.hasAnything -> item {
                    EmptyState(
                        title = stringResource(R.string.review_nothing_title),
                        body = stringResource(R.string.review_nothing_body)
                    )
                }

                else -> {
                    section(doneTitle, summary.done)
                    section(missedTitle, summary.missed)
                    section(openTitle, summary.stillOpen)
                    section(rolledTitle, summary.rolled)
                    section(tomorrowTitle, summary.tomorrow)
                }
            }

            item {
                Spacer(Modifier.size(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(onClick = viewModel::closeDay) {
                        Text(stringResource(R.string.close_day))
                    }
                    OutlinedButton(onClick = viewModel::refresh) {
                        Text(stringResource(R.string.review_refresh))
                    }
                }
            }
        }
    }
}

private fun LazyListScope.section(title: String, tasks: List<ReviewTask>) {
    item(key = "header-$title") {
        SectionHeader("$title · ${tasks.size}")
    }
    if (tasks.isEmpty()) {
        item(key = "empty-$title") {
            Text(
                text = "—",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }
    } else {
        tasks.forEach { task ->
            item(key = "$title-${task.id}") {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
        }
    }
}
