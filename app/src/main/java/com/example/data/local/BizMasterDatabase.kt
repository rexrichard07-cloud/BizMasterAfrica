package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ProductEntity::class,
        StockMovementEntity::class,
        CustomerEntity::class,
        DebtTransactionEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        ExpenseEntity::class,
        EmployeeEntity::class,
        SyncOutboxEntity::class,
        TaxCategoryEntity::class,
        TaxAuditLogEntity::class,
        SavedPrinterEntity::class,
        PrintJobEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class BizMasterDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun customerDao(): CustomerDao
    abstract fun debtTransactionDao(): DebtTransactionDao
    abstract fun saleDao(): SaleDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun employeeDao(): EmployeeDao
    abstract fun syncOutboxDao(): SyncOutboxDao
    abstract fun taxDao(): TaxDao
    abstract fun printerDao(): PrinterDao

    companion object {
        @Volatile
        private var INSTANCE: BizMasterDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Products: optional product-specific tax category
                db.execSQL("ALTER TABLE products ADD COLUMN taxCategoryId INTEGER")

                // Sales: country, tax breakdown, fiscalisation metadata, reprint count, and idempotency key
                db.execSQL("ALTER TABLE sales ADD COLUMN countryCode TEXT NOT NULL DEFAULT 'MW'")
                db.execSQL("ALTER TABLE sales ADD COLUMN taxType TEXT NOT NULL DEFAULT 'VAT'")
                db.execSQL("ALTER TABLE sales ADD COLUMN taxInclusive INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE sales ADD COLUMN taxableAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE sales ADD COLUMN taxAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE sales ADD COLUMN taxBreakdownJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE sales ADD COLUMN fiscalStatus TEXT NOT NULL DEFAULT 'NOT_CONFIGURED'")
                db.execSQL("ALTER TABLE sales ADD COLUMN fiscalReference TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sales ADD COLUMN idempotencyKey TEXT")
                db.execSQL("ALTER TABLE sales ADD COLUMN reprintCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sales_idempotencyKey ON sales(idempotencyKey)")

                // Sale items: tax snapshot at time of sale
                db.execSQL("ALTER TABLE sale_items ADD COLUMN taxCategoryName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN taxRatePercent REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN taxAmount REAL NOT NULL DEFAULT 0.0")

                // Sync outbox: duplicate-prevention idempotency key & retry metadata
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN idempotencyKey TEXT")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN attempts INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sync_outbox ADD COLUMN lastError TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_sync_outbox_idempotencyKey ON sync_outbox(idempotencyKey)")

                // New tables
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tax_categories (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        countryCode TEXT NOT NULL,
                        name TEXT NOT NULL,
                        taxType TEXT NOT NULL,
                        ratePercent REAL NOT NULL,
                        isDefault INTEGER NOT NULL,
                        isActive INTEGER NOT NULL,
                        effectiveFrom INTEGER NOT NULL,
                        updatedBy TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS tax_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        countryCode TEXT NOT NULL,
                        taxCategoryName TEXT NOT NULL,
                        previousRate REAL NOT NULL,
                        newRate REAL NOT NULL,
                        effectiveDate INTEGER NOT NULL,
                        changedBy TEXT NOT NULL,
                        reason TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_printers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        connectionType TEXT NOT NULL,
                        address TEXT NOT NULL,
                        paperWidthMm INTEGER NOT NULL,
                        isDefault INTEGER NOT NULL,
                        lastConnectedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS print_jobs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        saleId INTEGER,
                        receiptNumber TEXT NOT NULL,
                        printerName TEXT NOT NULL,
                        paperWidthMm INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        errorMessage TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): BizMasterDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BizMasterDatabase::class.java,
                    "bizmaster_africa.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
