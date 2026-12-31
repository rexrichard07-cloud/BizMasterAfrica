package com.example.data.cloud

import android.content.Context
import android.os.Build
import com.example.R
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleWithItems
import com.example.data.tax.CountryProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class CloudBusinessRepository(private val context: Context) {

    private val db: FirebaseFirestore by lazy {
        val dbId = context.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(dbId)
    }

    private val auth get() = Firebase.auth

    private fun requireUid(): String = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("Please sign in with Google first.")

    private fun currentEmailLower(): String = auth.currentUser?.email?.trim()?.lowercase(Locale.ROOT) ?: ""

    private fun currentDisplayName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: currentEmailLower().substringBefore("@").ifBlank { "Business User" }

    private fun deviceDisplayName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        return "$manufacturer $model".trim().ifBlank { "Android Device" }.take(100)
    }

    private val estimateBehavior = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    // region Memberships & Business Lifecycle
    fun observeMyBusinesses(uid: String?): Flow<List<CloudBusinessMembership>> {
        if (uid.isNullOrBlank()) return flowOf(emptyList())
        val path = "user_memberships/$uid/businesses"
        return db.collection(path)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(CloudBusinessMembership::class.java, estimateBehavior)
                    }.getOrNull()
                }.sortedByDescending { it.updatedAt?.time ?: 0L }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun createBusiness(
        name: String,
        country: CountryProfile,
        taxId: String,
        taxEnabled: Boolean,
        taxInclusive: Boolean,
        deviceId: String
    ): Result<CloudBusinessMembership> = runCatching {
        val uid = requireUid()
        val bizId = "biz-${UUID.randomUUID().toString().take(12)}"
        val email = currentEmailLower().ifBlank { "$uid@local.invalid" }
        val displayName = currentDisplayName()
        val safeName = name.trim().ifBlank { "My Business" }.take(120)

        val batch = db.batch()
        val bizRef = db.collection("businesses").document(bizId)
        val memberRef = bizRef.collection("members").document(uid)
        val indexRef = db.collection("user_memberships").document(uid)
            .collection("businesses").document(bizId)
        val hqRef = bizRef.collection("branches").document("hq")
        val devRef = bizRef.collection("devices").document(deviceId)
        val logRef = bizRef.collection("audit_logs").document()

        batch.set(
            bizRef,
            mapOf(
                "ownerUid" to uid,
                "name" to safeName,
                "currencyCode" to country.currencyCode,
                "defaultCountryCode" to country.code,
                "taxSystem" to country.taxSystem,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            memberRef,
            mapOf(
                "userId" to uid,
                "email" to email,
                "displayName" to displayName,
                "role" to UserRole.OWNER.name,
                "branchIds" to listOf("hq"),
                "status" to "ACTIVE",
                "invitedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            indexRef,
            mapOf(
                "businessId" to bizId,
                "businessName" to safeName,
                "role" to UserRole.OWNER.name,
                "status" to "ACTIVE",
                "branchIds" to listOf("hq"),
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            hqRef,
            mapOf(
                "businessId" to bizId,
                "name" to "Head Office (${country.name})",
                "countryCode" to country.code,
                "countryName" to country.name,
                "currencyCode" to country.currencyCode,
                "taxSystem" to country.taxSystem,
                "taxId" to taxId.trim(),
                "taxIdLabel" to country.taxIdLabel,
                "invoiceTitle" to country.invoiceTitle,
                "defaultTaxRatePercent" to 0.0,
                "taxEnabled" to taxEnabled,
                "taxInclusive" to taxInclusive,
                "address" to "",
                "phone" to "",
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            devRef,
            mapOf(
                "deviceId" to deviceId,
                "userId" to uid,
                "userEmail" to email,
                "deviceName" to deviceDisplayName(),
                "platform" to "Android ${Build.VERSION.RELEASE}",
                "appVersion" to "1.0",
                "role" to UserRole.OWNER.name,
                "status" to "ACTIVE",
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            logRef,
            mapOf(
                "businessId" to bizId,
                "actorUid" to uid,
                "actorName" to displayName,
                "action" to "BUSINESS_CREATED",
                "summary" to "Created cloud business '$safeName' in ${country.name}".take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "businesses/$bizId")
            throw e
        }

        CloudBusinessMembership(
            id = bizId,
            businessId = bizId,
            businessName = safeName,
            role = UserRole.OWNER.name,
            status = "ACTIVE",
            branchIds = listOf("hq")
        )
    }

    suspend fun registerOrHeartbeatDevice(
        businessId: String,
        deviceId: String,
        role: UserRole
    ): Result<String> = runCatching {
        val uid = requireUid()
        val devPath = "businesses/$businessId/devices/$deviceId"
        val devRef = db.document(devPath)
        val existing = try {
            devRef.get().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, devPath)
            throw e
        }

        if (existing.exists()) {
            val status = existing.getString("status") ?: "ACTIVE"
            if (status == "REVOKED") return@runCatching "REVOKED"
            try {
                devRef.update(
                    mapOf(
                        "deviceName" to deviceDisplayName(),
                        "appVersion" to "1.0",
                        "role" to role.name,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, devPath)
                throw e
            }
            "ACTIVE"
        } else {
            val email = currentEmailLower().ifBlank { "$uid@local.invalid" }
            try {
                devRef.set(
                    mapOf(
                        "deviceId" to deviceId,
                        "userId" to uid,
                        "userEmail" to email,
                        "deviceName" to deviceDisplayName(),
                        "platform" to "Android ${Build.VERSION.RELEASE}",
                        "appVersion" to "1.0",
                        "role" to role.name,
                        "status" to "ACTIVE",
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, devPath)
                throw e
            }
            "ACTIVE"
        }
    }

    fun observeOwnDeviceStatus(businessId: String, deviceId: String): Flow<String> {
        if (businessId.isBlank() || deviceId.isBlank()) return flowOf("ACTIVE")
        val path = "businesses/$businessId/devices/$deviceId"
        return db.document(path).snapshots()
            .map { snap -> snap.getString("status") ?: "ACTIVE" }
            .catch { err ->
                handleFirestoreError(err, OperationType.GET, path)
                emit("ACTIVE")
            }
    }

    fun observeOwnMembership(businessId: String, uid: String?): Flow<CloudMember?> {
        if (businessId.isBlank() || uid.isNullOrBlank()) return flowOf(null)
        val path = "businesses/$businessId/members/$uid"
        return db.document(path).snapshots()
            .map { snap ->
                runCatching { snap.toObject(CloudMember::class.java, estimateBehavior) }.getOrNull()
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.GET, path)
                emit(null)
            }
    }
    // endregion

    // region Team, Invites & Roles
    fun observeMembers(businessId: String): Flow<List<CloudMember>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/members"
        return db.collection(path).snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudMember::class.java, estimateBehavior) }.getOrNull()
                }.sortedBy { it.role != UserRole.OWNER.name }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeInvites(businessId: String): Flow<List<CloudInvite>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/invites"
        return db.collection(path).snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudInvite::class.java, estimateBehavior) }.getOrNull()
                }.sortedByDescending { it.createdAt?.time ?: 0L }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun createInvite(
        businessId: String,
        businessName: String,
        employeeEmail: String,
        role: UserRole,
        branchIds: List<String>
    ): Result<String> = runCatching {
        val uid = requireUid()
        if (role == UserRole.OWNER) {
            throw IllegalArgumentException("Cannot invite a second OWNER directly. Pick an employee role.")
        }
        val cleanEmail = employeeEmail.trim().lowercase(Locale.ROOT)
        if (!cleanEmail.contains("@") || cleanEmail.length < 5) {
            throw IllegalArgumentException("Enter a valid Google account email address.")
        }
        val code = "BM-" + UUID.randomUUID().toString().replace("-", "").take(8).uppercase(Locale.ROOT)
        val safeBranches = branchIds.ifEmpty { listOf("hq") }.take(20)
        val data = mapOf(
            "businessId" to businessId,
            "businessName" to businessName.trim().ifBlank { "BizMaster Business" }.take(120),
            "email" to cleanEmail,
            "role" to role.name,
            "branchIds" to safeBranches,
            "status" to "PENDING",
            "createdBy" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val batch = db.batch()
        batch.set(db.collection("pending_invites").document(code), data)
        batch.set(db.collection("businesses/$businessId/invites").document(code), data)
        batch.set(
            db.collection("businesses/$businessId/audit_logs").document(),
            mapOf(
                "businessId" to businessId,
                "actorUid" to uid,
                "actorName" to currentDisplayName(),
                "action" to "INVITE_CREATED",
                "summary" to "Invited $cleanEmail as ${role.label} ($code)".take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "pending_invites/$code")
            throw e
        }
        code
    }

    suspend fun acceptInvite(inviteCode: String, deviceId: String): Result<CloudBusinessMembership> = runCatching {
        val uid = requireUid()
        val user = auth.currentUser ?: throw IllegalStateException("Not signed in.")
        if (!user.isEmailVerified) {
            throw IllegalStateException("Your Google email must be verified to accept an invite.")
        }
        val code = inviteCode.trim().uppercase(Locale.ROOT)
        if (code.isBlank()) throw IllegalArgumentException("Enter a valid invite code.")

        val lookupPath = "pending_invites/$code"
        val snap = try {
            db.document(lookupPath).get().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, lookupPath)
            throw e
        }
        if (!snap.exists()) throw IllegalStateException("Invite code not found or not assigned to your email.")
        val invite = snap.toObject(CloudInvite::class.java, estimateBehavior)
            ?: throw IllegalStateException("Invalid invite data.")
        if (invite.status != "PENDING") throw IllegalStateException("This invite is already ${invite.status.lowercase()}.")
        if (invite.email.lowercase(Locale.ROOT) != currentEmailLower()) {
            throw IllegalStateException("This invite is for ${invite.email}. Sign in with that Google account.")
        }

        val bizId = invite.businessId
        val role = UserRole.fromCode(invite.role)
        val branchIds = invite.branchIds.ifEmpty { listOf("hq") }.take(20)
        val email = currentEmailLower()
        val displayName = currentDisplayName()

        val batch = db.batch()
        batch.set(
            db.document("businesses/$bizId/members/$uid"),
            mapOf(
                "userId" to uid,
                "email" to email,
                "displayName" to displayName,
                "role" to role.name,
                "branchIds" to branchIds,
                "status" to "ACTIVE",
                "invitedBy" to invite.createdBy,
                "inviteCode" to code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.document("user_memberships/$uid/businesses/$bizId"),
            mapOf(
                "businessId" to bizId,
                "businessName" to invite.businessName,
                "role" to role.name,
                "status" to "ACTIVE",
                "branchIds" to branchIds,
                "inviteCode" to code,
                "joinedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.document("pending_invites/$code"),
            mapOf(
                "status" to "ACCEPTED",
                "acceptedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.document("businesses/$bizId/invites/$code"),
            mapOf(
                "status" to "ACCEPTED",
                "acceptedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "businesses/$bizId/members/$uid")
            throw e
        }

        // Register this device immediately after membership exists
        registerOrHeartbeatDevice(bizId, deviceId, role)

        CloudBusinessMembership(
            id = bizId,
            businessId = bizId,
            businessName = invite.businessName,
            role = role.name,
            status = "ACTIVE",
            branchIds = branchIds,
            inviteCode = code
        )
    }

    suspend fun revokeInvite(businessId: String, inviteCode: String): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        val update = mapOf("status" to "REVOKED", "updatedAt" to FieldValue.serverTimestamp())
        batch.update(db.document("pending_invites/$inviteCode"), update)
        batch.update(db.document("businesses/$businessId/invites/$inviteCode"), update)
        batch.set(
            db.collection("businesses/$businessId/audit_logs").document(),
            mapOf(
                "businessId" to businessId,
                "actorUid" to uid,
                "actorName" to currentDisplayName(),
                "action" to "INVITE_REVOKED",
                "summary" to "Revoked invite $inviteCode",
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "businesses/$businessId/invites/$inviteCode")
            throw e
        }
    }

    suspend fun updateMemberRoleAndStatus(
        businessId: String,
        member: CloudMember,
        newRole: UserRole,
        newStatus: String,
        branchIds: List<String> = member.branchIds
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val batch = db.batch()
        batch.update(
            db.document("businesses/$businessId/members/${member.userId}"),
            mapOf(
                "role" to newRole.name,
                "status" to newStatus,
                "branchIds" to branchIds.take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.document("user_memberships/${member.userId}/businesses/$businessId"),
            mapOf(
                "role" to newRole.name,
                "status" to newStatus,
                "branchIds" to branchIds.take(20),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("businesses/$businessId/audit_logs").document(),
            mapOf(
                "businessId" to businessId,
                "actorUid" to uid,
                "actorName" to currentDisplayName(),
                "action" to "MEMBER_UPDATED",
                "summary" to "Set ${member.email} to ${newRole.label} ($newStatus)".take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "businesses/$businessId/members/${member.userId}")
            throw e
        }
    }
    // endregion

    // region Branches (Multi-Country)
    fun observeBranches(businessId: String): Flow<List<CloudBranch>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/branches"
        return db.collection(path).snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudBranch::class.java, estimateBehavior) }.getOrNull()
                }.sortedBy { it.name }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun saveBranch(
        businessId: String,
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
    ): Result<CloudBranch> = runCatching {
        val uid = requireUid()
        val id = branchId?.takeIf { it.isNotBlank() } ?: "br-${UUID.randomUUID().toString().take(8)}"
        val path = "businesses/$businessId/branches/$id"
        val safeName = name.trim().ifBlank { "${country.name} Branch" }.take(100)
        val safeRate = defaultTaxRatePercent.coerceIn(0.0, 100.0)
        val data = mutableMapOf<String, Any>(
            "businessId" to businessId,
            "name" to safeName,
            "countryCode" to country.code,
            "countryName" to country.name,
            "currencyCode" to country.currencyCode,
            "taxSystem" to country.taxSystem,
            "taxId" to taxId.trim(),
            "taxIdLabel" to country.taxIdLabel,
            "invoiceTitle" to country.invoiceTitle,
            "defaultTaxRatePercent" to safeRate,
            "taxEnabled" to taxEnabled,
            "taxInclusive" to taxInclusive,
            "address" to address.trim(),
            "phone" to phone.trim(),
            "active" to active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (branchId.isNullOrBlank()) {
            data["createdAt"] = FieldValue.serverTimestamp()
        }
        val batch = db.batch()
        batch.set(db.document(path), data, SetOptions.merge())
        batch.set(
            db.collection("businesses/$businessId/audit_logs").document(),
            mapOf(
                "businessId" to businessId,
                "actorUid" to uid,
                "actorName" to currentDisplayName(),
                "action" to if (branchId.isNullOrBlank()) "BRANCH_CREATED" else "BRANCH_UPDATED",
                "summary" to "Branch '$safeName' (${country.name}, ${country.currencyCode})".take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
        CloudBranch(
            id = id,
            businessId = businessId,
            name = safeName,
            countryCode = country.code,
            countryName = country.name,
            currencyCode = country.currencyCode,
            taxSystem = country.taxSystem,
            taxId = taxId.trim(),
            taxIdLabel = country.taxIdLabel,
            invoiceTitle = country.invoiceTitle,
            defaultTaxRatePercent = safeRate,
            taxEnabled = taxEnabled,
            taxInclusive = taxInclusive,
            address = address.trim(),
            phone = phone.trim(),
            active = active
        )
    }
    // endregion

    // region Device Management
    fun observeDevices(businessId: String): Flow<List<CloudDevice>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/devices"
        return db.collection(path).snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudDevice::class.java, estimateBehavior) }.getOrNull()
                }.sortedByDescending { it.lastSeenAt?.time ?: 0L }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    suspend fun setDeviceStatus(
        businessId: String,
        targetDevice: CloudDevice,
        status: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val path = "businesses/$businessId/devices/${targetDevice.deviceId}"
        val batch = db.batch()
        batch.update(
            db.document(path),
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            db.collection("businesses/$businessId/audit_logs").document(),
            mapOf(
                "businessId" to businessId,
                "actorUid" to uid,
                "actorName" to currentDisplayName(),
                "action" to if (status == "REVOKED") "DEVICE_REVOKED" else "DEVICE_RESTORED",
                "summary" to "${if (status == "REVOKED") "Revoked" else "Restored"} device ${targetDevice.deviceName} (${targetDevice.userEmail})".take(300),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        try {
            batch.commit().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            throw e
        }
    }
    // endregion

    // region Sync Push Helpers
    suspend fun pushProduct(
        businessId: String,
        branchId: String,
        deviceId: String,
        product: ProductEntity,
        taxRatePercent: Double
    ): String {
        val uid = requireUid()
        val docId = product.remoteId?.takeIf { it.isNotBlank() } ?: "prod-${product.id}-${UUID.randomUUID().toString().take(6)}"
        val path = "businesses/$businessId/products/$docId"
        val docRef = db.document(path)
        val existsRemotely = if (!product.remoteId.isNullOrBlank()) {
            runCatching { docRef.get().await().exists() }.getOrDefault(false)
        } else {
            false
        }
        val payload = mutableMapOf<String, Any>(
            "businessId" to businessId,
            "branchId" to branchId,
            "name" to product.name.take(140),
            "sku" to product.sku,
            "category" to product.category,
            "buyingPrice" to product.buyingPrice.coerceAtLeast(0.0),
            "sellingPrice" to product.sellingPrice.coerceAtLeast(0.0),
            "quantity" to product.quantity.coerceAtLeast(0),
            "lowStockThreshold" to product.lowStockThreshold.coerceAtLeast(0),
            "unit" to product.unit,
            "notes" to product.notes,
            "taxRatePercent" to taxRatePercent,
            "localId" to product.id,
            "deviceId" to deviceId,
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!existsRemotely) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }
        try {
            if (existsRemotely) {
                docRef.set(payload, SetOptions.merge()).await()
            } else {
                docRef.set(payload).await()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
        return docId
    }

    suspend fun deleteRemoteProduct(businessId: String, remoteId: String) {
        val path = "businesses/$businessId/products/$remoteId"
        try {
            db.document(path).delete().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    suspend fun deleteRemoteCustomer(businessId: String, remoteId: String) {
        val path = "businesses/$businessId/customers/$remoteId"
        try {
            db.document(path).delete().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    suspend fun deleteRemoteExpense(businessId: String, remoteId: String) {
        val path = "businesses/$businessId/expenses/$remoteId"
        try {
            db.document(path).delete().await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            throw e
        }
    }

    suspend fun pushSale(
        businessId: String,
        branchId: String,
        deviceId: String,
        currencyCode: String,
        saleWithItems: SaleWithItems
    ): String {
        val uid = requireUid()
        val s = saleWithItems.sale
        val key = s.idempotencyKey?.takeIf { it.isNotBlank() } ?: "sale-${s.receiptNumber}-${s.id}"
        val path = "businesses/$businessId/sales/$key"
        val docRef = db.document(path)
        val existing = runCatching { docRef.get().await() }.getOrNull()
        if (existing != null && existing.exists()) return key

        val payload = mapOf(
            "businessId" to businessId,
            "branchId" to branchId,
            "receiptNumber" to s.receiptNumber.take(64),
            "subtotal" to s.subtotal.coerceAtLeast(0.0),
            "discountAmount" to s.discountAmount.coerceAtLeast(0.0),
            "totalAmount" to s.totalAmount.coerceAtLeast(0.0),
            "totalCost" to s.totalCost.coerceAtLeast(0.0),
            "amountPaid" to s.amountPaid.coerceAtLeast(0.0),
            "changeGiven" to s.changeGiven.coerceAtLeast(0.0),
            "balanceDue" to s.balanceDue.coerceAtLeast(0.0),
            "paymentMethod" to s.paymentMethod,
            "paymentReference" to s.paymentReference,
            "customerName" to (s.customerName ?: ""),
            "cashierName" to s.cashierName,
            "cashierUid" to uid,
            "countryCode" to s.countryCode,
            "currencyCode" to currencyCode,
            "taxType" to s.taxType,
            "taxInclusive" to s.taxInclusive,
            "taxableAmount" to s.taxableAmount.coerceAtLeast(0.0),
            "taxAmount" to s.taxAmount.coerceAtLeast(0.0),
            "taxBreakdownJson" to s.taxBreakdownJson,
            "itemCount" to saleWithItems.items.sumOf { it.quantity },
            "idempotencyKey" to key,
            "saleTimestampMs" to s.timestamp,
            "deviceId" to deviceId,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            throw e
        }
        return key
    }

    suspend fun pushCustomer(
        businessId: String,
        branchId: String,
        deviceId: String,
        customer: CustomerEntity
    ): String {
        val uid = requireUid()
        val docId = customer.remoteId?.takeIf { it.isNotBlank() } ?: "cust-${customer.id}-${UUID.randomUUID().toString().take(6)}"
        val path = "businesses/$businessId/customers/$docId"
        val docRef = db.document(path)
        val existsRemotely = if (!customer.remoteId.isNullOrBlank()) {
            runCatching { docRef.get().await().exists() }.getOrDefault(false)
        } else {
            false
        }
        val payload = mutableMapOf<String, Any>(
            "businessId" to businessId,
            "branchId" to branchId,
            "name" to customer.name.take(140),
            "phone" to customer.phone,
            "address" to customer.address,
            "creditLimit" to customer.creditLimit.coerceAtLeast(0.0),
            "balance" to customer.balance.coerceAtLeast(0.0),
            "notes" to customer.notes,
            "localId" to customer.id,
            "deviceId" to deviceId,
            "updatedByUid" to uid,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!existsRemotely) {
            payload["createdAt"] = FieldValue.serverTimestamp()
        }
        try {
            if (existsRemotely) {
                docRef.set(payload, SetOptions.merge()).await()
            } else {
                docRef.set(payload).await()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
        return docId
    }

    suspend fun pushExpense(
        businessId: String,
        branchId: String,
        deviceId: String,
        currencyCode: String,
        expense: ExpenseEntity
    ): String {
        val uid = requireUid()
        val docId = expense.remoteId?.takeIf { it.isNotBlank() } ?: "exp-${expense.id}-${UUID.randomUUID().toString().take(6)}"
        val path = "businesses/$businessId/expenses/$docId"
        val docRef = db.document(path)
        val existsRemotely = if (!expense.remoteId.isNullOrBlank()) {
            runCatching { docRef.get().await().exists() }.getOrDefault(false)
        } else {
            false
        }
        val payload = mutableMapOf<String, Any>(
            "businessId" to businessId,
            "branchId" to branchId,
            "category" to expense.category.take(64),
            "description" to expense.description.take(200),
            "amount" to expense.amount.coerceAtLeast(0.0),
            "paymentMethod" to expense.paymentMethod,
            "currencyCode" to currencyCode,
            "note" to expense.note,
            "expenseTimestampMs" to expense.timestamp,
            "localId" to expense.id,
            "deviceId" to deviceId,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!existsRemotely) {
            payload["recordedByUid"] = uid
            payload["createdAt"] = FieldValue.serverTimestamp()
        }
        try {
            if (existsRemotely) {
                docRef.set(payload, SetOptions.merge()).await()
            } else {
                docRef.set(payload).await()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            throw e
        }
        return docId
    }
    // endregion

    // region Pull Fetchers for Bidirectional Offline Sync
    private fun applyBranchFilter(base: Query, branchFilter: List<String>?): Query {
        if (branchFilter == null) return base
        val clean = branchFilter.filter { it.isNotBlank() }.distinct().take(10)
        return if (clean.isEmpty()) base.whereEqualTo("branchId", "__none__")
        else if (clean.size == 1) base.whereEqualTo("branchId", clean.first())
        else base.whereIn("branchId", clean)
    }

    suspend fun fetchRemoteProducts(businessId: String, branchFilter: List<String>?): List<CloudProduct> {
        val path = "businesses/$businessId/products"
        val query = applyBranchFilter(db.collection(path), branchFilter).limit(400)
        return try {
            query.get().await().documents.mapNotNull {
                runCatching { it.toObject(CloudProduct::class.java, estimateBehavior) }.getOrNull()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun fetchRemoteCustomers(businessId: String, branchFilter: List<String>?): List<CloudCustomer> {
        val path = "businesses/$businessId/customers"
        val query = applyBranchFilter(db.collection(path), branchFilter).limit(400)
        return try {
            query.get().await().documents.mapNotNull {
                runCatching { it.toObject(CloudCustomer::class.java, estimateBehavior) }.getOrNull()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }

    suspend fun fetchRemoteExpenses(businessId: String, branchFilter: List<String>?): List<CloudExpense> {
        val path = "businesses/$businessId/expenses"
        val query = applyBranchFilter(db.collection(path), branchFilter).limit(300)
        return try {
            query.get().await().documents.mapNotNull {
                runCatching { it.toObject(CloudExpense::class.java, estimateBehavior) }.getOrNull()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            emptyList()
        }
    }
    // endregion

    // region Real-Time Remote Monitoring Listeners (Branch-Scoped for Employees)
    fun observeRemoteSales(businessId: String, branchFilter: List<String>? = null): Flow<List<CloudSale>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/sales"
        val query = applyBranchFilter(db.collection(path), branchFilter)
            .limit(200)
        return query.snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudSale::class.java, estimateBehavior) }.getOrNull()
                }.sortedByDescending { it.createdAt?.time ?: it.saleTimestampMs }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeRemoteExpenses(businessId: String, branchFilter: List<String>? = null): Flow<List<CloudExpense>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/expenses"
        val query = applyBranchFilter(db.collection(path), branchFilter)
            .limit(200)
        return query.snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudExpense::class.java, estimateBehavior) }.getOrNull()
                }.sortedByDescending { it.createdAt?.time ?: it.expenseTimestampMs }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeRemoteProducts(businessId: String, branchFilter: List<String>? = null): Flow<List<CloudProduct>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/products"
        val query = applyBranchFilter(db.collection(path), branchFilter)
            .limit(300)
        return query.snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudProduct::class.java, estimateBehavior) }.getOrNull()
                }.sortedBy { it.name }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeRemoteCustomers(businessId: String, branchFilter: List<String>? = null): Flow<List<CloudCustomer>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/customers"
        val query = applyBranchFilter(db.collection(path), branchFilter)
            .limit(300)
        return query.snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudCustomer::class.java, estimateBehavior) }.getOrNull()
                }.sortedBy { it.name }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }

    fun observeAuditLogs(businessId: String): Flow<List<CloudAuditLog>> {
        if (businessId.isBlank()) return flowOf(emptyList())
        val path = "businesses/$businessId/audit_logs"
        return db.collection(path)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull {
                    runCatching { it.toObject(CloudAuditLog::class.java, estimateBehavior) }.getOrNull()
                }
            }
            .catch { err ->
                handleFirestoreError(err, OperationType.LIST, path)
                emit(emptyList())
            }
    }
    // endregion
}
