package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudBranch
import com.example.data.cloud.UserRole
import com.example.data.tax.CountryProfile
import com.example.data.tax.CountryRegistry
import com.example.ui.components.NavyHeader
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary

@Composable
fun BranchesScreen(
    activeRole: UserRole,
    activeBranchId: String,
    branches: List<CloudBranch>,
    onBack: () -> Unit,
    onSwitchBranch: (CloudBranch) -> Unit,
    onSaveBranch: (
        branchId: String?,
        name: String,
        country: CountryProfile,
        taxId: String,
        defaultTaxRatePercent: Double,
        taxEnabled: Boolean,
        taxInclusive: Boolean,
        address: String,
        phone: String,
        active: Boolean
    ) -> Unit
) {
    BackHandler { onBack() }
    val canManage = activeRole.canManageBranches
    var editingBranch by remember { mutableStateOf<CloudBranch?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(
                    onClick = {
                        editingBranch = null
                        showDialog = true
                    },
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_branch_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add branch")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding())
        ) {
            NavyHeader(
                title = "Branches",
                subtitle = "${branches.size} location(s) across countries",
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (branches.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                "No cloud branches yet. Tap + to add a branch in Malawi, Zambia, South Africa, Kenya, UK, US, or any other country.",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(branches, key = { it.id }) { branch ->
                        val isActive = branch.id == activeBranchId
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) EmeraldContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, if (isActive) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Public,
                                        contentDescription = branch.countryName,
                                        tint = if (isActive) EmeraldPrimary else NavyPrimary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(branch.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${branch.countryName} · ${branch.currencyCode} · ${branch.taxSystem}" +
                                                if (branch.taxEnabled) " (${branch.defaultTaxRatePercent}%)" else " (Off)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (canManage) {
                                        IconButton(onClick = {
                                            editingBranch = branch
                                            showDialog = true
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit branch")
                                        }
                                    }
                                }
                                if (branch.taxId.isNotBlank()) {
                                    Text(
                                        "${branch.taxIdLabel}: ${branch.taxId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (branch.address.isNotBlank() || branch.phone.isNotBlank()) {
                                    Text(
                                        listOf(branch.address, branch.phone).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isActive) {
                                        Surface(color = EmeraldContainer, shape = RoundedCornerShape(8.dp)) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldPrimary)
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Active Branch", color = EmeraldPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else {
                                        Button(
                                            onClick = { onSwitchBranch(branch) },
                                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Use This Branch")
                                        }
                                    }
                                    Surface(color = NavyContainer, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            if (branch.taxInclusive) "Tax-Inclusive" else "Tax-Exclusive",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NavyPrimary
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

    if (showDialog) {
        BranchEditorDialog(
            existing = editingBranch,
            onDismiss = { showDialog = false },
            onSave = { id, name, country, taxId, rate, enabled, inclusive, addr, phone ->
                showDialog = false
                onSaveBranch(id, name, country, taxId, rate, enabled, inclusive, addr, phone, true)
            }
        )
    }
}

@Composable
private fun BranchEditorDialog(
    existing: CloudBranch?,
    onDismiss: () -> Unit,
    onSave: (String?, String, CountryProfile, String, Double, Boolean, Boolean, String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var country by remember { mutableStateOf(CountryRegistry.get(existing?.countryCode ?: "MW")) }
    var taxId by remember { mutableStateOf(existing?.taxId ?: "") }
    var rateText by remember { mutableStateOf(if ((existing?.defaultTaxRatePercent ?: 0.0) > 0.0) existing?.defaultTaxRatePercent.toString() else "0") }
    var taxEnabled by remember { mutableStateOf(existing?.taxEnabled ?: false) }
    var taxInclusive by remember { mutableStateOf(existing?.taxInclusive ?: true) }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var menuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Branch" else "Edit Branch") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Branch Name (e.g. Lusaka Shop)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("branch_name_input")
                )
                Box {
                    OutlinedButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("${country.name} (${country.currencyCode} · ${country.taxSystem})")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        CountryRegistry.countries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text("${c.name} (${c.currencyCode})") },
                                onClick = {
                                    country = c
                                    menuOpen = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = taxId,
                    onValueChange = { taxId = it },
                    label = { Text("${country.taxIdLabel} (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Enable ${country.taxSystem}")
                    Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
                }
                if (taxEnabled) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Verified Statutory Rate (%)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tax-inclusive prices")
                        Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
                    }
                }
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = rateText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                    onSave(existing?.id, name, country, taxId, rate, taxEnabled, taxInclusive, address, phone)
                },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("confirm_save_branch_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
