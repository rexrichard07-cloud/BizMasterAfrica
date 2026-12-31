package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudAuthUser
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.UserRole
import com.example.data.local.SyncOutboxEntity
import com.example.data.preferences.BusinessSettings
import com.example.ui.components.NavyHeader
import com.example.ui.components.OfflineStatusPill
import com.example.ui.i18n.AppStrings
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
fun MoreScreen(
    settings: BusinessSettings,
    strings: AppStrings,
    isOnline: Boolean,
    customerCount: Int,
    outstandingDebtTotal: Double,
    expenseCount: Int,
    pendingSyncCount: Int,
    syncOutbox: List<SyncOutboxEntity>,
    onOpenCustomers: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockApp: () -> Unit,
    cloudUser: CloudAuthUser? = null,
    activeRole: UserRole = UserRole.OWNER,
    syncStatus: CloudSyncStatus = CloudSyncStatus.SIGNED_OUT,
    onOpenCloudAccount: () -> Unit = {},
    onOpenRemoteMonitor: () -> Unit = {},
    onOpenBranches: () -> Unit = {},
    onOpenTeamRoles: () -> Unit = {},
    onOpenDevices: () -> Unit = {}
) {
    var showSyncDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = strings.navMore,
            subtitle = settings.businessName,
            bottomContent = {
                OfflineStatusPill(
                    isOnline = isOnline,
                    offlineText = strings.offlineLocal,
                    onlineText = strings.onlineLocal
                )
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(EmeraldContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Storefront, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(28.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(settings.businessName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${settings.ownerName} · ${settings.currencyCode}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                MoreMenuTile(
                    title = "Cloud & Accounts",
                    subtitle = when {
                        cloudUser == null -> "Sign in with Google for cloud sync & multi-device access"
                        settings.activeCloudBusinessId.isBlank() -> "${cloudUser.email} · Tap to create or join a business"
                        syncStatus == CloudSyncStatus.REVOKED -> "Access revoked by owner"
                        else -> "${settings.activeCloudBusinessName} · ${activeRole.label} · ${settings.activeCloudBranchName}"
                    },
                    icon = if (syncStatus == CloudSyncStatus.SYNCED) Icons.Default.CloudDone else Icons.Default.CloudSync,
                    accent = if (syncStatus == CloudSyncStatus.REVOKED) CoralDanger else EmeraldPrimary,
                    container = if (syncStatus == CloudSyncStatus.REVOKED) CoralContainer else EmeraldContainer,
                    testTag = "more_cloud_account_tile",
                    onClick = onOpenCloudAccount
                )
            }

            if (cloudUser != null && settings.activeCloudBusinessId.isNotBlank()) {
                if (activeRole.canViewRemoteMonitor) {
                    item {
                        MoreMenuTile(
                            title = "Remote Monitor",
                            subtitle = "Live multi-branch sales, expenses, profit & audit logs",
                            icon = Icons.Default.MonitorHeart,
                            accent = EmeraldPrimary,
                            container = EmeraldContainer,
                            testTag = "more_remote_monitor_tile",
                            onClick = onOpenRemoteMonitor
                        )
                    }
                }
                item {
                    MoreMenuTile(
                        title = "Branches",
                        subtitle = "Active: ${settings.activeCloudBranchName} (${settings.countryName})",
                        icon = Icons.Default.Public,
                        accent = NavyPrimary,
                        container = NavyContainer,
                        testTag = "more_branches_tile",
                        onClick = onOpenBranches
                    )
                }
                if (activeRole == UserRole.OWNER || activeRole == UserRole.MANAGER) {
                    item {
                        MoreMenuTile(
                            title = "Team & Roles",
                            subtitle = "Invite employees & manage the 6 access roles",
                            icon = Icons.Default.Groups,
                            accent = AmberWarning,
                            container = AmberContainer,
                            testTag = "more_team_roles_tile",
                            onClick = onOpenTeamRoles
                        )
                    }
                }
                if (activeRole == UserRole.OWNER) {
                    item {
                        MoreMenuTile(
                            title = "Authorized Devices",
                            subtitle = "View connected phones & revoke access",
                            icon = Icons.Default.Devices,
                            accent = CoralDanger,
                            container = CoralContainer,
                            testTag = "more_devices_tile",
                            onClick = onOpenDevices
                        )
                    }
                }
            }

            if (activeRole.canManageCustomers || activeRole == UserRole.VIEWER) {
                item {
                    MoreMenuTile(
                        title = strings.customersAndDebts,
                        subtitle = "$customerCount customer(s) · ${Formatters.formatMoney(outstandingDebtTotal, settings.currencyCode)} owing",
                        icon = Icons.Default.People,
                        accent = AmberWarning,
                        container = AmberContainer,
                        testTag = "more_customers_tile",
                        onClick = onOpenCustomers
                    )
                }
            }

            if (activeRole.canViewExpenses) {
                item {
                    MoreMenuTile(
                        title = strings.expenses,
                        subtitle = "$expenseCount expense record(s)",
                        icon = Icons.Default.ReceiptLong,
                        accent = CoralDanger,
                        container = CoralContainer,
                        testTag = "more_expenses_tile",
                        onClick = onOpenExpenses
                    )
                }
            }

            item {
                MoreMenuTile(
                    title = strings.settings,
                    subtitle = "Profile, logo, currency, language, tax, printers & PIN",
                    icon = Icons.Default.Settings,
                    accent = NavyPrimary,
                    container = NavyContainer,
                    testTag = "more_settings_tile",
                    onClick = onOpenSettings
                )
            }

            item {
                MoreMenuTile(
                    title = "Offline Sync Queue",
                    subtitle = if (settings.activeCloudBusinessId.isNotBlank()) {
                        "$pendingSyncCount pending change(s) · auto-syncs when online"
                    } else {
                        "$pendingSyncCount local change(s) queued offline"
                    },
                    icon = Icons.Default.CloudSync,
                    accent = EmeraldPrimary,
                    container = EmeraldContainer,
                    onClick = { showSyncDialog = true }
                )
            }

            if (settings.pinEnabled) {
                item {
                    MoreMenuTile(
                        title = "Lock App Now",
                        subtitle = "Require PIN code to reopen BizMaster Africa",
                        icon = Icons.Default.Lock,
                        accent = NavyPrimary,
                        container = NavyContainer,
                        onClick = onLockApp
                    )
                }
            }
        }
    }

    if (showSyncDialog) {
        AlertDialog(
            onDismissRequest = { showSyncDialog = false },
            title = { Text("Sync Readiness Queue") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "All records are stored locally first so the app works offline. When signed in to a cloud business, queued changes automatically synchronize to Cloud Firestore as soon as internet returns.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (syncOutbox.isEmpty()) {
                        Text("No local changes queued yet.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(syncOutbox.take(40), key = { it.id }) { item ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${item.entityType} · ${item.action}", style = MaterialTheme.typography.labelMedium, color = NavyPrimary)
                                        Text(item.payloadSummary, style = MaterialTheme.typography.bodySmall)
                                        Text(Formatters.formatDateTime(item.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSyncDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun MoreMenuTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    container: Color,
    testTag: String = "",
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(container),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
