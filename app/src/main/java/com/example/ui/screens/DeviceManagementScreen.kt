package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudDevice
import com.example.data.cloud.UserRole
import com.example.ui.components.NavyHeader
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyPrimary
import com.example.util.Formatters

@Composable
fun DeviceManagementScreen(
    activeRole: UserRole,
    currentDeviceId: String,
    devices: List<CloudDevice>,
    onBack: () -> Unit,
    onSetDeviceStatus: (CloudDevice, String) -> Unit
) {
    BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        NavyHeader(
            title = "Authorized Devices",
            subtitle = "${devices.count { it.status == "ACTIVE" }} active · ${devices.count { it.status == "REVOKED" }} revoked",
            onBack = onBack
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Devices, contentDescription = null, tint = NavyPrimary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            "Revoking a device blocks it immediately from writing sales, stock, customers, or expenses to Cloud Firestore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (devices.isEmpty()) {
                item {
                    Text(
                        if (activeRole == UserRole.OWNER) "No devices registered yet." else "Only the business owner can manage authorized devices.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(devices, key = { it.deviceId }) { dev ->
                    val isRevoked = dev.status == "REVOKED"
                    val isThisDevice = dev.deviceId == currentDeviceId
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, if (isRevoked) CoralDanger.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.PhoneAndroid,
                                    contentDescription = dev.deviceName,
                                    tint = if (isRevoked) CoralDanger else EmeraldPrimary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        dev.deviceName + if (isThisDevice) " (This Phone)" else "",
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "${dev.userEmail} · ${UserRole.fromCode(dev.role).label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = if (isRevoked) CoralContainer else EmeraldContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        dev.status,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRevoked) CoralDanger else EmeraldPrimary
                                    )
                                }
                            }
                            Text(
                                "${dev.platform} · Last seen: ${dev.lastSeenAt?.let { Formatters.formatDateTime(it.time) } ?: "Recently"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (activeRole == UserRole.OWNER && !isThisDevice) {
                                OutlinedButton(
                                    onClick = {
                                        onSetDeviceStatus(dev, if (isRevoked) "ACTIVE" else "REVOKED")
                                    },
                                    modifier = Modifier.height(48.dp).testTag("toggle_device_${dev.deviceId}"),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        if (isRevoked) "Restore Device" else "Revoke Access",
                                        color = if (isRevoked) EmeraldPrimary else CoralDanger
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
