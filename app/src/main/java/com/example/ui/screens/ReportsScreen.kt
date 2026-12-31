package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.CategoryBreakdownBars
import com.example.ui.components.ChartPoint
import com.example.ui.components.KpiCard
import com.example.ui.components.NavyHeader
import com.example.ui.components.SalesBarChart
import com.example.ui.components.StatusBadge
import com.example.data.preferences.BusinessSettings
import com.example.ui.i18n.AppStrings
import com.example.ui.state.ReportRange
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters
import com.example.util.ReportSummaryData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    report: ReportSummaryData,
    selectedRange: ReportRange,
    currencyCode: String,
    strings: AppStrings,
    settings: BusinessSettings = BusinessSettings(currencyCode = currencyCode),
    onSelectRange: (ReportRange) -> Unit,
    onSetCustomRange: (Long, Long) -> Unit,
    onBuildPdfBytes: () -> ByteArray,
    onBuildCsvBytes: () -> ByteArray,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var showDateRangePicker by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    val bytes = onBuildPdfBytes()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.onSuccess {
                    onNotify("PDF report saved successfully")
                }.onFailure {
                    onNotify("Could not save PDF report")
                }
            }
        }
    )

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    val bytes = onBuildCsvBytes()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }.onSuccess {
                    onNotify("CSV report saved successfully")
                }.onFailure {
                    onNotify("Could not save CSV report")
                }
            }
        }
    )

    val salesChartPoints = remember(report.salesInRange) {
        report.salesInRange
            .groupBy { Formatters.formatShortDate(it.sale.timestamp) }
            .entries
            .take(8)
            .map { (dateLabel, list) -> ChartPoint(dateLabel, list.sumOf { it.sale.totalAmount }) }
            .reversed()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = strings.navReports,
            subtitle = "${report.rangeLabel} · ${report.transactionCount} sale(s)",
            bottomContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val name = "BizMaster_Report_${Formatters.formatFileTimestamp()}.pdf"
                            savePdfLauncher.launch(name)
                        },
                        modifier = Modifier.weight(1f).testTag("export_pdf_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportPdf)
                    }
                    OutlinedButton(
                        onClick = {
                            val name = "BizMaster_Report_${Formatters.formatFileTimestamp()}.csv"
                            saveCsvLauncher.launch(name)
                        },
                        modifier = Modifier.weight(1f).testTag("export_csv_button"),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exportCsv, color = Color.White)
                    }
                }
            }
        )

        // Date Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                ReportRange.TODAY,
                ReportRange.WEEK,
                ReportRange.MONTH,
                ReportRange.LAST_30,
                ReportRange.ALL
            ).forEach { range ->
                FilterChip(
                    selected = selectedRange == range,
                    onClick = { onSelectRange(range) },
                    label = { Text(range.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NavyPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
            FilterChip(
                selected = selectedRange == ReportRange.CUSTOM,
                onClick = { showDateRangePicker = true },
                label = { Text("Custom") },
                leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = EmeraldPrimary,
                    selectedLabelColor = Color.White
                )
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Key Profit KPI Grid
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiCard(
                        title = "Net Sales",
                        value = Formatters.formatCompactMoney(report.netSales, currencyCode),
                        icon = Icons.Default.Assessment,
                        accentColor = NavyPrimary,
                        containerColor = NavyContainer,
                        subtitle = "${report.transactionCount} sales",
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = strings.grossProfit,
                        value = Formatters.formatCompactMoney(report.grossProfit, currencyCode),
                        icon = Icons.Default.TrendingUp,
                        accentColor = EmeraldPrimary,
                        containerColor = EmeraldContainer,
                        subtitle = if (report.netSales > 0) "${((report.grossProfit / report.netSales) * 100).toInt()}% margin" else null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    KpiCard(
                        title = strings.expenses,
                        value = Formatters.formatCompactMoney(report.totalExpenses, currencyCode),
                        icon = Icons.Default.ReceiptLong,
                        accentColor = CoralDanger,
                        containerColor = CoralContainer,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = strings.netProfit,
                        value = Formatters.formatCompactMoney(report.netProfit, currencyCode),
                        icon = Icons.Default.TrendingUp,
                        accentColor = if (report.netProfit >= 0) EmeraldPrimary else CoralDanger,
                        containerColor = if (report.netProfit >= 0) EmeraldContainer else CoralContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Full Profit & Loss Statement Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Profit & Loss Summary", style = MaterialTheme.typography.titleMedium)
                        ReportRow("Gross Sales", Formatters.formatMoney(report.grossSales, currencyCode))
                        ReportRow("Discounts Given", "-${Formatters.formatMoney(report.totalDiscounts, currencyCode)}", CoralDanger)
                        ReportRow("Net Sales Revenue", Formatters.formatMoney(report.netSales, currencyCode), NavyPrimary, bold = true)
                        ReportRow("Cost of Goods Sold", "-${Formatters.formatMoney(report.totalCost, currencyCode)}")
                        HorizontalDivider()
                        ReportRow("Estimated Gross Profit", Formatters.formatMoney(report.grossProfit, currencyCode), EmeraldPrimary, bold = true)
                        ReportRow("Total Operating Expenses", "-${Formatters.formatMoney(report.totalExpenses, currencyCode)}", CoralDanger)
                        HorizontalDivider()
                        ReportRow(
                            "Estimated Net Profit",
                            Formatters.formatMoney(report.netProfit, currencyCode),
                            if (report.netProfit >= 0) EmeraldPrimary else CoralDanger,
                            bold = true
                        )
                        ReportRow(
                            "Outstanding Customer Debts",
                            Formatters.formatMoney(report.outstandingDebts, currencyCode, settings.numberFormatStyle),
                            AmberWarning,
                            bold = true
                        )
                    }
                }
            }

            // Tax Summary Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.taxSummary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                            StatusBadge(
                                text = "${settings.countryName} · ${settings.taxSystem}",
                                color = NavyPrimary,
                                containerColor = NavyContainer
                            )
                        }
                        if (settings.taxId.isNotBlank()) {
                            Text(
                                "${settings.taxIdLabel}: ${settings.taxId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ReportRow(
                            strings.taxableAmount,
                            Formatters.formatMoney(report.totalTaxableAmount, currencyCode, settings.numberFormatStyle)
                        )
                        ReportRow(
                            "Total ${settings.taxSystem} Collected",
                            Formatters.formatMoney(report.totalTaxCollected, currencyCode, settings.numberFormatStyle),
                            NavyPrimary,
                            bold = true
                        )
                        if (report.taxBreakdown.isNotEmpty()) {
                            HorizontalDivider()
                            report.taxBreakdown.forEach { tb ->
                                ReportRow(
                                    "${tb.categoryName} (${Formatters.formatRate(tb.ratePercent)})",
                                    Formatters.formatMoney(tb.taxAmount, currencyCode, settings.numberFormatStyle)
                                )
                            }
                        } else {
                            Text(
                                if (settings.taxEnabled) "No taxable sales recorded in this period."
                                else "Tax calculations are currently off. Configure them under Settings → Country & Tax Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Period Sales Chart
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Sales Trend (${report.rangeLabel})", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        SalesBarChart(points = salesChartPoints, currencyCode = currencyCode, barColor = NavyPrimary)
                    }
                }
            }

            // Expense Breakdown
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Expenses Breakdown", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        if (report.expensesByCategory.isEmpty()) {
                            Text(
                                "No expenses recorded for this period.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            CategoryBreakdownBars(report.expensesByCategory, currencyCode)
                        }
                    }
                }
            }

            // Best Selling Products
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.bestSellers, style = MaterialTheme.typography.titleMedium)
                        if (report.bestSellers.isEmpty()) {
                            Text(
                                "No product sales recorded in this period.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            report.bestSellers.take(10).forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        StatusBadge(
                                            text = "#${idx + 1}",
                                            color = if (idx == 0) EmeraldPrimary else NavyPrimary,
                                            containerColor = if (idx == 0) EmeraldContainer else NavyContainer
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(entry.productName, style = MaterialTheme.typography.titleSmall)
                                            Text("${entry.quantitySold} unit(s) sold", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Text(
                                        Formatters.formatMoney(entry.revenue, currencyCode),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Low Stock Products
            if (report.lowStockProducts.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = AmberWarning)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Low-Stock Products", style = MaterialTheme.typography.titleMedium)
                            }
                            report.lowStockProducts.forEach { p ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(p.name, style = MaterialTheme.typography.bodyMedium)
                                    StatusBadge(
                                        text = "${p.quantity} ${p.unit} left",
                                        color = if (p.quantity <= 0) CoralDanger else AmberWarning,
                                        containerColor = if (p.quantity <= 0) CoralContainer else AmberContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = state.selectedStartDateMillis
                        val e = state.selectedEndDateMillis ?: s
                        if (s != null && e != null) {
                            onSetCustomRange(s, e)
                        }
                        showDateRangePicker = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text("Cancel") }
            }
        ) {
            Box(modifier = Modifier.height(420.dp)) {
                DateRangePicker(state = state)
            }
        }
    }
}

@Composable
private fun ReportRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}
