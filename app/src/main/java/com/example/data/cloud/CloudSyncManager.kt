package com.example.data.cloud

import android.util.Log
import com.example.data.local.BizMasterDatabase
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.preferences.SettingsRepository
import com.example.util.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class CloudSyncManager(
    private val database: BizMasterDatabase,
    private val cloudRepo: CloudBusinessRepository,
    private val settingsRepo: SettingsRepository,
    private val networkMonitor: NetworkMonitor
) {
    private val syncMutex = Mutex()
    private val _syncStatus = MutableStateFlow(CloudSyncStatus.SIGNED_OUT)
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    fun setRevoked() {
        _syncStatus.value = CloudSyncStatus.REVOKED
        _lastSyncError.value = "This device or account was revoked by the business owner."
    }

    fun setSignedOut() {
        _syncStatus.value = CloudSyncStatus.SIGNED_OUT
        _lastSyncError.value = null
    }

    private fun extractRemoteId(payloadSummary: String): String? {
        val marker = " | REMOTE:"
        val idx = payloadSummary.indexOf(marker)
        if (idx < 0) return null
        return payloadSummary.substring(idx + marker.length).trim().takeIf { it.isNotBlank() }
    }

    private fun isBranchAllowed(activeBranchId: String, allowedBranches: List<String>?): Boolean {
        return allowedBranches == null || activeBranchId in allowedBranches
    }

    suspend fun syncPendingOutbox(
        forceRetryAll: Boolean = false,
        allowedBranches: List<String>? = null
    ): Result<Int> = syncMutex.withLock {
        val user = AuthHelper.currentUser()
        if (user == null) {
            _syncStatus.value = CloudSyncStatus.SIGNED_OUT
            return@withLock Result.success(0)
        }
        val settings = settingsRepo.settings.first()
        val businessId = settings.activeCloudBusinessId
        if (businessId.isBlank()) {
            _syncStatus.value = CloudSyncStatus.SYNCED
            return@withLock Result.success(0)
        }
        if (!networkMonitor.isOnline.first()) {
            _syncStatus.value = CloudSyncStatus.OFFLINE
            return@withLock Result.success(0)
        }

        val deviceId = settingsRepo.getOrCreateDeviceId()
        val role = UserRole.fromCode(settings.activeCloudRole)
        val activeBranchId = settings.activeCloudBranchId.ifBlank { "hq" }

        _syncStatus.value = CloudSyncStatus.SYNCING
        _lastSyncError.value = null

        val deviceStatus = cloudRepo.registerOrHeartbeatDevice(businessId, deviceId, role).getOrElse {
            _syncStatus.value = CloudSyncStatus.ERROR
            _lastSyncError.value = it.message
            return@withLock Result.failure(it)
        }
        if (deviceStatus == "REVOKED") {
            setRevoked()
            return@withLock Result.failure(IllegalStateException("Device revoked by owner."))
        }

        if (forceRetryAll) {
            database.syncOutboxDao().resetExhaustedAttempts()
        }

        val pending = database.syncOutboxDao().getPendingOutbox()
        val branchPermitted = isBranchAllowed(activeBranchId, allowedBranches)
        var syncedCount = 0
        var lastErr: Exception? = null
        val taxMap = database.taxDao().getAllCategoriesOnce().associateBy { it.id }

        if (pending.isNotEmpty() && !branchPermitted) {
            lastErr = IllegalStateException("Branch '$activeBranchId' is not assigned to your account.")
        } else {
            for (item in pending) {
                try {
                    when (item.entityType) {
                        "PRODUCT" -> {
                            if (!role.canManageStock && !role.canSell) {
                                database.syncOutboxDao().markFailed(item.id, "Role ${role.label} cannot sync product edits")
                                continue
                            }
                            if (item.action == "DELETE") {
                                if (!role.canManageStock) {
                                    database.syncOutboxDao().markFailed(item.id, "Role ${role.label} cannot delete products")
                                    continue
                                }
                                val remoteId = extractRemoteId(item.payloadSummary)
                                if (remoteId != null) {
                                    cloudRepo.deleteRemoteProduct(businessId, remoteId)
                                }
                                database.syncOutboxDao().markSynced(item.id)
                                syncedCount++
                            } else {
                                val prod = database.productDao().getProductById(item.entityId)
                                if (prod != null) {
                                    val rate = prod.taxCategoryId?.let { taxMap[it]?.ratePercent } ?: 0.0
                                    val remoteId = cloudRepo.pushProduct(
                                        businessId = businessId,
                                        branchId = activeBranchId,
                                        deviceId = deviceId,
                                        product = prod,
                                        taxRatePercent = rate
                                    )
                                    database.productDao().updateRemoteId(prod.id, remoteId)
                                }
                                database.syncOutboxDao().markSynced(item.id)
                                syncedCount++
                            }
                        }

                        "SALE" -> {
                            if (!role.canSell) {
                                database.syncOutboxDao().markFailed(item.id, "Role ${role.label} cannot upload sales")
                                continue
                            }
                            val swi = database.saleDao().getSaleWithItemsById(item.entityId)
                            if (swi != null) {
                                val remoteId = cloudRepo.pushSale(
                                    businessId = businessId,
                                    branchId = activeBranchId,
                                    deviceId = deviceId,
                                    currencyCode = settings.currencyCode,
                                    saleWithItems = swi
                                )
                                database.saleDao().updateRemoteId(swi.sale.id, remoteId)
                            }
                            database.syncOutboxDao().markSynced(item.id)
                            syncedCount++
                        }

                        "CUSTOMER" -> {
                            if (!role.canManageCustomers) {
                                database.syncOutboxDao().markFailed(item.id, "Role ${role.label} cannot sync customers")
                                continue
                            }
                            if (item.action == "DELETE") {
                                val remoteId = extractRemoteId(item.payloadSummary)
                                if (remoteId != null) {
                                    cloudRepo.deleteRemoteCustomer(businessId, remoteId)
                                }
                                database.syncOutboxDao().markSynced(item.id)
                                syncedCount++
                            } else {
                                val cust = database.customerDao().getCustomerById(item.entityId)
                                if (cust != null) {
                                    val remoteId = cloudRepo.pushCustomer(
                                        businessId = businessId,
                                        branchId = activeBranchId,
                                        deviceId = deviceId,
                                        customer = cust
                                    )
                                    database.customerDao().updateRemoteId(cust.id, remoteId)
                                }
                                database.syncOutboxDao().markSynced(item.id)
                                syncedCount++
                            }
                        }

                        "EXPENSE" -> {
                            if (!role.canManageExpenses) {
                                database.syncOutboxDao().markFailed(item.id, "Role ${role.label} cannot sync expenses")
                                continue
                            }
                            if (item.action == "DELETE") {
                                val remoteId = extractRemoteId(item.payloadSummary)
                                if (remoteId != null) {
                                    cloudRepo.deleteRemoteExpense(businessId, remoteId)
                                }
                                database.syncOutboxDao().markSynced(item.id)
                                syncedCount++
                            } else {
                                val exp = database.expenseDao().getExpenseById(item.entityId)
                                if (exp != null) {
                                    val remoteId = cloudRepo.pushExpense(
                                        businessId = businessId,
                                        branchId = activeBranchId,
                                        deviceId = deviceId,
                                        currencyCode = settings.currencyCode,
                                        expense = exp
                                    )
                                    database.expenseDao().updateRemoteId(exp.id, remoteId)
                                }
                                database.syncOutboxDao().markSynced(item.id)
                                syncedCount++
                            }
                        }

                        else -> {
                            database.syncOutboxDao().markSynced(item.id)
                            syncedCount++
                        }
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w("CloudSyncManager", "Sync failed for outbox ${item.id}: ${e.message}")
                    database.syncOutboxDao().markFailed(item.id, e.message ?: "Sync failed")
                    lastErr = e
                }
            }
        }

        if (lastErr == null) {
            val pulledCount = runCatching {
                pullRemoteChangesIntoLocal(
                    businessId = businessId,
                    deviceId = deviceId,
                    role = role,
                    allowedBranches = allowedBranches
                )
            }.getOrElse { err ->
                if (err is CancellationException) throw err
                Log.w("CloudSyncManager", "Pull merge warning: ${err.message}")
                0
            }
            _syncStatus.value = CloudSyncStatus.SYNCED
            settingsRepo.markCloudSyncCompleted()
            Result.success(syncedCount + pulledCount)
        } else {
            _syncStatus.value = CloudSyncStatus.ERROR
            _lastSyncError.value = lastErr.message
            Result.failure(lastErr)
        }
    }

    /**
     * Pulls newer remote records (products, customers, expenses) into local Room storage
     * without overwriting any entity that still has unsynced local changes in the outbox.
     */
    private suspend fun pullRemoteChangesIntoLocal(
        businessId: String,
        deviceId: String,
        role: UserRole,
        allowedBranches: List<String>?
    ): Int {
        var merged = 0

        if (role.canManageStock || role.canSell) {
            val pendingProductIds = database.syncOutboxDao().getPendingEntityIdsForType("PRODUCT").toSet()
            val remoteProducts = cloudRepo.fetchRemoteProducts(businessId, allowedBranches)
            for (remote in remoteProducts) {
                if (remote.id.isBlank()) continue
                val remoteUpdated = remote.updatedAt?.time ?: 0L
                val existing = database.productDao().getProductByRemoteId(remote.id)
                if (existing == null) {
                    database.productDao().insertProduct(
                        ProductEntity(
                            remoteId = remote.id,
                            name = remote.name,
                            sku = remote.sku,
                            category = remote.category,
                            buyingPrice = remote.buyingPrice,
                            sellingPrice = remote.sellingPrice,
                            quantity = remote.quantity,
                            lowStockThreshold = remote.lowStockThreshold,
                            unit = remote.unit,
                            notes = remote.notes,
                            updatedAt = if (remoteUpdated > 0L) remoteUpdated else System.currentTimeMillis(),
                            createdAt = remote.createdAt?.time ?: System.currentTimeMillis()
                        )
                    )
                    merged++
                } else if (
                    existing.id !in pendingProductIds &&
                    remote.deviceId != deviceId &&
                    remoteUpdated > existing.updatedAt
                ) {
                    database.productDao().updateProduct(
                        existing.copy(
                            name = remote.name,
                            sku = remote.sku,
                            category = remote.category,
                            buyingPrice = remote.buyingPrice,
                            sellingPrice = remote.sellingPrice,
                            quantity = remote.quantity,
                            lowStockThreshold = remote.lowStockThreshold,
                            unit = remote.unit,
                            notes = remote.notes,
                            updatedAt = remoteUpdated
                        )
                    )
                    merged++
                }
            }
        }

        if (role.canManageCustomers || role == UserRole.VIEWER) {
            val pendingCustomerIds = database.syncOutboxDao().getPendingEntityIdsForType("CUSTOMER").toSet()
            val remoteCustomers = cloudRepo.fetchRemoteCustomers(businessId, allowedBranches)
            for (remote in remoteCustomers) {
                if (remote.id.isBlank()) continue
                val remoteUpdated = remote.updatedAt?.time ?: 0L
                val existing = database.customerDao().getCustomerByRemoteId(remote.id)
                if (existing == null) {
                    database.customerDao().insertCustomer(
                        CustomerEntity(
                            remoteId = remote.id,
                            name = remote.name,
                            phone = remote.phone,
                            address = remote.address,
                            creditLimit = remote.creditLimit,
                            balance = remote.balance,
                            notes = remote.notes,
                            createdAt = remote.createdAt?.time ?: System.currentTimeMillis(),
                            updatedAt = if (remoteUpdated > 0L) remoteUpdated else System.currentTimeMillis()
                        )
                    )
                    merged++
                } else if (
                    existing.id !in pendingCustomerIds &&
                    remote.deviceId != deviceId &&
                    remoteUpdated > existing.updatedAt
                ) {
                    database.customerDao().updateCustomer(
                        existing.copy(
                            name = remote.name,
                            phone = remote.phone,
                            address = remote.address,
                            creditLimit = remote.creditLimit,
                            balance = remote.balance,
                            notes = remote.notes,
                            updatedAt = remoteUpdated
                        )
                    )
                    merged++
                }
            }
        }

        if (role.canViewExpenses) {
            val pendingExpenseIds = database.syncOutboxDao().getPendingEntityIdsForType("EXPENSE").toSet()
            val remoteExpenses = cloudRepo.fetchRemoteExpenses(businessId, allowedBranches)
            for (remote in remoteExpenses) {
                if (remote.id.isBlank()) continue
                val existing = database.expenseDao().getExpenseByRemoteId(remote.id)
                if (existing == null) {
                    database.expenseDao().insertExpense(
                        ExpenseEntity(
                            remoteId = remote.id,
                            category = remote.category,
                            description = remote.description,
                            amount = remote.amount,
                            paymentMethod = remote.paymentMethod,
                            note = remote.note,
                            timestamp = if (remote.expenseTimestampMs > 0L) remote.expenseTimestampMs else (remote.createdAt?.time ?: System.currentTimeMillis())
                        )
                    )
                    merged++
                } else if (
                    existing.id !in pendingExpenseIds &&
                    remote.deviceId != deviceId &&
                    (remote.updatedAt?.time ?: 0L) > existing.timestamp
                ) {
                    database.expenseDao().updateExpense(
                        existing.copy(
                            category = remote.category,
                            description = remote.description,
                            amount = remote.amount,
                            paymentMethod = remote.paymentMethod,
                            note = remote.note
                        )
                    )
                    merged++
                }
            }
        }

        return merged
    }

    suspend fun uploadFullSnapshot(allowedBranches: List<String>? = null): Result<Int> = syncMutex.withLock {
        if (AuthHelper.currentUser() == null) {
            return@withLock Result.failure(IllegalStateException("Not signed in."))
        }
        val settings = settingsRepo.settings.first()
        val businessId = settings.activeCloudBusinessId
        if (businessId.isBlank()) {
            return@withLock Result.failure(IllegalStateException("Select or create a cloud business first."))
        }
        if (!networkMonitor.isOnline.first()) {
            _syncStatus.value = CloudSyncStatus.OFFLINE
            return@withLock Result.failure(IllegalStateException("No internet connection."))
        }

        val activeBranchId = settings.activeCloudBranchId.ifBlank { "hq" }
        if (!isBranchAllowed(activeBranchId, allowedBranches)) {
            return@withLock Result.failure(IllegalStateException("Branch '$activeBranchId' is not assigned to your account."))
        }

        val deviceId = settingsRepo.getOrCreateDeviceId()
        val role = UserRole.fromCode(settings.activeCloudRole)
        _syncStatus.value = CloudSyncStatus.SYNCING
        _lastSyncError.value = null

        val deviceStatus = cloudRepo.registerOrHeartbeatDevice(businessId, deviceId, role).getOrElse {
            _syncStatus.value = CloudSyncStatus.ERROR
            _lastSyncError.value = it.message
            return@withLock Result.failure(it)
        }
        if (deviceStatus == "REVOKED") {
            setRevoked()
            return@withLock Result.failure(IllegalStateException("Device revoked by owner."))
        }

        var total = 0
        runCatching {
            val taxMap = database.taxDao().getAllCategoriesOnce().associateBy { it.id }
            if (role.canManageStock) {
                for (prod in database.productDao().getAllProductsOnce()) {
                    val rate = prod.taxCategoryId?.let { taxMap[it]?.ratePercent } ?: 0.0
                    val remoteId = cloudRepo.pushProduct(businessId, activeBranchId, deviceId, prod, rate)
                    database.productDao().updateRemoteId(prod.id, remoteId)
                    total++
                }
            }
            if (role.canManageCustomers) {
                for (cust in database.customerDao().getAllCustomersOnce()) {
                    val remoteId = cloudRepo.pushCustomer(businessId, activeBranchId, deviceId, cust)
                    database.customerDao().updateRemoteId(cust.id, remoteId)
                    total++
                }
            }
            if (role.canSell) {
                for (swi in database.saleDao().getAllSalesWithItemsOnce()) {
                    val remoteId = cloudRepo.pushSale(businessId, activeBranchId, deviceId, settings.currencyCode, swi)
                    database.saleDao().updateRemoteId(swi.sale.id, remoteId)
                    total++
                }
            }
            if (role.canManageExpenses) {
                for (exp in database.expenseDao().getAllExpensesOnce()) {
                    val remoteId = cloudRepo.pushExpense(businessId, activeBranchId, deviceId, settings.currencyCode, exp)
                    database.expenseDao().updateRemoteId(exp.id, remoteId)
                    total++
                }
            }
            settingsRepo.markCloudSyncCompleted()
            _syncStatus.value = CloudSyncStatus.SYNCED
            total
        }.onFailure {
            _syncStatus.value = CloudSyncStatus.ERROR
            _lastSyncError.value = it.message
        }
    }
}
