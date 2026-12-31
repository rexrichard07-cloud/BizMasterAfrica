package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.TaxAuditLogEntity
import com.example.data.local.TaxCategoryEntity
import com.example.data.preferences.BusinessSettings
import com.example.data.preferences.SecureCredentialsStore
import com.example.data.tax.CountryProfile
import com.example.data.tax.CountryRegistry
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.NavyHeader
import com.example.ui.components.StatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaxSettingsScreen(
    settings: BusinessSettings,
    strings: AppStrings,
    taxCategories: List<TaxCategoryEntity>,
    taxAuditLogs: List<TaxAuditLogEntity>,
    onBack: () -> Unit,
    onApplyCountry: (CountryProfile) -> Unit,
    onUpdateTaxSettings: (Boolean, Boolean, String, String, String, String) -> Unit,
    onUpdateDateAndNumberFormat: (String, String) -> Unit,
    onSaveTaxCategory: (Long, String, String, String, Double, Boolean, Long, String) -> Unit,
    onDeleteTaxCategory: (TaxCategoryEntity) -> Unit,
    onVerifyAdminPin: (String) -> Boolean,
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    val activeCountry = remember(settings.countryCode) { CountryRegistry.get(settings.countryCode) }
    val countryCategories = remember(taxCategories, settings.countryCode) {
        taxCategories.filter { it.countryCode == settings.countryCode }
    }
    val countryAuditLogs = remember(taxAuditLogs, settings.countryCode) {
        taxAuditLogs.filter { it.countryCode == settings.countryCode }
    }

    var countryDropdownExpanded by remember { mutableStateOf(false) }
    var taxEnabled by remember(settings.taxEnabled) { mutableStateOf(settings.taxEnabled) }
    var taxInclusive by remember(settings.taxInclusive) { mutableStateOf(settings.taxInclusive) }
    var taxSystem by remember(settings.taxSystem) { mutableStateOf(settings.taxSystem) }
    var taxId by remember(settings.taxId) { mutableStateOf(settings.taxId) }
    var taxIdLabel by remember(settings.taxIdLabel) { mutableStateOf(settings.taxIdLabel) }
    var invoiceTitle by remember(settings.taxInvoiceTitle) { mutableStateOf(settings.taxInvoiceTitle) }

    var datePattern by remember(settings.dateFormatPattern) { mutableStateOf(settings.dateFormatPattern) }
    var numberStyle by remember(settings.numberFormatStyle) { mutableStateOf(settings.numberFormatStyle) }

    // Admin PIN gate state for sensitive tax modifications
    var pendingAdminAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var adminUnlockedThisSession by remember { mutableStateOf(!settings.pinEnabled) }

    var editingCategory by remember { mutableStateOf<TaxCategoryEntity?>(null) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var deletingCategory by remember { mutableStateOf<TaxCategoryEntity?>(null) }

    // Optional encrypted fiscal API credentials state
    var fiscalEndpoint by remember { mutableStateOf(SecureCredentialsStore.getEndpoint(context)) }
    var fiscalDeviceId by remember { mutableStateOf(SecureCredentialsStore.getDeviceId(context)) }
    var fiscalApiKey by remember { mutableStateOf("") }
    var fiscalHasSavedKey by remember { mutableStateOf(SecureCredentialsStore.hasApiKey(context)) }
    var fiscalEnabled by remember { mutableStateOf(SecureCredentialsStore.isEnabled(context)) }

    fun guardAdmin(action: () -> Unit) {
        if (!settings.pinEnabled || adminUnlockedThisSession) {
            action()
        } else {
            pendingAdminAction = action
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = strings.countryAndTax,
            subtitle = "${activeCountry.name} · ${settings.currencyCode} · ${settings.taxSystem}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Country Selector
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = NavyPrimary)
                            Text("Country & Regional Defaults", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        }
                        Text(
                            "Selecting a country configures currency, symbol, date/number format, tax system label, invoice title, and default 0% tax categories without altering past sales.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ExposedDropdownMenuBox(
                            expanded = countryDropdownExpanded,
                            onExpandedChange = { countryDropdownExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = "${activeCountry.name} (${activeCountry.currencyCode} · ${activeCountry.currencySymbol})",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(strings.country) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = countryDropdownExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .testTag("country_selector_dropdown")
                            )
                            ExposedDropdownMenu(
                                expanded = countryDropdownExpanded,
                                onDismissRequest = { countryDropdownExpanded = false }
                            ) {
                                CountryRegistry.countries.forEach { profile ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(profile.name, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "${profile.currencyCode} (${profile.currencySymbol}) · ${profile.taxSystem} · ${profile.taxIdLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = {
                                            countryDropdownExpanded = false
                                            guardAdmin {
                                                onApplyCountry(profile)
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // Date & Number Format Controls
                        Text("Date Format", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("dd MMM yyyy", "dd/MM/yyyy", "MM/dd/yyyy", "yyyy-MM-dd").forEach { fmt ->
                                FilterChip(
                                    selected = datePattern == fmt,
                                    onClick = {
                                        datePattern = fmt
                                        onUpdateDateAndNumberFormat(fmt, numberStyle)
                                    },
                                    label = { Text(fmt) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NavyPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Text("Number Format", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "COMMA_DOT" to "1,234.56",
                                "SPACE_COMMA" to "1 234,56",
                                "DOT_COMMA" to "1.234,56"
                            ).forEach { (style, example) ->
                                FilterChip(
                                    selected = numberStyle == style,
                                    onClick = {
                                        numberStyle = style
                                        onUpdateDateAndNumberFormat(datePattern, style)
                                    },
                                    label = { Text(example) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 2. Tax Configuration Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = EmeraldPrimary)
                            Text("Tax Calculation & Invoice Setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable Tax Calculations", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Automatically compute tax breakdown on sales & receipts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = taxEnabled,
                                onCheckedChange = { taxEnabled = it },
                                modifier = Modifier.testTag("tax_enabled_switch")
                            )
                        }

                        Text("Pricing Mode", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = taxInclusive,
                                onClick = { taxInclusive = true },
                                label = { Text(strings.taxInclusive) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("tax_inclusive_chip")
                            )
                            FilterChip(
                                selected = !taxInclusive,
                                onClick = { taxInclusive = false },
                                label = { Text(strings.taxExclusive) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("tax_exclusive_chip")
                            )
                        }

                        Text("Tax System", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("VAT", "GST", "SALES_TAX", "IVA", "CUSTOM").forEach { sys ->
                                FilterChip(
                                    selected = taxSystem == sys,
                                    onClick = { taxSystem = sys },
                                    label = { Text(sys.replace("_", " ")) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = NavyPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = taxIdLabel,
                                onValueChange = { taxIdLabel = it },
                                label = { Text("Tax ID Label") },
                                singleLine = true,
                                modifier = Modifier.weight(0.42f)
                            )
                            OutlinedTextField(
                                value = taxId,
                                onValueChange = { taxId = it },
                                label = { Text("Business $taxIdLabel") },
                                singleLine = true,
                                modifier = Modifier.weight(0.58f).testTag("tax_id_input")
                            )
                        }

                        OutlinedTextField(
                            value = invoiceTitle,
                            onValueChange = { invoiceTitle = it },
                            label = { Text("Tax Invoice Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                guardAdmin {
                                    onUpdateTaxSettings(taxEnabled, taxInclusive, taxSystem, taxId, taxIdLabel, invoiceTitle)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_tax_settings_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(strings.save)
                        }
                    }
                }
            }

            // 3. Statutory Disclaimer + Tax Categories List
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Tax Categories (${activeCountry.name})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    guardAdmin {
                                        editingCategory = null
                                        showCategoryDialog = true
                                    }
                                },
                                modifier = Modifier.testTag("add_tax_category_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }

                        // Explicit honesty notice
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AmberContainer,
                            border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier.size(18.dp).padding(top = 1.dp)
                                )
                                Text(
                                    text = "Default categories start at 0%. Enter your verified statutory rate from your tax authority. All changes are logged with date and reason.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }

                        if (countryCategories.isEmpty()) {
                            Text(
                                text = "No tax categories configured yet for ${activeCountry.name}. Tap Add to create one.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            countryCategories.forEach { cat ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(cat.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                if (cat.isDefault) {
                                                    StatusBadge("DEFAULT", EmeraldPrimary, EmeraldContainer)
                                                }
                                            }
                                            Text(
                                                "${cat.taxType} · Effective ${Formatters.formatDate(cat.effectiveFrom, settings.dateFormatPattern)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusBadge(
                                            text = Formatters.formatRate(cat.ratePercent),
                                            color = if (cat.ratePercent > 0) NavyPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            containerColor = if (cat.ratePercent > 0) NavyContainer else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        IconButton(onClick = {
                                            guardAdmin {
                                                editingCategory = cat
                                                showCategoryDialog = true
                                            }
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = strings.edit, tint = NavyPrimary)
                                        }
                                        IconButton(onClick = {
                                            guardAdmin { deletingCategory = cat }
                                        }) {
                                            Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = CoralDanger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Tax Change Audit Log
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.History, contentDescription = null, tint = NavyPrimary)
                            Text("Tax Change Audit Log", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        }
                        if (countryAuditLogs.isEmpty()) {
                            Text(
                                "No tax rate changes recorded yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            countryAuditLogs.take(15).forEachIndexed { idx, log ->
                                if (idx > 0) HorizontalDivider()
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(log.taxCategoryName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${Formatters.formatRate(log.previousRate)} → ${Formatters.formatRate(log.newRate)}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = EmeraldPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        "Effective ${Formatters.formatDate(log.effectiveDate, settings.dateFormatPattern)} · By ${log.changedBy}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (log.reason.isNotBlank()) {
                                        Text(log.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Optional E-Invoicing / Fiscalisation API Credentials (Encrypted locally)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = NavyPrimary)
                                Text(
                                    "E-Invoicing / Fiscalisation API",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = NavyPrimary
                                )
                            }
                            StatusBadge(
                                text = "NOT CONNECTED",
                                color = AmberWarning,
                                containerColor = AmberContainer
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                Text(
                                    "Reference: ${activeCountry.authorityReference}. Credentials below are encrypted on this device with Android Keystore AES-256-GCM. Receipts remain marked offline until a verified authority connection is active.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Store API Configuration", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = fiscalEnabled, onCheckedChange = { fiscalEnabled = it })
                        }

                        OutlinedTextField(
                            value = fiscalEndpoint,
                            onValueChange = { fiscalEndpoint = it },
                            label = { Text("Official API Endpoint (HTTPS)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = fiscalDeviceId,
                            onValueChange = { fiscalDeviceId = it },
                            label = { Text("Fiscal Device / Branch ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = fiscalApiKey,
                            onValueChange = { fiscalApiKey = it },
                            label = { Text(if (fiscalHasSavedKey) "API Key (Saved · enter to replace)" else "API Key / Token") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    guardAdmin {
                                        if (fiscalEndpoint.isNotBlank() && !fiscalEndpoint.trim().startsWith("https://")) {
                                            onNotify("Endpoint URL must start with https://")
                                        } else {
                                            SecureCredentialsStore.saveFiscalCredentials(
                                                context = context,
                                                endpointUrl = fiscalEndpoint,
                                                deviceId = fiscalDeviceId,
                                                apiKey = fiscalApiKey,
                                                enabled = fiscalEnabled
                                            )
                                            fiscalHasSavedKey = SecureCredentialsStore.hasApiKey(context)
                                            fiscalApiKey = ""
                                            onNotify("Encrypted credentials saved locally (not yet verified online)")
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Save Securely")
                            }
                            if (fiscalHasSavedKey || fiscalEndpoint.isNotBlank() || fiscalDeviceId.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        guardAdmin {
                                            SecureCredentialsStore.clearCredentials(context)
                                            fiscalEndpoint = ""
                                            fiscalDeviceId = ""
                                            fiscalApiKey = ""
                                            fiscalHasSavedKey = false
                                            fiscalEnabled = false
                                            onNotify("Saved API credentials cleared")
                                        }
                                    },
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Clear", color = CoralDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        TaxCategoryFormDialog(
            initial = editingCategory,
            countryCode = settings.countryCode,
            defaultTaxType = settings.taxSystem,
            datePattern = settings.dateFormatPattern,
            onDismiss = { showCategoryDialog = false },
            onSave = { name, type, rate, isDefault, effectiveFrom, reason ->
                onSaveTaxCategory(
                    editingCategory?.id ?: 0L,
                    settings.countryCode,
                    name,
                    type,
                    rate,
                    isDefault,
                    effectiveFrom,
                    reason
                )
                showCategoryDialog = false
            }
        )
    }

    deletingCategory?.let { cat ->
        ConfirmDeleteDialog(
            title = "Delete Tax Category?",
            message = "Remove '${cat.name}' (${Formatters.formatRate(cat.ratePercent)})? Existing receipts preserve their recorded tax snapshot.",
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                onDeleteTaxCategory(cat)
                deletingCategory = null
            },
            onDismiss = { deletingCategory = null }
        )
    }

    pendingAdminAction?.let { action ->
        var pinInput by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { pendingAdminAction = null },
            title = { Text("Administrator PIN Required") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter your 4-digit admin PIN to modify country or tax settings.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pinInput = it; pinError = null },
                        label = { Text("Admin PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    pinError?.let { Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onVerifyAdminPin(pinInput)) {
                            adminUnlockedThisSession = true
                            val toRun = action
                            pendingAdminAction = null
                            toRun()
                        } else {
                            pinError = "Incorrect PIN"
                            pinInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text("Verify") }
            },
            dismissButton = {
                TextButton(onClick = { pendingAdminAction = null }) { Text(strings.cancel) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaxCategoryFormDialog(
    initial: TaxCategoryEntity?,
    countryCode: String,
    defaultTaxType: String,
    datePattern: String,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, Boolean, Long, String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var taxType by remember { mutableStateOf(initial?.taxType ?: defaultTaxType) }
    var rateInput by remember { mutableStateOf(initial?.ratePercent?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "0") }
    var isDefault by remember { mutableStateOf(initial?.isDefault ?: false) }
    var effectiveFrom by remember { mutableLongStateOf(initial?.effectiveFrom ?: System.currentTimeMillis()) }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Tax Category" else "Edit Tax Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Category Name * (e.g. Standard VAT)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tax_cat_name_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("VAT", "GST", "SALES_TAX", "ZERO_RATED", "EXEMPT", "CUSTOM").forEach { t ->
                        FilterChip(
                            selected = taxType == t,
                            onClick = { taxType = t },
                            label = { Text(t.replace("_", " ")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = rateInput,
                    onValueChange = { rateInput = it; error = null },
                    label = { Text("Verified Rate (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tax_cat_rate_input")
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDatePicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Effective Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Formatters.formatDate(effectiveFrom, datePattern), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(Icons.Default.DateRange, contentDescription = "Pick effective date", tint = NavyPrimary)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Default for $countryCode", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isDefault, onCheckedChange = { isDefault = it })
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Change Reason (for audit log)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = Formatters.parseDoubleSafe(rateInput)
                    when {
                        name.isBlank() -> error = "Enter a category name"
                        rate == null || rate < 0.0 || rate > 100.0 -> error = "Rate must be between 0 and 100%"
                        else -> onSave(name.trim(), taxType, rate, isDefault, effectiveFrom, reason.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("save_tax_category_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = effectiveFrom)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { effectiveFrom = it }
                    showDatePicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
