package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ExpenseEntity
import com.example.ui.components.CategoryBreakdownBars
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NavyHeader
import com.example.ui.components.StatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

val expenseCategories = listOf(
    "Transport",
    "Rent",
    "Salaries",
    "Electricity",
    "Water",
    "Purchases",
    "Other"
)

@Composable
fun ExpensesScreen(
    expenses: List<ExpenseEntity>,
    currencyCode: String,
    strings: AppStrings,
    openAddOnLaunch: Boolean = false,
    onConsumeLaunchFlag: () -> Unit = {},
    onBack: () -> Unit,
    onSaveExpense: (Long, String, String, Double, String, String, Long) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit
) {
    BackHandler { onBack() }

    var selectedCat by remember { mutableStateOf("All") }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showForm by remember { mutableStateOf(openAddOnLaunch) }
    var deletingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }

    LaunchedEffect(openAddOnLaunch) {
        if (openAddOnLaunch) {
            showForm = true
            onConsumeLaunchFlag()
        }
    }

    val totalAll = expenses.sumOf { it.amount }
    val monthStart = Formatters.startOfMonth()
    val totalThisMonth = expenses.filter { it.timestamp >= monthStart }.sumOf { it.amount }
    val breakdown = remember(expenses) {
        expenses.groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries.sortedByDescending { it.value }
            .map { it.key to it.value }
    }
    val filtered = remember(expenses, selectedCat) {
        if (selectedCat == "All") expenses else expenses.filter { it.category == selectedCat }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingExpense = null
                    showForm = true
                },
                containerColor = EmeraldPrimary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_expense_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.recordExpense)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavyHeader(
                title = strings.expenses,
                subtitle = "${expenses.size} entries recorded",
                onBack = onBack,
                bottomContent = {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("THIS MONTH", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                Text(
                                    Formatters.formatMoney(totalThisMonth, currencyCode),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color(0xFFFCA5A5),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("TOTAL RECORDED", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                                Text(
                                    Formatters.formatMoney(totalAll, currencyCode),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (listOf("All") + expenseCategories).forEach { cat ->
                    FilterChip(
                        selected = selectedCat == cat,
                        onClick = { selectedCat = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NavyPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (breakdown.isNotEmpty() && selectedCat == "All") {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Spending Breakdown", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                CategoryBreakdownBars(breakdown, currencyCode, barColor = CoralDanger)
                            }
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.ReceiptLong,
                            title = "No expenses recorded",
                            description = "Log transport, rent, salaries, electricity, water, or purchases to calculate true net profit.",
                            actionLabel = strings.recordExpense,
                            onAction = {
                                editingExpense = null
                                showForm = true
                            }
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { exp ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        StatusBadge(exp.category, CoralDanger, CoralContainer)
                                        Text(
                                            Formatters.formatDate(exp.timestamp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(exp.description.ifBlank { exp.category }, style = MaterialTheme.typography.titleSmall)
                                    if (exp.note.isNotBlank()) {
                                        Text(exp.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        Formatters.formatMoney(exp.amount, currencyCode),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CoralDanger,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row {
                                        IconButton(onClick = { editingExpense = exp; showForm = true }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit expense", tint = NavyPrimary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { deletingExpense = exp }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = CoralDanger, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        ExpenseFormDialog(
            initial = editingExpense,
            currencyCode = currencyCode,
            onDismiss = { showForm = false },
            onSave = { cat, desc, amt, method, note, date ->
                onSaveExpense(editingExpense?.id ?: 0L, cat, desc, amt, method, note, date)
                showForm = false
            }
        )
    }

    deletingExpense?.let { e ->
        ConfirmDeleteDialog(
            title = "Delete Expense?",
            message = "Delete '${e.description.ifBlank { e.category }}' (${Formatters.formatMoney(e.amount, currencyCode)})?",
            onConfirm = {
                onDeleteExpense(e)
                deletingExpense = null
            },
            onDismiss = { deletingExpense = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseFormDialog(
    initial: ExpenseEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, String, Long) -> Unit
) {
    var category by remember { mutableStateOf(initial?.category ?: "Transport") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var amountText by remember { mutableStateOf(initial?.amount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "") }
    var paymentMethod by remember { mutableStateOf(initial?.paymentMethod ?: "CASH") }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var timestamp by remember { mutableLongStateOf(initial?.timestamp ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Record Expense" else "Edit Expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount ($currencyCode) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("expense_amount_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (e.g. Fuel, Shop rent)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text("Date: ${Formatters.formatDate(timestamp)}")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = paymentMethod == "CASH", onClick = { paymentMethod = "CASH" }, label = { Text("Cash") })
                    FilterChip(selected = paymentMethod == "MOBILE_MONEY", onClick = { paymentMethod = "MOBILE_MONEY" }, label = { Text("Mobile Money") })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = Formatters.parseDoubleSafe(amountText)
                    if (amt == null || amt <= 0) {
                        error = "Enter a valid expense amount"
                    } else {
                        onSave(category, description.ifBlank { category }, amt, paymentMethod, note, timestamp)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("save_expense_button")
            ) { Text("Save Expense") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = timestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { timestamp = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = state)
        }
    }
}
