package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.cloud.RemoteMonitorSnapshot
import com.example.ui.components.NavyHeader
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

@Composable
fun RemoteMonitorScreen(
    businessName: String,
    defaultCurrency: String,
    isOnline: Boolean,
    snapshot: RemoteMonitorSnapshot,
    onBack: () -> Unit,
    onSyncNow: () -> Unit
) {
    BackHandler { onBack() }
    var selectedBranchId by remember { mutableStateOf("ALL") }

    val filteredSales = remember(snapshot.sales, selectedBranchId) {
        if (selectedBranchId == "ALL") snapshot.sales else snapshot.sales.filter { it.branchId == selectedBranchId }
    }
    val filteredExpenses = remember(snapshot.expenses, selectedBranchId) {
        if (selectedBranchId == "ALL") snapshot.expenses else snapshot.expenses.filter { it.branchId == selectedBranchId }
    }
    val filteredProducts = remember(snapshot.products, selectedBranchId) {
        if (selectedBranchId == "ALL") snapshot.products else snapshot.products.filter { it.branchId == selectedBranchId }
    }
    val filteredCustomers = remember(snapshot.customers, selectedBranchId) {
        if (selectedBranchId == "ALL") snapshot.customers else snapshot.customers.filter { it.branchId == selectedBranchId }
    }

    val totalSales = filteredSales.sumOf { it.totalAmount }
    val totalCost = filteredSales.sumOf { it.totalCost }
    val totalExpenses = filteredExpenses.sumOf { it.amount }
    val estProfit = (totalSales - totalCost) - totalExpenses
    val lowStockCount = filteredProducts.count { it.quantity <= it.lowStockThreshold }
    val totalDebt = filteredCustomers.sumOf { it.balance.coerceAtLeast(0.0) }
    val displayCurrency = if (selectedBranchId == "ALL") {
        defaultCurrency
    } else {
        snapshot.branches.firstOrNull { it.id == selectedBranchId }?.currencyCode ?: defaultCurrency
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = "Remote Monitor",
            subtitle = "$businessName · " + if (isOnline) "Live Cloud Firestore" else "Offline (cached)",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = onSyncNow,
                    modifier = Modifier.testTag("monitor_refresh_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Sync now", tint = Color.White)
                }
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Branch filter chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedBranchId == "ALL",
                        onClick = { selectedBranchId = "ALL" },
                        label = { Text("All Branches") }
                    )
                    snapshot.branches.forEach { branch ->
                        FilterChip(
                            selected = selectedBranchId == branch.id,
                            onClick = { selectedBranchId = branch.id },
                            label = { Text("${branch.name} (${branch.currencyCode})") }
                        )
                    }
                }
            }

            // KPI Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MonitorKpiCard("Cloud Sales", Formatters.formatMoney(totalSales, displayCurrency), "${filteredSales.size} receipts", EmeraldPrimary, Modifier.weight(1f))
                        MonitorKpiCard("Cloud Expenses", Formatters.formatMoney(totalExpenses, displayCurrency), "${filteredExpenses.size} entries", CoralDanger, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MonitorKpiCard("Est. Profit", Formatters.formatMoney(estProfit, displayCurrency), "Sales − Cost − Exp", if (estProfit >= 0) EmeraldPrimary else CoralDanger, Modifier.weight(1f))
                        MonitorKpiCard("Customer Debts", Formatters.formatMoney(totalDebt, displayCurrency), "$lowStockCount low stock", AmberWarning, Modifier.weight(1f))
                    }
                }
            }

            // Multi-branch note if mixed currencies
            if (selectedBranchId == "ALL" && snapshot.branches.map { it.currencyCode }.distinct().size > 1) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "Multiple currencies detected across branches. Select an individual branch chip above for exact single-currency totals.",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Recent Cloud Sales
            item {
                Text("Recent Cloud Sales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (filteredSales.isEmpty()) {
                item {
                    Text(
                        "No synced sales in this branch yet. Sales appear here automatically when connected devices sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(filteredSales.take(20), key = { it.id.ifBlank { it.receiptNumber } }) { sale ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sale.receiptNumber, fontWeight = FontWeight.Bold)
                                Text(
                                    "${sale.cashierName} · ${sale.paymentMethod} · ${sale.branchId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    Formatters.formatMoney(sale.totalAmount, sale.currencyCode.ifBlank { displayCurrency }),
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                                if (sale.taxAmount > 0.0) {
                                    Text(
                                        "${sale.taxType}: ${Formatters.formatMoney(sale.taxAmount, sale.currencyCode.ifBlank { displayCurrency })}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Audit Trail
            if (snapshot.auditLogs.isNotEmpty()) {
                item {
                    Text(
                        "Security & Activity Log",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(snapshot.auditLogs.take(20), key = { it.id }) { log ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(log.action, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                Text(
                                    log.createdAt?.let { Formatters.formatDateTime(it.time) } ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text("By: ${log.actorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonitorKpiCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = accent)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
