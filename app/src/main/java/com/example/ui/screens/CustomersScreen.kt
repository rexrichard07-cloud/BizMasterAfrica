package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtTransactionEntity
import com.example.data.preferences.BusinessSettings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.NavyHeader
import com.example.ui.components.StatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyPrimary
import com.example.util.ExportHelper
import com.example.util.Formatters

@Composable
fun CustomersScreen(
    customers: List<CustomerEntity>,
    debtTransactions: List<DebtTransactionEntity>,
    settings: BusinessSettings,
    strings: AppStrings,
    openAddOnLaunch: Boolean = false,
    onConsumeLaunchFlag: () -> Unit = {},
    onBack: () -> Unit,
    onSaveCustomer: (Long, String, String, String, Double, String) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onRecordDebtTx: (Long, String, Double, String, String) -> Unit
) {
    val cur = settings.currencyCode
    var search by remember { mutableStateOf("") }
    var filterOwing by remember { mutableStateOf(false) }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showCustomerForm by remember { mutableStateOf(openAddOnLaunch) }
    var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    LaunchedEffect(openAddOnLaunch) {
        if (openAddOnLaunch) {
            showCustomerForm = true
            onConsumeLaunchFlag()
        }
    }

    val selectedCustomer = customers.firstOrNull { it.id == selectedCustomerId }
    if (selectedCustomer != null) {
        BackHandler { selectedCustomerId = null }
        CustomerDetailScreen(
            customer = selectedCustomer,
            transactions = debtTransactions.filter { it.customerId == selectedCustomer.id },
            settings = settings,
            onBack = { selectedCustomerId = null },
            onEdit = {
                editingCustomer = selectedCustomer
                showCustomerForm = true
            },
            onDelete = { deletingCustomer = selectedCustomer },
            onRecordDebtTx = onRecordDebtTx
        )
    } else {
        BackHandler { onBack() }
        val totalDebt = customers.sumOf { it.balance.coerceAtLeast(0.0) }
        val owingCount = customers.count { it.balance > 0.004 }

        val filtered = remember(customers, search, filterOwing) {
            customers.filter { c ->
                val matchQ = search.isBlank() ||
                    c.name.contains(search, ignoreCase = true) ||
                    c.phone.contains(search, ignoreCase = true)
                val matchOwing = !filterOwing || c.balance > 0.004
                matchQ && matchOwing
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingCustomer = null
                        showCustomerForm = true
                    },
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_customer_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.addCustomer)
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                NavyHeader(
                    title = strings.customersAndDebts,
                    subtitle = "$owingCount owing · Total ${Formatters.formatMoney(totalDebt, cur)}",
                    onBack = onBack,
                    bottomContent = {
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search customers...", color = Color(0xFFCBD5E1)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFCBD5E1)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldPrimary,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = Color.White.copy(alpha = 0.08f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.06f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                )

                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !filterOwing,
                        onClick = { filterOwing = false },
                        label = { Text("All (${customers.size})") }
                    )
                    FilterChip(
                        selected = filterOwing,
                        onClick = { filterOwing = true },
                        label = { Text("Owing ($owingCount)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberWarning,
                            selectedLabelColor = Color.White
                        )
                    )
                }

                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Default.People,
                            title = if (customers.isEmpty()) "No customers registered yet" else "No matching customers",
                            description = "Register customers to track credit sales, debts, partial payments, and statements.",
                            actionLabel = if (customers.isEmpty()) strings.addCustomer else null,
                            onAction = if (customers.isEmpty()) {
                                {
                                    editingCustomer = null
                                    showCustomerForm = true
                                }
                            } else null
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { c ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedCustomerId = c.id },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(if (c.balance > 0) AmberContainer else EmeraldContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = c.name.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = if (c.balance > 0) AmberWarning else EmeraldPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (c.phone.isNotBlank()) {
                                            Text(c.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = Formatters.formatMoney(c.balance, cur),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (c.balance > 0) CoralDanger else EmeraldPrimary
                                        )
                                        StatusBadge(
                                            text = if (c.balance > 0) "OWING" else "SETTLED",
                                            color = if (c.balance > 0) AmberWarning else EmeraldPrimary,
                                            containerColor = if (c.balance > 0) AmberContainer else EmeraldContainer
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomerForm) {
        CustomerFormDialog(
            initial = editingCustomer,
            currencyCode = cur,
            onDismiss = { showCustomerForm = false },
            onSave = { name, phone, address, creditLimit, notes ->
                onSaveCustomer(editingCustomer?.id ?: 0L, name, phone, address, creditLimit, notes)
                showCustomerForm = false
            }
        )
    }

    deletingCustomer?.let { c ->
        ConfirmDeleteDialog(
            title = "Delete Customer?",
            message = "Delete '${c.name}' and their debt history ledger?",
            onConfirm = {
                onDeleteCustomer(c)
                if (selectedCustomerId == c.id) selectedCustomerId = null
                deletingCustomer = null
            },
            onDismiss = { deletingCustomer = null }
        )
    }
}

@Composable
private fun CustomerDetailScreen(
    customer: CustomerEntity,
    transactions: List<DebtTransactionEntity>,
    settings: BusinessSettings,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRecordDebtTx: (Long, String, Double, String, String) -> Unit
) {
    val context = LocalContext.current
    val cur = settings.currencyCode
    var txModalType by remember { mutableStateOf<String?>(null) } // "DEBT" or "PAYMENT"
    var showStatement by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = customer.name,
            subtitle = customer.phone.ifBlank { customer.address.ifBlank { "Customer Account" } },
            onBack = onBack,
            trailing = {
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit customer", tint = Color.White)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete customer", tint = Color(0xFFFCA5A5))
                    }
                }
            },
            bottomContent = {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("OUTSTANDING BALANCE", style = MaterialTheme.typography.labelSmall, color = Color(0xFFCBD5E1))
                            Text(
                                Formatters.formatMoney(customer.balance, cur),
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (customer.balance > 0) Color(0xFFFCD34D) else Color(0xFF6EE7B7)
                            )
                        }
                        OutlinedButton(
                            onClick = { showStatement = true },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f))
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Statement", color = Color.White)
                        }
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { txModalType = "PAYMENT" },
                modifier = Modifier.weight(1f).height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                shape = RoundedCornerShape(12.dp),
                enabled = customer.balance > 0.004
            ) {
                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Record Payment")
            }
            OutlinedButton(
                onClick = { txModalType = "DEBT" },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp), tint = AmberWarning)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Debt", color = AmberWarning)
            }
        }

        Text(
            "Payment & Debt History",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (transactions.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Default.AccountBalanceWallet,
                    title = "No history yet",
                    description = "Record a debt or payment to start building this customer's statement."
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(transactions, key = { it.id }) { tx ->
                    val isDebt = tx.type == "DEBT"
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isDebt) "Debt Added" else "Payment Received (${tx.paymentMethod.replace("_", " ")})",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(tx.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    Formatters.formatDateTime(tx.timestamp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${if (isDebt) "+" else "-"}${Formatters.formatMoney(tx.amount, cur)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDebt) CoralDanger else EmeraldPrimary
                                )
                                Text(
                                    "Bal: ${Formatters.formatMoney(tx.balanceAfter, cur)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    txModalType?.let { type ->
        DebtPaymentDialog(
            customer = customer,
            type = type,
            currencyCode = cur,
            onDismiss = { txModalType = null },
            onSave = { amt, method, note ->
                onRecordDebtTx(customer.id, type, amt, method, note)
                txModalType = null
            }
        )
    }

    if (showStatement) {
        val text = ExportHelper.buildCustomerStatementText(customer, transactions, settings)
        AlertDialog(
            onDismissRequest = { showStatement = false },
            title = { Text("Customer Statement") },
            text = {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        ExportHelper.shareText(context, "Statement - ${customer.name}", text)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Statement")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStatement = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: CustomerEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var creditLimit by remember { mutableStateOf(initial?.creditLimit?.takeIf { it > 0 }?.toLong()?.toString() ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Register Customer" else "Edit Customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Customer Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Location / Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = creditLimit,
                    onValueChange = { creditLimit = it },
                    label = { Text("Credit Limit ($currencyCode, Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        error = "Enter customer name"
                    } else {
                        onSave(name, phone, address, Formatters.parseDoubleSafe(creditLimit) ?: 0.0, notes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("save_customer_button")
            ) { Text("Save Customer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DebtPaymentDialog(
    customer: CustomerEntity,
    type: String,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (Double, String, String) -> Unit
) {
    val isPayment = type == "PAYMENT"
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("CASH") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isPayment) "Record Payment" else "Record Customer Debt") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Current balance: ${Formatters.formatMoney(customer.balance, currencyCode)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (isPayment && customer.balance > 0) {
                    TextButton(onClick = {
                        amountText = if (customer.balance % 1.0 == 0.0) customer.balance.toLong().toString() else customer.balance.toString()
                    }) {
                        Text("Pay Full Balance")
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = { Text("Amount ($currencyCode) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (isPayment) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = method == "CASH", onClick = { method = "CASH" }, label = { Text("Cash") })
                        FilterChip(selected = method == "MOBILE_MONEY", onClick = { method = "MOBILE_MONEY" }, label = { Text("Mobile Money") })
                    }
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
                        error = "Enter a valid amount greater than 0"
                    } else if (isPayment && amt > customer.balance + 0.01) {
                        error = "Payment cannot exceed outstanding balance"
                    } else {
                        onSave(amt, method, note)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = if (isPayment) EmeraldPrimary else AmberWarning)
            ) { Text(if (isPayment) "Save Payment" else "Save Debt") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
