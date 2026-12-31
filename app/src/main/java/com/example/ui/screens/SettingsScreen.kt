package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.EmployeeEntity
import com.example.data.preferences.BusinessSettings
import com.example.ui.components.NavyHeader
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.Strings
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.util.CurrencyConfig
import com.example.util.Formatters
import com.example.util.ImageStorage
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun SettingsScreen(
    settings: BusinessSettings,
    strings: AppStrings,
    employees: List<EmployeeEntity>,
    onBack: () -> Unit,
    onUpdateProfile: (String, String, String, String, String) -> Unit,
    onUpdateLogo: (String?) -> Unit,
    onUpdateCurrency: (String) -> Unit,
    onUpdateLanguage: (String) -> Unit,
    onUpdateTheme: (String) -> Unit,
    onUpdateReceipt: (String, String, Boolean, Boolean) -> Unit,
    onEnablePin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onAddEmployee: (String, String, String, String) -> Unit,
    onDeleteEmployee: (EmployeeEntity) -> Unit,
    onCreateBackupBytes: suspend () -> ByteArray,
    onRestoreBackupJson: (String) -> Unit,
    onOpenLanguageSettings: () -> Unit = {},
    onOpenTaxSettings: () -> Unit = {},
    onOpenPrinterSettings: () -> Unit = {},
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var bizName by remember(settings.businessName) { mutableStateOf(settings.businessName) }
    var ownerName by remember(settings.ownerName) { mutableStateOf(settings.ownerName) }
    var phone by remember(settings.phone) { mutableStateOf(settings.phone) }
    var address by remember(settings.address) { mutableStateOf(settings.address) }
    var tagline by remember(settings.tagline) { mutableStateOf(settings.tagline) }

    var receiptHeader by remember(settings.receiptHeader) { mutableStateOf(settings.receiptHeader) }
    var receiptFooter by remember(settings.receiptFooter) { mutableStateOf(settings.receiptFooter) }
    var showLogoOnReceipt by remember(settings.receiptShowLogo) { mutableStateOf(settings.receiptShowLogo) }
    var showPhoneOnReceipt by remember(settings.receiptShowPhone) { mutableStateOf(settings.receiptShowPhone) }

    var showPinDialog by remember { mutableStateOf(false) }
    var showAddStaffDialog by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val saved = ImageStorage.copyImageToPrivateStorage(context, uri, "logo")
                    if (saved != null) onUpdateLogo(saved)
                }
            }
        }
    )

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri ->
            if (uri != null) {
                scope.launch {
                    runCatching {
                        val bytes = onCreateBackupBytes()
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    }.onSuccess {
                        onNotify("Offline backup saved safely")
                    }.onFailure {
                        onNotify("Backup failed. Local data is untouched.")
                    }
                }
            }
        }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.onSuccess { text ->
                    if (!text.isNullOrBlank()) {
                        pendingRestoreJson = text
                    }
                }.onFailure {
                    onNotify("Could not read backup file.")
                }
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = strings.settings,
            subtitle = "Customize business, receipts, security & backups",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 0. Language, Country & Tax, Printer Management Hub
            item {
                val activeLang = Strings.optionFor(settings.languageCode)
                SettingsSectionCard(title = "International, Tax & Printing") {
                    SettingsNavTile(
                        icon = Icons.Default.Language,
                        iconBg = EmeraldContainer,
                        iconTint = EmeraldPrimary,
                        title = strings.languageSettings,
                        subtitle = "${activeLang.nativeName} · ${Strings.supportedLanguages.size} languages${if (activeLang.isRtl) " (RTL)" else ""}",
                        testTag = "open_language_settings",
                        onClick = onOpenLanguageSettings
                    )
                    SettingsNavTile(
                        icon = Icons.Default.Public,
                        iconBg = NavyContainer,
                        iconTint = NavyPrimary,
                        title = strings.countryAndTax,
                        subtitle = "${settings.countryName} · ${settings.currencyCode} · ${if (settings.taxEnabled) settings.taxSystem else "Tax Off"}",
                        testTag = "open_tax_settings",
                        onClick = onOpenTaxSettings
                    )
                    SettingsNavTile(
                        icon = Icons.Default.Print,
                        iconBg = NavyContainer,
                        iconTint = NavyPrimary,
                        title = strings.printerManagement,
                        subtitle = "Bluetooth, USB, Wi-Fi & System Print · ${settings.defaultPaperWidthMm}mm",
                        testTag = "open_printer_settings",
                        onClick = onOpenPrinterSettings
                    )
                }
            }

            // 1. Business Profile & Logo
            item {
                SettingsSectionCard(title = "Business Profile & Logo") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        val logoFile = settings.logoPath?.let { File(it) }?.takeIf { it.exists() }
                        Surface(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            if (logoFile != null) {
                                AsyncImage(
                                    model = logoFile,
                                    contentDescription = "Business logo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Storefront, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(30.dp))
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = {
                                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            ) {
                                Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Upload Logo")
                            }
                            if (logoFile != null) {
                                TextButton(onClick = { onUpdateLogo(null) }) {
                                    Text("Remove logo", color = CoralDanger)
                                }
                            }
                        }
                    }
                    OutlinedTextField(value = bizName, onValueChange = { bizName = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ownerName, onValueChange = { ownerName = it }, label = { Text("Owner Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address / Town") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { onUpdateProfile(bizName, ownerName, phone, address, tagline) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Save Business Profile") }
                }
            }

            // 2. Currency, Language & Theme
            item {
                SettingsSectionCard(title = "Currency, Language & Theme") {
                    Text("Currency (Default: Malawi Kwacha MWK)", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CurrencyConfig.supportedCurrencies.forEach { c ->
                            FilterChip(
                                selected = settings.currencyCode == c.code,
                                onClick = { onUpdateCurrency(c.code) },
                                label = { Text("${c.code} (${c.symbol})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NavyPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }

                    Text("${strings.languageSettings}: ${Strings.optionFor(settings.languageCode).nativeName}", style = MaterialTheme.typography.labelMedium)
                    OutlinedButton(
                        onClick = onOpenLanguageSettings,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Choose from ${Strings.supportedLanguages.size} Languages")
                    }

                    Text("Theme", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("LIGHT" to "Light", "DARK" to "Dark", "SYSTEM" to "System").forEach { (code, label) ->
                            FilterChip(
                                selected = settings.themeMode == code,
                                onClick = { onUpdateTheme(code) },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NavyPrimary, selectedLabelColor = Color.White)
                            )
                        }
                    }
                }
            }

            // 3. Receipt Customization
            item {
                SettingsSectionCard(title = "Receipt Customization") {
                    OutlinedTextField(value = receiptHeader, onValueChange = { receiptHeader = it }, label = { Text("Receipt Header Text") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = receiptFooter, onValueChange = { receiptFooter = it }, label = { Text("Receipt Footer Message") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Logo on Receipt", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = showLogoOnReceipt, onCheckedChange = { showLogoOnReceipt = it })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show Phone Number", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = showPhoneOnReceipt, onCheckedChange = { showPhoneOnReceipt = it })
                    }
                    Button(
                        onClick = { onUpdateReceipt(receiptHeader, receiptFooter, showLogoOnReceipt, showPhoneOnReceipt) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Save Receipt Layout") }
                }
            }

            // 4. Security (PIN Protection)
            item {
                SettingsSectionCard(title = "Security & PIN Lock") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (settings.pinEnabled) "PIN Lock is ACTIVE" else "PIN Lock is OFF",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (settings.pinEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Stored securely using salted SHA-256 hash on device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.Default.Lock, contentDescription = null, tint = if (settings.pinEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { showPinDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier.weight(1f)
                        ) { Text(if (settings.pinEnabled) "Change PIN" else "Enable PIN") }
                        if (settings.pinEnabled) {
                            OutlinedButton(
                                onClick = onDisablePin,
                                modifier = Modifier.weight(1f)
                            ) { Text("Disable", color = CoralDanger) }
                        }
                    }
                }
            }

            // 5. Employee Accounts (Future-ready)
            item {
                SettingsSectionCard(title = "Staff / Employee Profiles") {
                    Text(
                        "Create local staff profiles (Cashier, Manager, Stock Clerk) ready for future multi-user sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    employees.forEach { emp ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Badge, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(emp.name, style = MaterialTheme.typography.titleSmall)
                                    Text("${emp.role}${if (emp.phone.isNotBlank()) " · ${emp.phone}" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            IconButton(onClick = { onDeleteEmployee(emp) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove staff", tint = CoralDanger)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showAddStaffDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add Staff Profile") }
                }
            }

            // 6. Offline Backup & Restore
            item {
                SettingsSectionCard(title = "Offline Backup & Restore") {
                    if (settings.lastBackupAt > 0) {
                        Text(
                            "Last backup: ${Formatters.formatDateTime(settings.lastBackupAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary
                        )
                    }
                    Text(
                        "Save a complete copy of all products, sales, customers, debts and expenses to your phone or SD card. Restoring never deletes data if the file is invalid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val fileName = "BizMaster_Backup_${Formatters.formatFileTimestamp()}.json"
                                backupLauncher.launch(fileName)
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Backup Data")
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var pin1 by remember { mutableStateOf("") }
        var pin2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit Security PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pin1,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin1 = it; err = null },
                        label = { Text("New 4-digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pin2,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin2 = it; err = null },
                        label = { Text("Confirm PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    err?.let { Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            pin1.length != 4 -> err = "PIN must be exactly 4 digits"
                            pin1 != pin2 -> err = "PIN codes do not match"
                            else -> {
                                onEnablePin(pin1)
                                showPinDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAddStaffDialog) {
        var name by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("Cashier") }
        var staffPhone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddStaffDialog = false },
            title = { Text("Add Staff Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cashier", "Manager", "Stock Clerk").forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) })
                        }
                    }
                    OutlinedTextField(value = staffPhone, onValueChange = { staffPhone = it }, label = { Text("Phone (Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddEmployee(name, role, staffPhone, "")
                            showAddStaffDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddStaffDialog = false }) { Text("Cancel") } }
        )
    }

    pendingRestoreJson?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text("Restore Backup?") },
            text = { Text("This will replace current local records with the contents of the selected backup file.") },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackupJson(json)
                        pendingRestoreJson = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                ) { Text("Restore Now") }
            },
            dismissButton = { TextButton(onClick = { pendingRestoreJson = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsNavTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
            content()
        }
    }
}
