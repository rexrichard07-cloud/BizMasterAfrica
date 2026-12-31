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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudAuthUser
import com.example.data.cloud.CloudBusinessMembership
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.UserRole
import com.example.data.preferences.BusinessSettings
import com.example.data.tax.CountryProfile
import com.example.data.tax.CountryRegistry
import com.example.ui.components.NavyHeader
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

@Composable
fun CloudAccountScreen(
    settings: BusinessSettings,
    user: CloudAuthUser?,
    authBusy: Boolean,
    syncBusy: Boolean,
    isOnline: Boolean,
    syncStatus: CloudSyncStatus,
    lastSyncError: String?,
    pendingSyncCount: Int,
    businesses: List<CloudBusinessMembership>,
    activeRole: UserRole,
    onBack: () -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onCreateBusiness: (name: String, country: CountryProfile, taxId: String, taxEnabled: Boolean, taxInclusive: Boolean) -> Unit,
    onSelectBusiness: (CloudBusinessMembership) -> Unit,
    onJoinWithInvite: (String) -> Unit,
    onSyncNow: () -> Unit,
    onUploadAll: () -> Unit,
    onLeaveCloudMode: () -> Unit,
    onOpenTeam: () -> Unit,
    onOpenBranches: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenRemoteMonitor: () -> Unit
) {
    BackHandler { onBack() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = "Cloud & Accounts",
            subtitle = user?.email ?: "Offline-first · Sign in for cloud sync",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (syncStatus == CloudSyncStatus.REVOKED) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = CoralContainer),
                        border = BorderStroke(1.dp, CoralDanger)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Block, contentDescription = "Access revoked", tint = CoralDanger)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Access Revoked", fontWeight = FontWeight.Bold, color = CoralDanger)
                                Text(
                                    lastSyncError ?: "This device or user account was disconnected by the business owner.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // Auth Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (user != null) EmeraldContainer else NavyContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.AccountCircle,
                                    contentDescription = "Account",
                                    tint = if (user != null) EmeraldPrimary else NavyPrimary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    user?.displayName ?: "Not Signed In",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    user?.email ?: "Continue offline or sign in with Google to sync across devices.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (user == null) {
                            Button(
                                onClick = onSignInWithGoogle,
                                enabled = !authBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("google_sign_in_button")
                            ) {
                                if (authBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                } else {
                                    Text("Sign in with Google", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Text(
                                "Cloud accounts use verified Google Sign-In for owners and invited employees. On-device PIN lock uses hardened PBKDF2 hashing, and offline sales, stock, receipts, printing, and languages always work without signing in. Email/Password login can be enabled in Firebase Console after exporting to GitHub/Codemagic.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showCreateDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("create_cloud_business_button")
                                ) {
                                    Icon(Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("New Business", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { showJoinDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("join_invite_button")
                                ) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Join Invite", maxLines = 1)
                                }
                            }
                            TextButton(
                                onClick = onSignOut,
                                modifier = Modifier.align(Alignment.End).testTag("sign_out_button")
                            ) {
                                Icon(Icons.Default.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }

            // Live Sync Card when connected to a cloud business
            if (user != null && settings.activeCloudBusinessId.isNotBlank()) {
                item {
                    val statusTint = when (syncStatus) {
                        CloudSyncStatus.SYNCED -> EmeraldPrimary
                        CloudSyncStatus.SYNCING -> NavyPrimary
                        CloudSyncStatus.OFFLINE -> AmberWarning
                        CloudSyncStatus.ERROR, CloudSyncStatus.REVOKED -> CoralDanger
                        CloudSyncStatus.SIGNED_OUT -> NavyPrimary
                    }
                    val statusBg = when (syncStatus) {
                        CloudSyncStatus.SYNCED -> EmeraldContainer
                        CloudSyncStatus.SYNCING -> NavyContainer
                        CloudSyncStatus.OFFLINE -> AmberContainer
                        CloudSyncStatus.ERROR, CloudSyncStatus.REVOKED -> CoralContainer
                        CloudSyncStatus.SIGNED_OUT -> NavyContainer
                    }
                    val statusLabel = when (syncStatus) {
                        CloudSyncStatus.SYNCED -> "Cloud Synced"
                        CloudSyncStatus.SYNCING -> "Syncing..."
                        CloudSyncStatus.OFFLINE -> "Offline — queued locally"
                        CloudSyncStatus.ERROR -> "Sync error"
                        CloudSyncStatus.REVOKED -> "Device revoked"
                        CloudSyncStatus.SIGNED_OUT -> "Signed out"
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = statusBg, shape = RoundedCornerShape(10.dp)) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            when (syncStatus) {
                                                CloudSyncStatus.SYNCED -> Icons.Default.CloudDone
                                                CloudSyncStatus.OFFLINE -> Icons.Default.CloudOff
                                                else -> Icons.Default.CloudSync
                                            },
                                            contentDescription = statusLabel,
                                            tint = statusTint,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(statusLabel, color = statusTint, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Surface(color = NavyContainer, shape = RoundedCornerShape(10.dp)) {
                                    Text(
                                        activeRole.label,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        color = NavyPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Text(
                                settings.activeCloudBusinessName.ifBlank { settings.businessName },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Branch: ${settings.activeCloudBranchName} · Pending outbox: $pendingSyncCount · " +
                                    (if (settings.lastCloudSyncAt > 0L) "Last sync: ${Formatters.formatDateTime(settings.lastCloudSyncAt)}" else "Not synced yet"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!lastSyncError.isNullOrBlank()) {
                                Text(lastSyncError, style = MaterialTheme.typography.bodySmall, color = CoralDanger)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !syncBusy && isOnline && syncStatus != CloudSyncStatus.REVOKED,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("sync_now_button")
                                ) {
                                    if (syncBusy) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Sync Now")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onUploadAll,
                                    enabled = !syncBusy && isOnline && syncStatus != CloudSyncStatus.REVOKED,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("upload_all_button")
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Push All")
                                }
                            }

                            // Quick Management Links filtered by role
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (activeRole.canViewRemoteMonitor) {
                                    CloudLinkRow("Remote Monitoring", "Live cloud KPIs, branches & audit logs", Icons.Default.MonitorHeart, EmeraldPrimary, EmeraldContainer, "open_remote_monitor_tile", onOpenRemoteMonitor)
                                }
                                CloudLinkRow("Multi-Country Branches", "Manage branches & country tax settings", Icons.Default.Store, NavyPrimary, NavyContainer, "open_branches_tile", onOpenBranches)
                                if (activeRole == UserRole.OWNER || activeRole == UserRole.MANAGER) {
                                    CloudLinkRow("Team & Roles", "Invite staff and manage the 6 permission roles", Icons.Default.Groups, AmberWarning, AmberContainer, "open_team_roles_tile", onOpenTeam)
                                }
                                if (activeRole == UserRole.OWNER) {
                                    CloudLinkRow("Authorized Devices", "View active phones and revoke access", Icons.Default.Devices, CoralDanger, CoralContainer, "open_devices_tile", onOpenDevices)
                                }
                            }

                            TextButton(
                                onClick = onLeaveCloudMode,
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Switch to Offline-Only Mode")
                            }
                        }
                    }
                }
            }

            // My Cloud Businesses List
            if (user != null) {
                item {
                    Text(
                        "My Cloud Businesses (${businesses.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (businesses.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                "No cloud businesses yet. Tap 'New Business' to create your owner account workspace or 'Join Invite' with an employee code.",
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(businesses, key = { it.businessId }) { biz ->
                        val isActive = biz.businessId == settings.activeCloudBusinessId
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectBusiness(biz) }
                                .testTag("cloud_biz_${biz.businessId}"),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) EmeraldContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(1.dp, if (isActive) EmeraldPrimary else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (isActive) Icons.Default.CheckCircle else Icons.Default.Store,
                                    contentDescription = biz.businessName,
                                    tint = if (isActive) EmeraldPrimary else NavyPrimary
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(biz.businessName, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${UserRole.fromCode(biz.role).label} · ${biz.status}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isActive) {
                                    Text("Active", color = EmeraldPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateCloudBusinessDialog(
            initialName = settings.businessName,
            initialCountryCode = settings.countryCode,
            initialTaxId = settings.taxId,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, country, taxId, taxEnabled, taxInclusive ->
                showCreateDialog = false
                onCreateBusiness(name, country, taxId, taxEnabled, taxInclusive)
            }
        )
    }

    if (showJoinDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            title = { Text("Join Business with Invite Code") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the invite code shared by the business owner. You must be signed in with the exact Google email they invited.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        label = { Text("Invite Code (e.g. BM-1A2B3C4D)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("invite_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showJoinDialog = false
                        onJoinWithInvite(code)
                    },
                    enabled = code.trim().length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.testTag("confirm_join_invite_button")
                ) {
                    Text("Join")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CloudLinkRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    bg: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(12.dp),
        color = bg.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CreateCloudBusinessDialog(
    initialName: String,
    initialCountryCode: String,
    initialTaxId: String,
    onDismiss: () -> Unit,
    onCreate: (String, CountryProfile, String, Boolean, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedCountry by remember { mutableStateOf(CountryRegistry.get(initialCountryCode)) }
    var taxId by remember { mutableStateOf(initialTaxId) }
    var taxEnabled by remember { mutableStateOf(false) }
    var taxInclusive by remember { mutableStateOf(true) }
    var countryMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Cloud Business") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Business Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("cloud_biz_name_input")
                )
                Box {
                    OutlinedButton(
                        onClick = { countryMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("${selectedCountry.name} (${selectedCountry.currencyCode} · ${selectedCountry.taxSystem})")
                    }
                    DropdownMenu(
                        expanded = countryMenuExpanded,
                        onDismissRequest = { countryMenuExpanded = false }
                    ) {
                        CountryRegistry.countries.forEach { country ->
                            DropdownMenuItem(
                                text = { Text("${country.name} (${country.currencyCode})") },
                                onClick = {
                                    selectedCountry = country
                                    countryMenuExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = taxId,
                    onValueChange = { taxId = it },
                    label = { Text("${selectedCountry.taxIdLabel} (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Enable ${selectedCountry.taxSystem} on POS")
                    Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
                }
                if (taxEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Tax-inclusive prices")
                        Switch(checked = taxInclusive, onCheckedChange = { taxInclusive = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, selectedCountry, taxId, taxEnabled, taxInclusive) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("confirm_create_biz_button")
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
