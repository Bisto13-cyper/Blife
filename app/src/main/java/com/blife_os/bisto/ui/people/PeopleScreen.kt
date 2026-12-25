package com.blife_os.bisto.ui.people

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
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
import com.blife_os.bisto.core.Ages
import com.blife_os.bisto.core.DayInput
import com.blife_os.bisto.core.DebtDirection
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.PersonCard
import java.time.LocalDate

/**
 * The people book. Every person is a block: their picture with a cloud coming out of it, their
 * name, what they are to him and what is owed between them, and their age beside the picture.
 * Tapping one opens their page.
 */
@Composable
fun PeopleScreen(
    onBack: () -> Unit,
    onOpenPerson: (Long) -> Unit,
    viewModel: PeopleViewModel = viewModel()
) {
    val people by viewModel.people.collectAsStateWithLifecycle()
    val personTags by viewModel.personTags.collectAsStateWithLifecycle()
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.people_title),
                subtitle = stringResource(R.string.people_subtitle),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onOpenPerson(0L) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.person_add)) }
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
            if (people.isEmpty()) {
                item {
                    Column(modifier = Modifier.padding(top = 24.dp)) {
                        EmptyState(
                            title = stringResource(R.string.people_empty),
                            body = stringResource(R.string.people_empty_body)
                        )
                    }
                }
            }
            items(items = people, key = { it.id }) { person ->
                val mine = debts.filter { it.personId == person.id }
                val owedToMe = mine.filter { it.direction != DebtDirection.I_OWE.name }.sumOf { it.amountMinor }
                val iOwe = mine.filter { it.direction == DebtDirection.I_OWE.name }.sumOf { it.amountMinor }
                val currency = mine.firstOrNull()?.currency ?: "EGP"
                val age = DayInput.parseIso(person.birthday)?.let { Ages.years(it, today) }
                PersonCard(
                    person = person,
                    tags = personTags.filter { it.personId == person.id },
                    owedToMeMinor = owedToMe,
                    iOweMinor = iOwe,
                    currency = currency,
                    age = age,
                    onClick = { onOpenPerson(person.id) }
                )
            }
        }
    }
}
