package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remoteId: String? = null,
    val name: String,
    val sku: String = "",
    val category: String = "Groceries",
    val buyingPrice: Double,
    val sellingPrice: Double,
    val quantity: Int,
    val lowStockThreshold: Int = 5,
    val unit: String = "pcs",
    val imagePath: String? = null,
    val notes: String = "",
    val taxCategoryId: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stock_movements",
    indices = [Index("productId")],
    foreignKeys = [
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productName: String,
    val type: String, // INITIAL, RESTOCK, SALE, ADJUSTMENT, RETURN
    val quantityChange: Int, // positive or negative
    val quantityAfter: Int,
    val unitCost: Double = 0.0,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remoteId: String? = null,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val creditLimit: Double = 0.0,
    val balance: Double = 0.0, // Positive means customer owes money
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sales",
    indices = [Index("customerId"), Index("timestamp"), Index(value = ["idempotencyKey"], unique = true)]
)
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remoteId: String? = null,
    val receiptNumber: String,
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val totalAmount: Double,
    val totalCost: Double,
    val amountPaid: Double,
    val changeGiven: Double = 0.0,
    val balanceDue: Double = 0.0,
    val paymentMethod: String, // CASH, MOBILE_MONEY, CREDIT
    val paymentReference: String = "",
    val customerId: Long? = null,
    val customerName: String? = null,
    val cashierName: String = "Owner",
    val note: String = "",
    val countryCode: String = "MW",
    val taxType: String = "VAT",
    val taxInclusive: Boolean = true,
    val taxableAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val taxBreakdownJson: String = "[]",
    val fiscalStatus: String = "NOT_CONFIGURED", // NOT_CONFIGURED, PENDING, SUBMITTED, FAILED
    val fiscalReference: String = "",
    val idempotencyKey: String? = null,
    val reprintCount: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sale_items",
    indices = [Index("saleId"), Index("productId")],
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productName: String,
    val unit: String = "pcs",
    val quantity: Int,
    val buyingPrice: Double,
    val sellingPrice: Double,
    val lineTotal: Double,
    val taxCategoryName: String = "",
    val taxRatePercent: Double = 0.0,
    val taxAmount: Double = 0.0
)

data class SaleWithItems(
    @Embedded val sale: SaleEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "saleId"
    )
    val items: List<SaleItemEntity>
)

@Entity(
    tableName = "debt_transactions",
    indices = [Index("customerId"), Index("timestamp")],
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class DebtTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val type: String, // DEBT, PAYMENT
    val amount: Double, // Always positive; DEBT increases balance, PAYMENT reduces
    val balanceAfter: Double,
    val paymentMethod: String = "CASH", // CASH, MOBILE_MONEY, CREDIT_SALE
    val referenceSaleId: Long? = null,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "expenses",
    indices = [Index("timestamp")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val remoteId: String? = null,
    val category: String, // Transport, Rent, Salaries, Electricity, Water, Purchases, Other
    val description: String,
    val amount: Double,
    val paymentMethod: String = "CASH",
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "employees")
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val role: String, // Manager, Cashier, Stock Clerk
    val phone: String = "",
    val pinHash: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sync_outbox",
    indices = [Index(value = ["idempotencyKey"], unique = true)]
)
data class SyncOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String, // PRODUCT, SALE, CUSTOMER, DEBT, EXPENSE, EMPLOYEE, TAX_CATEGORY
    val entityId: Long,
    val action: String, // CREATE, UPDATE, DELETE
    val payloadSummary: String,
    val idempotencyKey: String? = null,
    val attempts: Int = 0,
    val lastError: String = "",
    val synced: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tax_categories")
data class TaxCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countryCode: String,
    val name: String,
    val taxType: String = "VAT", // VAT, GST, SALES_TAX, EXEMPT, ZERO_RATED, CUSTOM
    val ratePercent: Double = 0.0, // Always starts 0.0 until verified by administrator
    val isDefault: Boolean = false,
    val isActive: Boolean = true,
    val effectiveFrom: Long = System.currentTimeMillis(),
    val updatedBy: String = "Admin",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tax_audit_logs")
data class TaxAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val countryCode: String,
    val taxCategoryName: String,
    val previousRate: Double,
    val newRate: Double,
    val effectiveDate: Long,
    val changedBy: String,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_printers")
data class SavedPrinterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val connectionType: String, // BLUETOOTH, USB, WIFI, ANDROID_PRINT
    val address: String, // MAC address, IP:port, USB device name, or "system"
    val paperWidthMm: Int = 58, // 58 or 80
    val isDefault: Boolean = false,
    val lastConnectedAt: Long = 0L
)

@Entity(tableName = "print_jobs")
data class PrintJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long?,
    val receiptNumber: String,
    val printerName: String,
    val paperWidthMm: Int,
    val status: String, // PRINTED, FAILED, QUEUED
    val errorMessage: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
