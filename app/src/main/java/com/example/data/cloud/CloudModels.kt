package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Date

@Keep
@IgnoreExtraProperties
data class CloudBusinessMembership(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val businessName: String = "",
    val role: String = UserRole.VIEWER.name,
    val status: String = "ACTIVE",
    val branchIds: List<String> = emptyList(),
    val inviteCode: String = "",
    @ServerTimestamp val joinedAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBusiness(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val name: String = "",
    val currencyCode: String = "MWK",
    val defaultCountryCode: String = "MW",
    val taxSystem: String = "VAT",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.VIEWER.name,
    val branchIds: List<String> = emptyList(),
    val status: String = "ACTIVE",
    val invitedBy: String = "",
    val inviteCode: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudInvite(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val businessName: String = "",
    val email: String = "",
    val role: String = UserRole.CASHIER.name,
    val branchIds: List<String> = emptyList(),
    val status: String = "PENDING",
    val createdBy: String = "",
    val acceptedByUid: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudBranch(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val name: String = "",
    val countryCode: String = "MW",
    val countryName: String = "Malawi",
    val currencyCode: String = "MWK",
    val taxSystem: String = "VAT",
    val taxId: String = "",
    val taxIdLabel: String = "TPIN",
    val invoiceTitle: String = "TAX INVOICE",
    val defaultTaxRatePercent: Double = 0.0,
    val taxEnabled: Boolean = false,
    val taxInclusive: Boolean = true,
    val address: String = "",
    val phone: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDevice(
    @DocumentId val id: String = "",
    val deviceId: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val deviceName: String = "",
    val platform: String = "Android",
    val appVersion: String = "1.0",
    val role: String = UserRole.VIEWER.name,
    val status: String = "ACTIVE",
    @ServerTimestamp val lastSeenAt: Date? = null,
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudProduct(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "hq",
    val name: String = "",
    val sku: String = "",
    val category: String = "Groceries",
    val buyingPrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val quantity: Int = 0,
    val lowStockThreshold: Int = 5,
    val unit: String = "pcs",
    val notes: String = "",
    val taxRatePercent: Double = 0.0,
    val localId: Long = 0L,
    val deviceId: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSale(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "hq",
    val receiptNumber: String = "",
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val totalCost: Double = 0.0,
    val amountPaid: Double = 0.0,
    val changeGiven: Double = 0.0,
    val balanceDue: Double = 0.0,
    val paymentMethod: String = "CASH",
    val paymentReference: String = "",
    val customerName: String = "",
    val cashierName: String = "",
    val cashierUid: String = "",
    val countryCode: String = "MW",
    val currencyCode: String = "MWK",
    val taxType: String = "VAT",
    val taxInclusive: Boolean = true,
    val taxableAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val taxBreakdownJson: String = "[]",
    val itemCount: Int = 0,
    val idempotencyKey: String = "",
    val saleTimestampMs: Long = 0L,
    val deviceId: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCustomer(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "hq",
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val creditLimit: Double = 0.0,
    val balance: Double = 0.0,
    val notes: String = "",
    val localId: Long = 0L,
    val deviceId: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudExpense(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val branchId: String = "hq",
    val category: String = "",
    val description: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = "CASH",
    val currencyCode: String = "MWK",
    val note: String = "",
    val expenseTimestampMs: Long = 0L,
    val localId: Long = 0L,
    val deviceId: String = "",
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Date? = null,
    @ServerTimestamp val updatedAt: Date? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAuditLog(
    @DocumentId val id: String = "",
    val businessId: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val action: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Date? = null
)

enum class CloudSyncStatus {
    SIGNED_OUT,
    OFFLINE,
    SYNCING,
    SYNCED,
    ERROR,
    REVOKED
}

data class CloudAuthUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean
)

data class RemoteMonitorSnapshot(
    val sales: List<CloudSale> = emptyList(),
    val expenses: List<CloudExpense> = emptyList(),
    val products: List<CloudProduct> = emptyList(),
    val customers: List<CloudCustomer> = emptyList(),
    val branches: List<CloudBranch> = emptyList(),
    val auditLogs: List<CloudAuditLog> = emptyList(),
    val lastUpdatedMs: Long = 0L
)
