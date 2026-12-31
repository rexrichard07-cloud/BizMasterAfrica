package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.PrintJobEntity
import com.example.data.local.SavedPrinterEntity
import com.example.data.preferences.BusinessSettings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.NavyHeader
import com.example.ui.components.StatusBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.util.DiscoveredPrinter
import com.example.util.Formatters
import com.example.util.ReceiptPrinterManager

@Composable
fun PrinterSettingsScreen(
    settings: BusinessSettings,
    strings: AppStrings,
    savedPrinters: List<SavedPrinterEntity>,
    printJobs: List<PrintJobEntity>,
    onBack: () -> Unit,
    onUpdatePaperWidth: (Int) -> Unit,
    onSavePrinter: (name: String, type: String, address: String, paperWidthMm: Int, setAsDefault: Boolean) -> Unit,
    onSetDefaultPrinter: (Long) -> Unit,
    onDeletePrinter: (SavedPrinterEntity) -> Unit,
    onTestPrint: (SavedPrinterEntity) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    var discoveredPrinters by remember { mutableStateOf<List<DiscoveredPrinter>>(emptyList()) }
    var discoveryStatus by remember { mutableStateOf<String?>(null) }
    var showWifiDialog by remember { mutableStateOf(false) }
    var deletingPrinter by remember { mutableStateOf<SavedPrinterEntity?>(null) }

    fun runBluetoothScan() {
        ReceiptPrinterManager.discoverBluetoothPrinters(context)
            .onSuccess { list ->
                discoveredPrinters = (discoveredPrinters.filter { it.connectionType != "BLUETOOTH" } + list).distinctBy { it.address }
                discoveryStatus = if (list.isEmpty()) {
                    "No paired Bluetooth printers found. Pair your thermal printer in Android Bluetooth settings first."
                } else {
                    "Found ${list.size} paired Bluetooth device(s)."
                }
            }
            .onFailure { err ->
                discoveryStatus = err.message ?: "Bluetooth scan failed."
            }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { grants ->
            val granted = grants.values.all { it }
            if (granted) {
                runBluetoothScan()
            } else {
                discoveryStatus = "Bluetooth permission denied. Allow Nearby Devices to discover Bluetooth thermal printers."
            }
        }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = strings.printerManagement,
            subtitle = "${savedPrinters.size} saved · Default ${settings.defaultPaperWidthMm}mm paper",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Paper Width Defaults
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
                        Text("Thermal Receipt Paper Width", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        Text(
                            "Choose your default roll width. 58mm prints 32 columns; 80mm prints 48 columns.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(58 to "58mm (Compact)", 80 to "80mm (Wide)").forEach { (mm, label) ->
                                FilterChip(
                                    selected = settings.defaultPaperWidthMm == mm,
                                    onClick = { onUpdatePaperWidth(mm) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldPrimary,
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("paper_width_${mm}mm")
                                )
                            }
                        }
                    }
                }
            }

            // 2. Printer Discovery & Manual Add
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
                        Text("Discover & Add Printers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        val needed = arrayOf(
                                            Manifest.permission.BLUETOOTH_CONNECT,
                                            Manifest.permission.BLUETOOTH_SCAN
                                        ).filter {
                                            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
                                        }
                                        if (needed.isNotEmpty()) {
                                            btPermissionLauncher.launch(needed.toTypedArray())
                                        } else {
                                            runBluetoothScan()
                                        }
                                    } else {
                                        runBluetoothScan()
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("scan_bluetooth_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan BT")
                            }
                            OutlinedButton(
                                onClick = {
                                    val usbList = ReceiptPrinterManager.discoverUsbPrinters(context)
                                    discoveredPrinters = (discoveredPrinters.filter { it.connectionType != "USB" } + usbList).distinctBy { it.address }
                                    discoveryStatus = if (usbList.isEmpty()) {
                                        "No USB printers detected. Connect your OTG USB thermal printer and retry."
                                    } else {
                                        "Found ${usbList.size} USB device(s)."
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("scan_usb_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan USB")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showWifiDialog = true },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("add_wifi_printer_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Wi-Fi IP")
                            }
                            OutlinedButton(
                                onClick = {
                                    onSavePrinter(
                                        "Android System Print",
                                        "ANDROID_PRINT",
                                        "system",
                                        settings.defaultPaperWidthMm,
                                        savedPrinters.isEmpty()
                                    )
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("System Print")
                            }
                        }

                        discoveryStatus?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = NavyContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NavyPrimary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (discoveredPrinters.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Discovered Devices", style = MaterialTheme.typography.labelMedium, color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                            discoveredPrinters.forEach { d ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(d.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${d.connectionType} · ${d.address}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(
                                        onClick = {
                                            onSavePrinter(d.name, d.connectionType, d.address, settings.defaultPaperWidthMm, savedPrinters.isEmpty())
                                            onNotify("Saved ${d.name}")
                                        }
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Saved Printers
            item {
                Text(
                    "Saved Printers (${savedPrinters.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
            }

            if (savedPrinters.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, tint = NavyPrimary.copy(alpha = 0.5f), modifier = Modifier.size(34.dp))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "No saved thermal printers yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                "Receipts can still print via Android System Print or Save as PDF offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(savedPrinters, key = { it.id }) { printer ->
                    SavedPrinterCard(
                        printer = printer,
                        onSetDefault = { onSetDefaultPrinter(printer.id) },
                        onTestPrint = { onTestPrint(printer) },
                        onDelete = { deletingPrinter = printer }
                    )
                }
            }

            // 4. Recent Print Jobs Log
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
                            Text("Recent Print Jobs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        }
                        if (printJobs.isEmpty()) {
                            Text(
                                "Print history will appear here after printing receipts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            printJobs.take(15).forEachIndexed { idx, job ->
                                if (idx > 0) HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${job.receiptNumber} · ${job.printerName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${Formatters.formatDateTime(job.timestamp, settings.dateFormatPattern)} · ${job.paperWidthMm}mm",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (job.errorMessage.isNotBlank()) {
                                            Text(
                                                job.errorMessage,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CoralDanger
                                            )
                                        }
                                    }
                                    StatusBadge(
                                        text = job.status,
                                        color = if (job.status == "PRINTED") EmeraldPrimary else CoralDanger,
                                        containerColor = if (job.status == "PRINTED") EmeraldContainer else CoralContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWifiDialog) {
        var name by remember { mutableStateOf("Wi-Fi Thermal Printer") }
        var host by remember { mutableStateOf("") }
        var port by remember { mutableStateOf("9100") }
        var paperMm by remember { mutableIntStateOf(settings.defaultPaperWidthMm) }
        var error by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showWifiDialog = false },
            title = { Text("Add Wi-Fi ESC/POS Printer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Printer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = host, onValueChange = { host = it; error = null }, label = { Text("IP Address * (e.g. 192.168.1.50)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = port, onValueChange = { if (it.all(Char::isDigit)) port = it }, label = { Text("Port (default 9100)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(58, 80).forEach { mm ->
                            FilterChip(
                                selected = paperMm == mm,
                                onClick = { paperMm = mm },
                                label = { Text("${mm}mm") }
                            )
                        }
                    }
                    error?.let { Text(it, color = CoralDanger, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (host.isBlank()) {
                            error = "Enter a valid IP address"
                        } else {
                            val cleanPort = port.toIntOrNull()?.takeIf { it in 1..65535 } ?: 9100
                            onSavePrinter(name.ifBlank { "Wi-Fi Printer" }, "WIFI", "${host.trim()}:$cleanPort", paperMm, savedPrinters.isEmpty())
                            showWifiDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) { Text("Save Printer") }
            },
            dismissButton = { TextButton(onClick = { showWifiDialog = false }) { Text(strings.cancel) } }
        )
    }

    deletingPrinter?.let { printer ->
        ConfirmDeleteDialog(
            title = "Remove Printer?",
            message = "Remove '${printer.name}' from saved printers?",
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                onDeletePrinter(printer)
                deletingPrinter = null
            },
            onDismiss = { deletingPrinter = null }
        )
    }
}

@Composable
private fun SavedPrinterCard(
    printer: SavedPrinterEntity,
    onSetDefault: () -> Unit,
    onTestPrint: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (printer.isDefault) 1.5.dp else 1.dp,
            color = if (printer.isDefault) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when (printer.connectionType) {
                        "BLUETOOTH" -> Icons.Default.Bluetooth
                        "USB" -> Icons.Default.Usb
                        "WIFI" -> Icons.Default.Wifi
                        else -> Icons.Default.Print
                    },
                    contentDescription = printer.connectionType,
                    tint = if (printer.isDefault) EmeraldPrimary else NavyPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(printer.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (printer.isDefault) {
                            StatusBadge("DEFAULT", EmeraldPrimary, EmeraldContainer)
                        }
                    }
                    Text(
                        "${printer.connectionType} · ${printer.address} · ${printer.paperWidthMm}mm",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove printer", tint = CoralDanger)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (!printer.isDefault) {
                    OutlinedButton(
                        onClick = onSetDefault,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Set Default")
                    }
                }
                Button(
                    onClick = onTestPrint,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Test Print")
                }
            }
        }
    }
}
