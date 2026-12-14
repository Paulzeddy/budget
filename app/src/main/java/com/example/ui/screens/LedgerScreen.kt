package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExpenseEntity
import com.example.data.model.EntryType
import com.example.data.model.ExpenseCategory
import com.example.data.smart.SmartBudgetAnalyzer
import com.example.ui.BudgetUiState
import com.example.ui.components.ExpenseItemCard
import com.example.ui.components.MonthHeaderBar
import com.example.ui.theme.JetBrainsMonoFamily

private enum class LedgerSort(val label: String) {
    NEWEST("Newest"),
    HIGHEST("Highest"),
    CATEGORY("Category")
}

@Composable
fun LedgerScreen(
    uiState: BudgetUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onEditBudget: () -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onDeleteExpense: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf<EntryType?>(null) }
    var selectedCategory by remember { mutableStateOf<ExpenseCategory?>(null) }
    var recurringOnly by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(LedgerSort.NEWEST) }

    val filteredEntries = remember(
        uiState.expenses,
        searchQuery,
        selectedTypeFilter,
        selectedCategory,
        recurringOnly,
        sortMode
    ) {
        val q = searchQuery.trim().lowercase()
        val list = uiState.expenses.filter { exp ->
            val matchesQuery = q.isEmpty() ||
                exp.title.lowercase().contains(q) ||
                exp.notes.lowercase().contains(q) ||
                exp.categoryDisplayName().lowercase().contains(q)
            val matchesType = selectedTypeFilter == null || exp.resolvedEntryType == selectedTypeFilter
            val matchesCat = selectedCategory == null || (!exp.isIncome && ExpenseCategory.fromName(exp.category) == selectedCategory)
            val matchesRec = !recurringOnly || exp.recurring
            matchesQuery && matchesType && matchesCat && matchesRec
        }
        when (sortMode) {
            LedgerSort.NEWEST -> list.sortedWith(compareByDescending<ExpenseEntity> { it.dateMillis }.thenByDescending { it.id })
            LedgerSort.HIGHEST -> list.sortedByDescending { it.amount }
            LedgerSort.CATEGORY -> list.sortedWith(compareBy<ExpenseEntity> { it.entryType }.thenBy { it.category }.thenByDescending { it.dateMillis })
        }
    }

    val filteredIncomeSum = remember(filteredEntries) {
        filteredEntries.filter { it.isIncome }.sumOf { it.amount }
    }
    val filteredExpenseSum = remember(filteredEntries) {
        filteredEntries.filter { !it.isIncome }.sumOf { it.amount }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MonthHeaderBar(
                    monthKey = uiState.selectedMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onEditBudget = onEditBudget
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search income, expenses, notes...") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ledger_search_input")
                )
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedTypeFilter == null && selectedCategory == null && !recurringOnly,
                            onClick = {
                                selectedTypeFilter = null
                                selectedCategory = null
                                recurringOnly = false
                            },
                            label = { Text("All") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedTypeFilter == EntryType.INCOME,
                            onClick = {
                                selectedTypeFilter = if (selectedTypeFilter == EntryType.INCOME) null else EntryType.INCOME
                                if (selectedTypeFilter == EntryType.INCOME) selectedCategory = null
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.AddCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Income (+)") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = selectedTypeFilter == EntryType.EXPENSE,
                            onClick = {
                                selectedTypeFilter = if (selectedTypeFilter == EntryType.EXPENSE) null else EntryType.EXPENSE
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.RemoveCircleOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Expenses (−)") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = recurringOnly,
                            onClick = { recurringOnly = !recurringOnly },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Recurring") }
                        )
                    }
                    items(ExpenseCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = if (selectedCategory == cat) null else cat
                                if (selectedCategory != null) selectedTypeFilter = EntryType.EXPENSE
                            },
                            label = { Text(cat.displayName) }
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val summaryParts = buildList {
                        add("${filteredEntries.size} items")
                        if (filteredIncomeSum > 0.0) {
                            add("+${SmartBudgetAnalyzer.formatCompactCurrency(filteredIncomeSum)} in")
                        }
                        if (filteredExpenseSum > 0.0 || filteredIncomeSum == 0.0) {
                            add("−${SmartBudgetAnalyzer.formatCurrency(filteredExpenseSum)} out")
                        }
                    }
                    Text(
                        text = summaryParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LedgerSort.entries.forEach { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No matching entries",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Adjust your filters or tap + to add income or an expense for ${uiState.selectedMonth.displayLabel()}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredEntries, key = { it.id }) { expense ->
                    ExpenseItemCard(
                        expense = expense,
                        onEdit = { onEditExpense(expense) },
                        onDelete = { onDeleteExpense(expense.id) }
                    )
                }
            }
        }
    }
}
