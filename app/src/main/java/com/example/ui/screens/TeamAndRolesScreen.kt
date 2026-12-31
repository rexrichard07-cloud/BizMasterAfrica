package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudBranch
import com.example.data.cloud.CloudInvite
import com.example.data.cloud.CloudMember
import com.example.data.cloud.UserRole
import com.example.ui.components.NavyHeader
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamAndRolesScreen(
    activeRole: UserRole,
    currentUid: String?,
    members: List<CloudMember>,
    invites: List<CloudInvite>,
    branches: List<CloudBranch>,
    lastGeneratedInviteCode: String?,
    onBack: () -> Unit,
    onInviteEmployee: (email: String, role: UserRole, branchIds: List<String>) -> Unit,
    onClearLastInviteCode: () -> Unit,
    onRevokeInvite: (String) -> Unit,
    onUpdateMemberRole: (CloudMember, UserRole) -> Unit,
    onUpdateMemberBranches: (CloudMember, List<String>) -> Unit,
    onSetMemberStatus: (CloudMember, String) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler { onBack() }
    val clipboard = LocalClipboardManager.current
    val canInvite = activeRole == UserRole.OWNER
    var showInviteDialog by remember { mutableStateOf(false) }
    var editingBranchesMember by remember { mutableStateOf<CloudMember?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (canInvite) {
                FloatingActionButton(
                    onClick = { showInviteDialog = true },
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("invite_employee_fab")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "Invite employee")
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
                title = "Team & Roles",
                subtitle = "${members.size} member(s) · Your role: ${activeRole.label}",
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!lastGeneratedInviteCode.isNullOrBlank()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = EmeraldContainer),
                            border = BorderStroke(1.dp, EmeraldPrimary)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Invite Code Ready", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                                    Text(lastGeneratedInviteCode, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = NavyPrimary)
                                    Text("Share this code with your employee to sign in and join.", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(lastGeneratedInviteCode))
                                        onNotify("Invite code copied")
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy invite code", tint = EmeraldPrimary)
                                }
                                TextButton(onClick = onClearLastInviteCode) { Text("Done") }
                            }
                        }
                    }
                }

                item {
                    Text("Authorized Team Members", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }

                if (members.isEmpty()) {
                    item {
                        Text(
                            "Only Owners and Managers can view the full team directory.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(members, key = { it.userId }) { member ->
                        val isSelf = member.userId == currentUid
                        var menuOpen by remember { mutableStateOf(false) }
                        val roleObj = UserRole.fromCode(member.role)
                        val isRevoked = member.status == "REVOKED"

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
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            member.displayName + if (isSelf) " (You)" else "",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(member.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(
                                        color = if (isRevoked) CoralContainer else NavyContainer,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            if (isRevoked) "REVOKED" else roleObj.label,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isRevoked) CoralDanger else NavyPrimary
                                        )
                                    }
                                }
                                Text(roleObj.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val branchNames = if (member.role == UserRole.OWNER.name) {
                                    "All branches"
                                } else {
                                    val branchLookup = branches.associateBy { it.id }
                                    member.branchIds.map { branchLookup[it]?.name ?: it }.ifEmpty { listOf("hq") }.joinToString(", ")
                                }
                                Text(
                                    "Branches: $branchNames",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NavyPrimary,
                                    fontWeight = FontWeight.Medium
                                )

                                if (canInvite && !isSelf && member.role != UserRole.OWNER.name) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box {
                                            OutlinedButton(
                                                onClick = { menuOpen = true },
                                                modifier = Modifier.height(48.dp),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Text("Change Role")
                                            }
                                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                                UserRole.employeeRoles.forEach { r ->
                                                    DropdownMenuItem(
                                                        text = { Text(r.label) },
                                                        onClick = {
                                                            menuOpen = false
                                                            onUpdateMemberRole(member, r)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { editingBranchesMember = member },
                                            modifier = Modifier.height(48.dp).testTag("edit_branches_${member.userId}"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Branches")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onSetMemberStatus(member, if (isRevoked) "ACTIVE" else "REVOKED")
                                            },
                                            modifier = Modifier.height(48.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                if (isRevoked) "Restore" else "Revoke",
                                                color = if (isRevoked) EmeraldPrimary else CoralDanger
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (invites.isNotEmpty()) {
                    item {
                        Text(
                            "Invites (${invites.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(invites, key = { it.id }) { invite ->
                        val invStatusColor = when (invite.status) {
                            "ACCEPTED" -> EmeraldPrimary
                            "REVOKED" -> CoralDanger
                            else -> AmberWarning
                        }
                        val invStatusBg = when (invite.status) {
                            "ACCEPTED" -> EmeraldContainer
                            "REVOKED" -> CoralContainer
                            else -> AmberContainer
                        }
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
                                    Text(invite.email, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${UserRole.fromCode(invite.role).label} · Code: ${invite.id}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(color = invStatusBg, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        invite.status,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = invStatusColor
                                    )
                                }
                                if (canInvite && invite.status == "PENDING") {
                                    TextButton(onClick = { onRevokeInvite(invite.id) }) {
                                        Text("Revoke", color = CoralDanger)
                                    }
                                }
                            }
                        }
                    }
                }

                // 6-Role Permissions Guide
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Security, contentDescription = null, tint = NavyPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Role Permissions Guide", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            UserRole.entries.forEach { role ->
                                Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text(role.label, fontWeight = FontWeight.SemiBold, color = NavyPrimary)
                                    Text(role.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        var email by remember { mutableStateOf("") }
        var selectedRole by remember { mutableStateOf(UserRole.CASHIER) }
        var roleMenuOpen by remember { mutableStateOf(false) }
        val availableBranchIds = remember(branches) {
            if (branches.isEmpty()) listOf("hq") else branches.map { it.id }
        }
        var selectedBranches by remember(availableBranchIds) {
            mutableStateOf(setOf(availableBranchIds.first()))
        }

        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            title = { Text("Invite Employee") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Employee Google Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("invite_email_input")
                    )
                    Box {
                        OutlinedButton(
                            onClick = { roleMenuOpen = true },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Role: ${selectedRole.label}")
                        }
                        DropdownMenu(expanded = roleMenuOpen, onDismissRequest = { roleMenuOpen = false }) {
                            UserRole.employeeRoles.forEach { r ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(r.label, fontWeight = FontWeight.SemiBold)
                                            Text(r.summary, style = MaterialTheme.typography.labelSmall)
                                        }
                                    },
                                    onClick = {
                                        selectedRole = r
                                        roleMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        "Assign Branch Access (at least 1):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (branches.isEmpty()) {
                            FilterChip(
                                selected = true,
                                onClick = {},
                                label = { Text("Head Office (hq)") }
                            )
                        } else {
                            branches.forEach { branch ->
                                val checked = branch.id in selectedBranches
                                FilterChip(
                                    selected = checked,
                                    onClick = {
                                        selectedBranches = if (checked) {
                                            if (selectedBranches.size > 1) selectedBranches - branch.id else selectedBranches
                                        } else {
                                            selectedBranches + branch.id
                                        }
                                    },
                                    label = { Text(branch.name) },
                                    modifier = Modifier.testTag("invite_branch_chip_${branch.id}")
                                )
                            }
                        }
                    }
                    Text(
                        "Branch and role permissions are enforced both in the app and on the Cloud Firestore server.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showInviteDialog = false
                        val branchIds = selectedBranches.toList().ifEmpty { listOf("hq") }
                        onInviteEmployee(email, selectedRole, branchIds)
                    },
                    enabled = email.contains("@") && selectedBranches.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.testTag("confirm_invite_employee_button")
                ) {
                    Text("Create Invite")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingBranchesMember?.let { member ->
        var selected by remember(member.userId) {
            mutableStateOf(member.branchIds.toSet().ifEmpty { setOf(branches.firstOrNull()?.id ?: "hq") })
        }
        AlertDialog(
            onDismissRequest = { editingBranchesMember = null },
            title = { Text("Branches for ${member.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Select which branches this employee can view and sync.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val options = if (branches.isEmpty()) listOf("hq" to "Head Office (hq)") else branches.map { it.id to it.name }
                        options.forEach { (id, label) ->
                            val checked = id in selected
                            FilterChip(
                                selected = checked,
                                onClick = {
                                    selected = if (checked) {
                                        if (selected.size > 1) selected - id else selected
                                    } else {
                                        selected + id
                                    }
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("member_branch_chip_$id")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editingBranchesMember = null
                        onUpdateMemberBranches(member, selected.toList().ifEmpty { listOf("hq") })
                    },
                    enabled = selected.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.testTag("save_member_branches_button")
                ) {
                    Text("Save Branches")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBranchesMember = null }) { Text("Cancel") }
            }
        )
    }
}
