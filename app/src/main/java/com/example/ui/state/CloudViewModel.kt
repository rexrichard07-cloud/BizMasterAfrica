package com.example.ui.state

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BizMasterApp
import com.example.data.cloud.AuthHelper
import com.example.data.cloud.CloudAuthUser
import com.example.data.cloud.CloudBranch
import com.example.data.cloud.CloudBusinessMembership
import com.example.data.cloud.CloudDevice
import com.example.data.cloud.CloudInvite
import com.example.data.cloud.CloudMember
import com.example.data.cloud.CloudSyncStatus
import com.example.data.cloud.RemoteMonitorSnapshot
import com.example.data.cloud.UserRole
import com.example.data.preferences.BusinessSettings
import com.example.data.tax.CountryProfile
import com.example.data.tax.CountryRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CloudViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as BizMasterApp).container
    private val cloudRepo = container.cloudRepository
    private val syncManager = container.cloudSyncManager
    private val settingsRepo = container.settingsRepository
    private val networkMonitor = container.networkMonitor
    private val localRepo = container.repository

    private val _cloudUser = MutableStateFlow(AuthHelper.currentUser())
    val cloudUser: StateFlow<CloudAuthUser?> = _cloudUser.asStateFlow()

    private val _authBusy = MutableStateFlow(false)
    val authBusy: StateFlow<Boolean> = _authBusy.asStateFlow()

    private val _syncBusy = MutableStateFlow(false)
    val syncBusy: StateFlow<Boolean> = _syncBusy.asStateFlow()

    private val _lastInviteCode = MutableStateFlow<String?>(null)
    val lastInviteCode: StateFlow<String?> = _lastInviteCode.asStateFlow()

    private val _message = MutableSharedFlow<String>()
    val message: SharedFlow<String> = _message.asSharedFlow()

    val syncStatus: StateFlow<CloudSyncStatus> = syncManager.syncStatus
    val lastSyncError: StateFlow<String?> = syncManager.lastSyncError

    val settings: StateFlow<BusinessSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessSettings())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val myBusinesses: StateFlow<List<CloudBusinessMembership>> = _cloudUser
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid -> cloudRepo.observeMyBusinesses(uid) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val activeSessionKey: StateFlow<Pair<String?, String>> = combine(
        _cloudUser.map { it?.uid }.distinctUntilChanged(),
        settings.map { it.activeCloudBusinessId }.distinctUntilChanged()
    ) { uid, bizId -> uid to bizId }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null to "")

    val ownMembership: StateFlow<CloudMember?> = activeSessionKey
        .flatMapLatest { (uid, bizId) ->
            if (uid.isNullOrBlank() || bizId.isBlank()) flowOf(null)
            else cloudRepo.observeOwnMembership(bizId, uid)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val activeRole: StateFlow<UserRole> = combine(settings, ownMembership, _cloudUser) { s, member, user ->
        if (user == null || s.activeCloudBusinessId.isBlank()) {
            UserRole.OWNER // Standalone local offline owner mode keeps full access
        } else if (member != null && member.status == "ACTIVE") {
            UserRole.fromCode(member.role)
        } else {
            UserRole.fromCode(s.activeCloudRole)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserRole.OWNER)

    val isRevoked: StateFlow<Boolean> = syncStatus
        .map { it == CloudSyncStatus.REVOKED }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val allowedBranchIds: StateFlow<List<String>?> = combine(activeRole, ownMembership, settings, _cloudUser) { role, member, s, user ->
        if (user == null || s.activeCloudBusinessId.isBlank() || role == UserRole.OWNER) {
            null // Owners and standalone offline mode can access all branches
        } else {
            member?.branchIds?.filter { it.isNotBlank() }?.distinct()?.ifEmpty { listOf("hq") }
                ?: emptyList() // Wait until membership arrives before querying employee branches
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val cloudMembers: StateFlow<List<CloudMember>> = combine(activeSessionKey, activeRole) { key, role ->
        Triple(key.first, key.second, role)
    }.flatMapLatest { (uid, bizId, role) ->
        if (uid.isNullOrBlank() || bizId.isBlank() || (role != UserRole.OWNER && role != UserRole.MANAGER)) {
            flowOf(emptyList())
        } else {
            cloudRepo.observeMembers(bizId)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudInvites: StateFlow<List<CloudInvite>> = combine(activeSessionKey, activeRole) { key, role ->
        Triple(key.first, key.second, role)
    }.flatMapLatest { (uid, bizId, role) ->
        if (uid.isNullOrBlank() || bizId.isBlank() || (role != UserRole.OWNER && role != UserRole.MANAGER)) {
            flowOf(emptyList())
        } else {
            cloudRepo.observeInvites(bizId)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val allCloudBranches: StateFlow<List<CloudBranch>> = activeSessionKey
        .flatMapLatest { (uid, bizId) ->
            if (uid.isNullOrBlank() || bizId.isBlank()) flowOf(emptyList())
            else cloudRepo.observeBranches(bizId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudBranches: StateFlow<List<CloudBranch>> = combine(allCloudBranches, allowedBranchIds) { branches, allowed ->
        if (allowed == null) branches else branches.filter { it.id in allowed }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cloudDevices: StateFlow<List<CloudDevice>> = combine(activeSessionKey, activeRole) { key, role ->
        Triple(key.first, key.second, role)
    }.flatMapLatest { (uid, bizId, role) ->
        if (uid.isNullOrBlank() || bizId.isBlank() || role != UserRole.OWNER) {
            flowOf(emptyList())
        } else {
            cloudRepo.observeDevices(bizId)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val remoteMonitor: StateFlow<RemoteMonitorSnapshot> = combine(
        activeSessionKey,
        activeRole,
        allowedBranchIds
    ) { key, role, allowed ->
        Triple(key, role, allowed)
    }.flatMapLatest { (key, role, allowed) ->
        val (uid, bizId) = key
        if (uid.isNullOrBlank() || bizId.isBlank() || !role.canViewRemoteMonitor) {
            flowOf(RemoteMonitorSnapshot())
        } else {
            val salesFlow = cloudRepo.observeRemoteSales(bizId, allowed)
            val expFlow = if (role.canViewExpenses) cloudRepo.observeRemoteExpenses(bizId, allowed) else flowOf(emptyList())
            val prodFlow = cloudRepo.observeRemoteProducts(bizId, allowed)
            val custFlow = if (role.canManageCustomers || role == UserRole.VIEWER) {
                cloudRepo.observeRemoteCustomers(bizId, allowed)
            } else {
                flowOf(emptyList())
            }
            val branchFlow = cloudBranches
            val logFlow = if (role == UserRole.OWNER || role == UserRole.MANAGER || role == UserRole.ACCOUNTANT) {
                cloudRepo.observeAuditLogs(bizId)
            } else {
                flowOf(emptyList())
            }
            combine(salesFlow, expFlow, prodFlow, custFlow, branchFlow, logFlow) { vals ->
                @Suppress("UNCHECKED_CAST")
                RemoteMonitorSnapshot(
                    sales = vals[0] as List<com.example.data.cloud.CloudSale>,
                    expenses = vals[1] as List<com.example.data.cloud.CloudExpense>,
                    products = vals[2] as List<com.example.data.cloud.CloudProduct>,
                    customers = vals[3] as List<com.example.data.cloud.CloudCustomer>,
                    branches = vals[4] as List<CloudBranch>,
                    auditLogs = vals[5] as List<com.example.data.cloud.CloudAuditLog>,
                    lastUpdatedMs = System.currentTimeMillis()
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RemoteMonitorSnapshot())

    init {
        // Watch own device revocation & member revocation in real time
        viewModelScope.launch {
            combine(activeSessionKey, settings.map { it.cloudDeviceId }.distinctUntilChanged()) { key, devId ->
                Triple(key.first, key.second, devId)
            }.flatMapLatest { (uid, bizId, devId) ->
                if (uid.isNullOrBlank() || bizId.isBlank() || devId.isBlank()) flowOf("ACTIVE")
                else cloudRepo.observeOwnDeviceStatus(bizId, devId)
            }.collect { status ->
                if (status == "REVOKED") {
                    syncManager.setRevoked()
                    _message.emit("Access revoked: this device was disconnected by the business owner.")
                }
            }
        }

        viewModelScope.launch {
            ownMembership.collect { member ->
                if (member != null) {
                    if (member.status == "REVOKED") {
                        syncManager.setRevoked()
                        _message.emit("Your account access was revoked by the business owner.")
                    } else if (member.role != settings.value.activeCloudRole) {
                        settingsRepo.setActiveCloudRole(member.role)
                    }
                }
            }
        }

        // Automatically run bidirectional sync when internet returns or new offline items queue up
        viewModelScope.launch {
            combine(
                isOnline,
                activeSessionKey,
                localRepo.pendingSyncCount,
                allowedBranchIds
            ) { online, key, pending, allowed ->
                Pair(online && !key.first.isNullOrBlank() && key.second.isNotBlank(), Pair(pending, allowed))
            }
                .distinctUntilChanged()
                .filter { (ready, _) -> ready }
                .collect { (_, meta) ->
                    val allowed = meta.second
                    if (syncStatus.value != CloudSyncStatus.REVOKED) {
                        syncManager.syncPendingOutbox(allowedBranches = allowed)
                    }
                }
        }
    }

    fun attemptAutoSignIn(context: Context) {
        viewModelScope.launch {
            val user = AuthHelper.attemptAutoSignIn(context)
            _cloudUser.value = user
            if (user != null && settings.value.activeCloudBusinessId.isNotBlank()) {
                syncManager.syncPendingOutbox(allowedBranches = allowedBranchIds.value)
            }
        }
    }

    fun signInWithGoogle(context: Context) {
        if (_authBusy.value) return
        viewModelScope.launch {
            _authBusy.value = true
            AuthHelper.signInWithGoogle(context)
                .onSuccess { user ->
                    _cloudUser.value = user
                    _message.emit("Signed in as ${user.email}")
                    if (settings.value.activeCloudBusinessId.isNotBlank()) {
                        syncManager.syncPendingOutbox(allowedBranches = allowedBranchIds.value)
                    }
                }
                .onFailure { err ->
                    _message.emit(err.message ?: "Google Sign-In failed")
                }
            _authBusy.value = false
        }
    }

    fun signOut(context: Context) {
        viewModelScope.launch {
            AuthHelper.signOut(context)
            _cloudUser.value = null
            syncManager.setSignedOut()
            _message.emit("Signed out. Local offline data remains safe on this device.")
        }
    }

    fun leaveCloudMode() {
        viewModelScope.launch {
            settingsRepo.clearCloudContext()
            syncManager.setSignedOut()
            _message.emit("Switched to local offline-only mode.")
        }
    }

    fun createBusiness(
        name: String,
        country: CountryProfile,
        taxId: String,
        taxEnabled: Boolean,
        taxInclusive: Boolean
    ) {
        viewModelScope.launch {
            _syncBusy.value = true
            val deviceId = settingsRepo.getOrCreateDeviceId()
            cloudRepo.createBusiness(name, country, taxId, taxEnabled, taxInclusive, deviceId)
                .onSuccess { membership ->
                    settingsRepo.setActiveCloudBusiness(membership.businessId, membership.businessName, membership.role)
                    settingsRepo.setActiveCloudBranch("hq", "Head Office (${country.name})")
                    settingsRepo.applyCountryProfile(country)
                    localRepo.ensureCountryTaxCategories(country)
                    _message.emit("Cloud business '${membership.businessName}' created!")
                    syncManager.uploadFullSnapshot(allowedBranches = null)
                }
                .onFailure { _message.emit(it.message ?: "Could not create cloud business.") }
            _syncBusy.value = false
        }
    }

    fun selectBusiness(membership: CloudBusinessMembership) {
        viewModelScope.launch {
            val deviceId = settingsRepo.getOrCreateDeviceId()
            val role = UserRole.fromCode(membership.role)
            val branchScope = if (role == UserRole.OWNER) null else membership.branchIds.ifEmpty { listOf("hq") }
            settingsRepo.setActiveCloudBusiness(membership.businessId, membership.businessName, role.name)
            val status = cloudRepo.registerOrHeartbeatDevice(membership.businessId, deviceId, role)
            status.onSuccess { st ->
                if (st == "REVOKED") {
                    syncManager.setRevoked()
                    _message.emit("This device is revoked for ${membership.businessName}.")
                } else {
                    _message.emit("Connected to ${membership.businessName} as ${role.label}")
                    syncManager.syncPendingOutbox(allowedBranches = branchScope)
                }
            }.onFailure {
                _message.emit(it.message ?: "Connected offline to ${membership.businessName}")
            }
        }
    }

    fun acceptInvite(inviteCode: String) {
        viewModelScope.launch {
            _syncBusy.value = true
            val deviceId = settingsRepo.getOrCreateDeviceId()
            cloudRepo.acceptInvite(inviteCode, deviceId)
                .onSuccess { membership ->
                    val branchScope = membership.branchIds.ifEmpty { listOf("hq") }
                    settingsRepo.setActiveCloudBusiness(membership.businessId, membership.businessName, membership.role)
                    settingsRepo.setActiveCloudBranch(branchScope.first(), branchScope.first())
                    _message.emit("Joined ${membership.businessName} as ${UserRole.fromCode(membership.role).label}")
                    syncManager.syncPendingOutbox(allowedBranches = branchScope)
                }
                .onFailure { _message.emit(it.message ?: "Could not accept invite code.") }
            _syncBusy.value = false
        }
    }

    fun inviteEmployee(email: String, role: UserRole, branchIds: List<String>) {
        val bizId = settings.value.activeCloudBusinessId
        val bizName = settings.value.activeCloudBusinessName.ifBlank { settings.value.businessName }
        if (bizId.isBlank()) {
            emit("Connect or create a cloud business first.")
            return
        }
        viewModelScope.launch {
            cloudRepo.createInvite(bizId, bizName, email, role, branchIds)
                .onSuccess { code ->
                    _lastInviteCode.value = code
                    _message.emit("Invite created: $code")
                }
                .onFailure { _message.emit(it.message ?: "Could not create invite.") }
        }
    }

    fun clearLastInviteCode() {
        _lastInviteCode.value = null
    }

    fun revokeInvite(code: String) {
        val bizId = settings.value.activeCloudBusinessId
        if (bizId.isBlank()) return
        viewModelScope.launch {
            cloudRepo.revokeInvite(bizId, code)
                .onSuccess { _message.emit("Invite $code revoked") }
                .onFailure { _message.emit(it.message ?: "Could not revoke invite") }
        }
    }

    fun updateMemberRole(member: CloudMember, role: UserRole) {
        val bizId = settings.value.activeCloudBusinessId
        if (bizId.isBlank()) return
        viewModelScope.launch {
            cloudRepo.updateMemberRoleAndStatus(bizId, member, role, member.status)
                .onSuccess { _message.emit("Updated ${member.displayName} to ${role.label}") }
                .onFailure { _message.emit(it.message ?: "Could not update member role") }
        }
    }

    fun setMemberStatus(member: CloudMember, status: String) {
        val bizId = settings.value.activeCloudBusinessId
        if (bizId.isBlank()) return
        viewModelScope.launch {
            cloudRepo.updateMemberRoleAndStatus(bizId, member, UserRole.fromCode(member.role), status)
                .onSuccess {
                    val label = if (status == "REVOKED") "revoked" else "restored"
                    _message.emit("${member.displayName} access $label")
                }
                .onFailure { _message.emit(it.message ?: "Could not update member access") }
        }
    }

    fun updateMemberBranches(member: CloudMember, branchIds: List<String>) {
        val bizId = settings.value.activeCloudBusinessId
        if (bizId.isBlank()) return
        val safeBranches = branchIds.filter { it.isNotBlank() }.distinct().ifEmpty { listOf("hq") }
        viewModelScope.launch {
            cloudRepo.updateMemberRoleAndStatus(
                businessId = bizId,
                member = member,
                newRole = UserRole.fromCode(member.role),
                newStatus = member.status,
                branchIds = safeBranches
            )
                .onSuccess { _message.emit("Updated branches for ${member.displayName}") }
                .onFailure { _message.emit(it.message ?: "Could not update branch access") }
        }
    }

    fun saveBranch(
        branchId: String?,
        name: String,
        country: CountryProfile,
        taxId: String,
        defaultTaxRatePercent: Double,
        taxEnabled: Boolean,
        taxInclusive: Boolean,
        address: String,
        phone: String,
        active: Boolean = true
    ) {
        val bizId = settings.value.activeCloudBusinessId
        if (bizId.isBlank()) {
            emit("Create or select a cloud business first.")
            return
        }
        viewModelScope.launch {
            cloudRepo.saveBranch(
                businessId = bizId,
                branchId = branchId,
                name = name,
                country = country,
                taxId = taxId,
                defaultTaxRatePercent = defaultTaxRatePercent,
                taxEnabled = taxEnabled,
                taxInclusive = taxInclusive,
                address = address,
                phone = phone,
                active = active
            ).onSuccess { branch ->
                _message.emit("Branch '${branch.name}' saved")
            }.onFailure { _message.emit(it.message ?: "Could not save branch") }
        }
    }

    fun switchBranch(branch: CloudBranch) {
        val allowed = allowedBranchIds.value
        if (activeRole.value != UserRole.OWNER && allowed != null && branch.id !in allowed) {
            emit("You are not assigned to branch '${branch.name}'.")
            return
        }
        viewModelScope.launch {
            settingsRepo.setActiveCloudBranch(branch.id, branch.name)
            val country = CountryRegistry.get(branch.countryCode)
            settingsRepo.applyCountryProfile(country)
            settingsRepo.updateTaxSettings(
                taxEnabled = branch.taxEnabled,
                taxInclusive = branch.taxInclusive,
                taxSystem = branch.taxSystem,
                taxId = branch.taxId,
                taxIdLabel = branch.taxIdLabel,
                invoiceTitle = branch.invoiceTitle
            )
            localRepo.ensureCountryTaxCategories(country)
            _message.emit("Switched to branch '${branch.name}' (${branch.currencyCode})")
            if (isOnline.value && syncStatus.value != CloudSyncStatus.REVOKED) {
                syncManager.syncPendingOutbox(allowedBranches = allowed)
            }
        }
    }

    fun setDeviceStatus(device: CloudDevice, status: String) {
        val bizId = settings.value.activeCloudBusinessId
        if (bizId.isBlank()) return
        viewModelScope.launch {
            cloudRepo.setDeviceStatus(bizId, device, status)
                .onSuccess {
                    val verb = if (status == "REVOKED") "revoked" else "restored"
                    _message.emit("Device '${device.deviceName}' $verb")
                }
                .onFailure { _message.emit(it.message ?: "Could not update device status") }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _syncBusy.value = true
            syncManager.syncPendingOutbox(
                forceRetryAll = true,
                allowedBranches = allowedBranchIds.value
            )
                .onSuccess { count -> _message.emit("Synced $count record(s) with cloud") }
                .onFailure { _message.emit(it.message ?: "Sync failed") }
            _syncBusy.value = false
        }
    }

    fun uploadAllLocalRecords() {
        viewModelScope.launch {
            _syncBusy.value = true
            syncManager.uploadFullSnapshot(allowedBranches = allowedBranchIds.value)
                .onSuccess { count -> _message.emit("Uploaded $count record(s) to cloud") }
                .onFailure { _message.emit(it.message ?: "Upload failed") }
            _syncBusy.value = false
        }
    }

    private fun emit(text: String) {
        viewModelScope.launch { _message.emit(text) }
    }
}
