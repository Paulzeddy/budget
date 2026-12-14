package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ExpenseEntity
import com.example.data.model.EntryType
import com.example.data.model.ExpenseCategory
import com.example.data.model.IncomeCategory
import com.example.data.model.MonthKey
import com.example.data.smart.CategoryBreakdown
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.round

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseSheet(
    selectedMonth: MonthKey,
    editingExpense: ExpenseEntity?,
    initialEntryType: EntryType = EntryType.EXPENSE,
    onDismiss: () -> Unit,
    onSave: (
        id: String,
        title: String,
        amount: Double,
        entryType: EntryType,
        categoryName: String,
        dateMillis: Long,
        notes: String,
        recurring: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var entryType by remember(editingExpense, initialEntryType) {
        mutableStateOf(editingExpense?.resolvedEntryType ?: initialEntryType)
    }
    var title by remember(editingExpense) { mutableStateOf(editingExpense?.title ?: "") }
    var amountText by remember(editingExpense) {
        mutableStateOf(
            if (editingExpense != null) String.format(java.util.Locale.US, "%.2f", editingExpense.amount) else ""
        )
    }
    var expenseCategory by remember(editingExpense) {
        mutableStateOf(
            if (editingExpense != null && !editingExpense.isIncome) {
                ExpenseCategory.fromName(editingExpense.category)
            } else {
                ExpenseCategory.GROCERIES
            }
        )
    }
    var incomeCategory by remember(editingExpense) {
        mutableStateOf(
            if (editingExpense != null && editingExpense.isIncome) {
                IncomeCategory.fromName(editingExpense.category)
            } else {
                IncomeCategory.SALARY
            }
        )
    }
    var userManuallyPickedCategory by remember(editingExpense) { mutableStateOf(editingExpense != null) }
    var predictedLabel by remember(editingExpense) { mutableStateOf<String?>(null) }
    var dateMillis by remember(editingExpense, selectedMonth) {
        mutableLongStateOf(editingExpense?.dateMillis ?: selectedMonth.defaultTimestampMillis())
    }
    var notes by remember(editingExpense) { mutableStateOf(editingExpense?.notes ?: "") }
    var isRecurring by remember(editingExpense) { mutableStateOf(editingExpense?.recurring ?: false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    LaunchedEffect(title, entryType) {
        if (entryType == EntryType.EXPENSE) {
            val guess = ExpenseCategory.predictFromTitle(title)
            predictedLabel = guess?.displayName
            if (guess != null && !userManuallyPickedCategory) {
                expenseCategory = guess
            }
        } else {
            val guess = IncomeCategory.predictFromTitle(title)
            predictedLabel = guess?.displayName
            if (guess != null && !userManuallyPickedCategory) {
                incomeCategory = guess
            }
        }
    }

    val emptyTitleErr = stringResource(R.string.error_empty_title)
    val invalidAmountErr = stringResource(R.string.error_invalid_amount)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Text(
                text = when {
                    editingExpense != null -> "Edit ${entryType.label}"
                    entryType == EntryType.INCOME -> "Add Income to Budget"
                    else -> "Deduct Expense"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (entryType == EntryType.INCOME) {
                    "Adds funds (+) to your available budget for ${selectedMonth.shortLabel()}"
                } else {
                    "Removes funds (−) from your available budget for ${selectedMonth.shortLabel()}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Entry Type Toggle: Expense (-) vs Income (+)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EntryType.entries.forEach { type ->
                    val selected = entryType == type
                    val activeBg = if (type == EntryType.INCOME) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                    val activeFg = if (type == EntryType.INCOME) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onError
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) activeBg else MaterialTheme.colorScheme.surface.copy(alpha = 0f))
                            .clickable {
                                entryType = type
                                userManuallyPickedCategory = false
                            }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (type == EntryType.INCOME) {
                                Icons.Rounded.AddCircleOutline
                            } else {
                                Icons.Rounded.RemoveCircleOutline
                            },
                            contentDescription = null,
                            tint = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (type == EntryType.INCOME) "Income (+)" else "Expense (−)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorText = null
                },
                label = {
                    Text(if (entryType == EntryType.INCOME) "Income source or description" else "Description or merchant")
                },
                placeholder = {
                    Text(
                        if (entryType == EntryType.INCOME) "e.g., Monthly Payroll, Freelance Invoice, Bonus"
                        else "e.g., Trader Joe's, Uber, Electric Bill"
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_title_input")
            )

            AnimatedVisibility(visible = predictedLabel != null && !userManuallyPickedCategory) {
                predictedLabel?.let { guessName ->
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Smart match: $guessName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) {
                        amountText = filtered
                        errorText = null
                    }
                },
                label = { Text("Amount ($)") },
                placeholder = { Text("0.00") },
                prefix = { Text(if (entryType == EntryType.INCOME) "+$ " else "−$ ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_amount_input")
            )

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val quickValues = if (entryType == EntryType.INCOME) {
                    listOf(100, 250, 500, 1500)
                } else {
                    listOf(10, 25, 50, 100)
                }
                quickValues.forEach { quickAmt ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                amountText = "$quickAmt.00"
                                errorText = null
                            }
                    ) {
                        Text(
                            text = "${if (entryType == EntryType.INCOME) "+" else ""}$$quickAmt",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (entryType == EntryType.INCOME) "Income Source" else "Category",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (entryType == EntryType.EXPENSE) {
                    ExpenseCategory.entries.forEach { cat ->
                        val selected = cat == expenseCategory
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) cat.color.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) cat.color else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    expenseCategory = cat
                                    userManuallyPickedCategory = true
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                tint = cat.color,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = cat.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    IncomeCategory.entries.forEach { cat ->
                        val selected = cat == incomeCategory
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) cat.color.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) cat.color else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    incomeCategory = cat
                                    userManuallyPickedCategory = true
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                tint = cat.color,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = cat.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(MonthKey.formatFullDate(dateMillis))
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Recurring", style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = isRecurring,
                        onCheckedChange = { isRecurring = it }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorText != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val trimmed = title.trim()
                        val parsedAmount = amountText.toDoubleOrNull()
                        when {
                            trimmed.isEmpty() -> errorText = emptyTitleErr
                            parsedAmount == null || parsedAmount <= 0.0 -> errorText = invalidAmountErr
                            else -> {
                                val catName = if (entryType == EntryType.INCOME) {
                                    incomeCategory.name
                                } else {
                                    expenseCategory.name
                                }
                                onSave(
                                    editingExpense?.id ?: "",
                                    trimmed,
                                    parsedAmount,
                                    entryType,
                                    catName,
                                    dateMillis,
                                    notes,
                                    isRecurring
                                )
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (entryType == EntryType.INCOME) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_expense_button")
                ) {
                    Text(
                        when {
                            editingExpense != null -> "Update"
                            entryType == EntryType.INCOME -> "Add Income"
                            else -> "Save Expense"
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { picked ->
                            dateMillis = picked
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetSettingsSheet(
    monthKey: MonthKey,
    currentBaseBudget: Double,
    totalIncome: Double,
    breakdowns: List<CategoryBreakdown>,
    onDismiss: () -> Unit,
    onSave: (totalBudget: Double, categoryLimits: Map<ExpenseCategory, Double>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var budgetInput by remember(currentBaseBudget) {
        mutableStateOf(String.format(java.util.Locale.US, "%.0f", currentBaseBudget))
    }
    val effectiveTotalPreview = (budgetInput.toDoubleOrNull() ?: currentBaseBudget).coerceAtLeast(0.0) + totalIncome
    val categoryInputs = remember(breakdowns) {
        mutableStateMapOf<ExpenseCategory, String>().apply {
            ExpenseCategory.entries.forEach { cat ->
                val existing = breakdowns.firstOrNull { it.category == cat }?.limit
                    ?: round(effectiveTotalPreview * cat.defaultLimitShare)
                put(cat, String.format(java.util.Locale.US, "%.0f", existing))
            }
        }
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Text(
                text = "Monthly Budget • ${monthKey.shortLabel()}",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Available budget = Base Budget + Income logged (${com.example.data.smart.SmartBudgetAnalyzer.formatCurrency(totalIncome)}). Expenses deduct from this total.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = budgetInput,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) {
                        budgetInput = filtered
                        errorMsg = null
                    }
                },
                label = { Text("Base Monthly Budget ($)") },
                supportingText = {
                    Text(
                        "Total available with income: ${com.example.data.smart.SmartBudgetAnalyzer.formatCurrency(effectiveTotalPreview)}"
                    )
                },
                prefix = { Text("$ ") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("monthly_budget_input")
            )

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = {
                        val total = ((budgetInput.toDoubleOrNull() ?: currentBaseBudget) + totalIncome).coerceAtLeast(0.0)
                        ExpenseCategory.entries.forEach { cat ->
                            categoryInputs[cat] = String.format(
                                java.util.Locale.US,
                                "%.0f",
                                round(total * cat.defaultLimitShare)
                            )
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Smart-allocate caps")
                }

                TextButton(
                    onClick = {
                        budgetInput = "0"
                        errorMsg = null
                    }
                ) {
                    Text("Use Income Only ($0)")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            ExpenseCategory.entries.forEach { cat ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(cat.color.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = cat.icon,
                            contentDescription = null,
                            tint = cat.color,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = cat.displayName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = categoryInputs[cat] ?: "0",
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) {
                                categoryInputs[cat] = filtered
                            }
                        },
                        prefix = { Text("$") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.width(126.dp)
                    )
                }
            }

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMsg.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        val total = budgetInput.toDoubleOrNull()
                        if (total == null || total < 0.0) {
                            errorMsg = "Enter a base budget of $0 or greater."
                            return@Button
                        }
                        val limits = ExpenseCategory.entries.associateWith { cat ->
                            (categoryInputs[cat]?.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                        }
                        onSave(total, limits)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_budget_button")
                ) {
                    Text("Save Budget")
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
