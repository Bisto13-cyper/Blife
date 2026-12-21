package com.blife_os.bisto.ui.debts

import android.app.Application
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.DebtDirection
import com.blife_os.bisto.core.DebtLedger
import com.blife_os.bisto.core.DebtLine
import com.blife_os.bisto.core.SheetMath
import com.blife_os.bisto.data.entity.DebtEntity
import com.blife_os.bisto.data.entity.PersonEntity
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

class DebtsViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).sideRepository

    val debts: StateFlow<List<DebtEntity>> = repository.observeDebts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val people: StateFlow<List<PersonEntity>> = repository.observePeople()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(personId: Long?, name: String, amountMinor: Long, direction: DebtDirection, note: String) {
        viewModelScope.launch { repository.addDebt(personId, name, amountMinor, direction, note) }
    }

    fun toggleSettled(debt: DebtEntity) {
        viewModelScope.launch { repository.updateDebt(debt.copy(settled = !debt.settled)) }
    }

    fun delete(debt: DebtEntity) {
        viewModelScope.launch { repository.deleteDebt(debt) }
    }
}

/** Both directions of every debt, and who is behind each one. */
@Composable
fun DebtsScreen(
    onBack: () -> Unit,
    viewModel: DebtsViewModel = viewModel()
) {
    val debts by viewModel.debts.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }

    val open = remember(debts) { debts.filterNot { it.settled } }
    val lines = remember(open) {
        open.map {
            DebtLine(
                person = it.personName,
                direction = if (it.direction == DebtDirection.I_OWE.name) DebtDirection.I_OWE else DebtDirection.OWED_TO_ME,
                amountMinor = it.amountMinor
            )
        }
    }
    val summary = remember(lines) { DebtLedger.summary(lines) }
    val perPerson = remember(lines) { DebtLedger.perPerson(lines) }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.side_debts),
                subtitle = stringResource(R.string.debts_subtitle),
                onBack = onBack
            )
        },
        containerColor = Color.Transparent,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.debt_add)) }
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.debts_owed_to_me),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DebtLedger.format(summary.owedToMeMinor),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.debts_i_owe),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DebtLedger.format(summary.iOweMinor),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.debts_net),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = DebtLedger.format(summary.netMinor),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
            if (debts.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.debts_empty),
                        body = stringResource(R.string.debts_empty_body)
                    )
                }
            }
            items(items = debts, key = { it.id }) { debt ->
                val direction = if (debt.direction == DebtDirection.I_OWE.name) DebtDirection.I_OWE else DebtDirection.OWED_TO_ME
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = debt.settled, onCheckedChange = { viewModel.toggleSettled(debt) })
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = debt.personName,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = DebtLedger.format(debt.amountMinor, debt.currency),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (direction == DebtDirection.I_OWE) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = stringResource(
                                if (direction == DebtDirection.I_OWE) R.string.debt_i_owe_them
                                else R.string.debt_they_owe_me
                            ) + " · " + debt.date.format(DateTimeFormatter.ofPattern("d MMM")),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (debt.note.isNotBlank()) {
                            Text(
                                text = debt.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val personNet = perPerson[debt.personName]
                        if (personNet != null) {
                            Text(
                                text = stringResource(R.string.debts_person_net, DebtLedger.format(personNet)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.delete(debt) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.common_delete),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (adding) {
        var name by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var direction by remember { mutableStateOf(DebtDirection.OWED_TO_ME) }
        var note by remember { mutableStateOf("") }
        var personId by remember { mutableStateOf<Long?>(null) }

        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.debt_add)) },
            text = {
                Column {
                    if (people.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            people.take(4).forEach { person ->
                                AssistChip(
                                    onClick = { name = person.name; personId = person.id },
                                    label = { Text(person.name) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; personId = null },
                        label = { Text(stringResource(R.string.debt_person)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text(stringResource(R.string.debt_amount)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.size(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = direction == DebtDirection.OWED_TO_ME,
                            onClick = { direction = DebtDirection.OWED_TO_ME },
                            label = { Text(stringResource(R.string.debt_they_owe_me)) }
                        )
                        FilterChip(
                            selected = direction == DebtDirection.I_OWE,
                            onClick = { direction = DebtDirection.I_OWE },
                            label = { Text(stringResource(R.string.debt_i_owe_them)) }
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(stringResource(R.string.person_note)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val minor = Math.round((SheetMath.parseNumber(amount) ?: 0.0) * 100.0)
                        viewModel.add(personId, name, minor, direction, note)
                        adding = false
                    },
                    enabled = name.isNotBlank() && (SheetMath.parseNumber(amount) ?: 0.0) > 0.0
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { adding = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}
