package com.blife_os.bisto.ui.expenses

import android.app.Application
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.blife_os.bisto.BlifeApplication
import com.blife_os.bisto.R
import com.blife_os.bisto.core.BudgetMath
import com.blife_os.bisto.data.entity.ExpenseEntity
import com.blife_os.bisto.data.repository.MonthSummary
import com.blife_os.bisto.ui.components.BlifeTopBar
import com.blife_os.bisto.ui.components.EmptyState
import com.blife_os.bisto.ui.components.SectionHeader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

class ExpensesViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as BlifeApplication).moneyRepository

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    private val _summary = MutableStateFlow<MonthSummary?>(null)
    val summary: StateFlow<MonthSummary?> = _summary.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { _summary.value = repository.summary(_month.value) }
    }

    fun previousMonth() {
        _month.value = _month.value.minusMonths(1)
        refresh()
    }

    fun nextMonth() {
        _month.value = _month.value.plusMonths(1)
        refresh()
    }

    fun setBudget(amountText: String) {
        val minor = parseAmount(amountText) ?: return
        viewModelScope.launch {
            repository.setBudget(_month.value.toString(), minor)
            refresh()
        }
    }

    fun addExpense(amountText: String, category: String, potId: Long?) {
        val minor = parseAmount(amountText) ?: return
        viewModelScope.launch {
            repository.addExpense(minor, category, potId, "", LocalDate.now())
            refresh()
        }
    }

    fun addPot(name: String, percentText: String) {
        val percent = percentText.trim().toDoubleOrNull() ?: return
        if (name.isBlank() || percent <= 0) return
        viewModelScope.launch {
            repository.setPot(name, percent, _month.value.toString())
            refresh()
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            refresh()
        }
    }

    private fun parseAmount(text: String): Long? {
        val cleaned = text.trim().replace(',', '.')
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0) return null
        return Math.round(value * 100)
    }
}

@Composable
fun ExpensesScreen(
    onBack: () -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: ExpensesViewModel = viewModel()
) {
    val month by viewModel.month.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    var showExpense by remember { mutableStateOf(false) }
    var showPot by remember { mutableStateOf(false) }
    var budgetText by remember { mutableStateOf("") }

    LaunchedEffect(summary?.totalMinor) {
        val total = summary?.totalMinor ?: 0L
        if (total > 0) budgetText = "%.2f".format(Locale.US, total / 100.0)
    }

    Scaffold(
        topBar = {
            BlifeTopBar(
                title = stringResource(R.string.expenses_title),
                subtitle = stringResource(
                    R.string.expenses_spent,
                    BudgetMath.formatMoney(summary?.spentMinor ?: 0L)
                ),
                onBack = onBack,
                onSearch = onOpenSearch
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showExpense = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.expense_add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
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
                bottom = padding.calculateBottomPadding() + 96.dp
            )
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = viewModel::previousMonth) { Text("‹") }
                    Text(
                        text = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = viewModel::nextMonth) { Text("›") }
                }
            }

            item {
                SectionHeader(stringResource(R.string.expenses_budget))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = budgetText,
                        onValueChange = { budgetText = it },
                        label = { Text(stringResource(R.string.expenses_budget_amount)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = { viewModel.setBudget(budgetText) }) {
                        Text(stringResource(R.string.save))
                    }
                }
                Spacer(Modifier.size(6.dp))
                Text(
                    text = stringResource(
                        R.string.expenses_remaining,
                        BudgetMath.formatMoney(summary?.remainingMinor ?: 0L)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                SectionHeader(stringResource(R.string.expenses_pots))
                TextButton(onClick = { showPot = true }) { Text(stringResource(R.string.expenses_add_pot)) }
            }

            val lines = summary?.lines.orEmpty()
            items(items = lines, key = { it.potId }) { line ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row {
                        Text(
                            text = "${line.name} · ${line.percent.toInt()}%",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = BudgetMath.formatMoney(line.spentMinor),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (line.overspent) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.expenses_pot_line,
                            BudgetMath.formatMoney(line.allocatedMinor),
                            BudgetMath.formatMoney(line.remainingMinor)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(4.dp))
                    LinearProgressIndicator(
                        progress = { (line.usedPercent.coerceIn(0, 100)) / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if ((summary?.byCategory?.size ?: 0) > 0) {
                item { SectionHeader(stringResource(R.string.expenses_by_category)) }
                items(items = summary!!.byCategory, key = { "c-${it.first}" }) { (category, amount, percent) ->
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(text = category, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(end = 10.dp)
                        )
                        Text(text = BudgetMath.formatMoney(amount), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            item { SectionHeader(stringResource(R.string.expenses_month_list)) }
            val entries = summary?.entries.orEmpty()
            if (entries.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.expenses_empty_title),
                        body = stringResource(R.string.expenses_empty_body)
                    )
                }
            }
            items(items = entries, key = { it.id }) { expense ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = expense.category,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = expense.date.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = BudgetMath.formatMoney(expense.amountMinor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = { viewModel.deleteExpense(expense) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.expense_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }

    if (showExpense) {
        AddExpenseDialog(
            pots = summary?.lines.orEmpty().map { it.potId to it.name },
            onDismiss = { showExpense = false },
            onSave = { amount, category, potId ->
                viewModel.addExpense(amount, category, potId)
                showExpense = false
            }
        )
    }

    if (showPot) {
        AddPotDialog(
            onDismiss = { showPot = false },
            onSave = { name, percent ->
                viewModel.addPot(name, percent)
                showPot = false
            }
        )
    }
}

@Composable
private fun AddExpenseDialog(
    pots: List<Pair<Long, String>>,
    onDismiss: () -> Unit,
    onSave: (String, String, Long?) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var potId by remember { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.expense_new)) },
        text = {
            Column {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text(stringResource(R.string.expense_amount)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(stringResource(R.string.expense_category)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (pots.isNotEmpty()) {
                    Spacer(Modifier.size(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = potId == null,
                            onClick = { potId = null },
                            label = { Text(stringResource(R.string.expense_no_pot)) }
                        )
                        pots.forEach { (id, name) ->
                            FilterChip(
                                selected = potId == id,
                                onClick = { potId = id },
                                label = { Text(name) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(amount, category, potId) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun AddPotDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var percent by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.expenses_add_pot)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.expense_pot_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(8.dp))
                OutlinedTextField(
                    value = percent,
                    onValueChange = { percent = it },
                    label = { Text(stringResource(R.string.expense_pot_percent)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name, percent) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
