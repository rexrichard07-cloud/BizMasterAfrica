package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY name ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY name ASC")
    suspend fun getAllProductsOnce(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: Long): ProductEntity?

    @Query("SELECT * FROM products WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getProductByRemoteId(remoteId: String): ProductEntity?

    @Query("UPDATE products SET remoteId = :remoteId WHERE id = :id")
    suspend fun updateRemoteId(id: Long, remoteId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Delete
    suspend fun deleteProduct(product: ProductEntity)

    @Query("DELETE FROM products")
    suspend fun clearAll()
}

@Dao
interface StockMovementDao {
    @Query("SELECT * FROM stock_movements ORDER BY timestamp DESC")
    fun observeAllMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements ORDER BY timestamp DESC")
    suspend fun getAllMovementsOnce(): List<StockMovementEntity>

    @Query("SELECT * FROM stock_movements WHERE productId = :productId ORDER BY timestamp DESC")
    fun observeMovementsForProduct(productId: Long): Flow<List<StockMovementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: StockMovementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovements(movements: List<StockMovementEntity>)

    @Query("DELETE FROM stock_movements")
    suspend fun clearAll()
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name ASC")
    fun observeAllCustomers(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getAllCustomersOnce(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    suspend fun getCustomerById(id: Long): CustomerEntity?

    @Query("SELECT * FROM customers WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getCustomerByRemoteId(remoteId: String): CustomerEntity?

    @Query("UPDATE customers SET remoteId = :remoteId WHERE id = :id")
    suspend fun updateRemoteId(id: Long, remoteId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomers(customers: List<CustomerEntity>)

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers")
    suspend fun clearAll()
}

@Dao
interface DebtTransactionDao {
    @Query("SELECT * FROM debt_transactions ORDER BY timestamp DESC")
    fun observeAllTransactions(): Flow<List<DebtTransactionEntity>>

    @Query("SELECT * FROM debt_transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsOnce(): List<DebtTransactionEntity>

    @Query("SELECT * FROM debt_transactions WHERE customerId = :customerId ORDER BY timestamp DESC")
    fun observeTransactionsForCustomer(customerId: Long): Flow<List<DebtTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: DebtTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<DebtTransactionEntity>)

    @Query("DELETE FROM debt_transactions")
    suspend fun clearAll()
}

@Dao
interface SaleDao {
    @Transaction
    @Query("SELECT * FROM sales ORDER BY timestamp DESC")
    fun observeAllSalesWithItems(): Flow<List<SaleWithItems>>

    @Transaction
    @Query("SELECT * FROM sales ORDER BY timestamp DESC")
    suspend fun getAllSalesWithItemsOnce(): List<SaleWithItems>

    @Query("SELECT * FROM sales ORDER BY timestamp DESC")
    suspend fun getAllSalesOnce(): List<SaleEntity>

    @Query("SELECT * FROM sale_items")
    suspend fun getAllSaleItemsOnce(): List<SaleItemEntity>

    @Query("SELECT COUNT(*) FROM sales")
    suspend fun getSalesCount(): Int

    @Query("SELECT * FROM sales WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getSaleByIdempotencyKey(key: String): SaleEntity?

    @Transaction
    @Query("SELECT * FROM sales WHERE id = :saleId LIMIT 1")
    suspend fun getSaleWithItemsById(saleId: Long): SaleWithItems?

    @Query("UPDATE sales SET remoteId = :remoteId WHERE id = :saleId")
    suspend fun updateRemoteId(saleId: Long, remoteId: String)

    @Query("UPDATE sales SET reprintCount = reprintCount + 1 WHERE id = :saleId")
    suspend fun incrementReprintCount(saleId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: SaleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSales(sales: List<SaleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Query("DELETE FROM sales WHERE id = :saleId")
    suspend fun deleteSaleById(saleId: Long)

    @Query("DELETE FROM sale_items")
    suspend fun clearAllItems()

    @Query("DELETE FROM sales")
    suspend fun clearAllSales()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY timestamp DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY timestamp DESC")
    suspend fun getAllExpensesOnce(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getExpenseById(id: Long): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE remoteId = :remoteId LIMIT 1")
    suspend fun getExpenseByRemoteId(remoteId: String): ExpenseEntity?

    @Query("UPDATE expenses SET remoteId = :remoteId WHERE id = :id")
    suspend fun updateRemoteId(id: Long, remoteId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun clearAll()
}

@Dao
interface EmployeeDao {
    @Query("SELECT * FROM employees ORDER BY name ASC")
    fun observeAllEmployees(): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employees ORDER BY name ASC")
    suspend fun getAllEmployeesOnce(): List<EmployeeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployee(employee: EmployeeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployees(employees: List<EmployeeEntity>)

    @Update
    suspend fun updateEmployee(employee: EmployeeEntity)

    @Delete
    suspend fun deleteEmployee(employee: EmployeeEntity)

    @Query("DELETE FROM employees")
    suspend fun clearAll()
}

@Dao
interface SyncOutboxDao {
    @Query("SELECT * FROM sync_outbox ORDER BY createdAt DESC")
    fun observeOutbox(): Flow<List<SyncOutboxEntity>>

    @Query("SELECT COUNT(*) FROM sync_outbox WHERE synced = 0")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(item: SyncOutboxEntity): Long

    @Query("SELECT * FROM sync_outbox WHERE synced = 0 AND attempts < :maxAttempts ORDER BY attempts ASC, createdAt ASC LIMIT 50")
    suspend fun getPendingOutbox(maxAttempts: Int = 10): List<SyncOutboxEntity>

    @Query("SELECT entityId FROM sync_outbox WHERE synced = 0 AND entityType = :entityType")
    suspend fun getPendingEntityIdsForType(entityType: String): List<Long>

    @Query("UPDATE sync_outbox SET attempts = 0 WHERE synced = 0 AND attempts >= 10")
    suspend fun resetExhaustedAttempts()

    @Query("UPDATE sync_outbox SET synced = 1, lastError = '' WHERE id = :id")
    suspend fun markSynced(id: Long)

    @Query("UPDATE sync_outbox SET attempts = attempts + 1, lastError = :error WHERE id = :id")
    suspend fun markFailed(id: Long, error: String)

    @Query("DELETE FROM sync_outbox WHERE synced = 1")
    suspend fun clearSynced()

    @Query("DELETE FROM sync_outbox")
    suspend fun clearAll()
}

@Dao
interface TaxDao {
    @Query("SELECT * FROM tax_categories ORDER BY isDefault DESC, name ASC")
    fun observeAllCategories(): Flow<List<TaxCategoryEntity>>

    @Query("SELECT * FROM tax_categories WHERE countryCode = :countryCode ORDER BY isDefault DESC, name ASC")
    fun observeCategoriesForCountry(countryCode: String): Flow<List<TaxCategoryEntity>>

    @Query("SELECT * FROM tax_categories WHERE countryCode = :countryCode ORDER BY isDefault DESC, name ASC")
    suspend fun getCategoriesForCountryOnce(countryCode: String): List<TaxCategoryEntity>

    @Query("SELECT * FROM tax_categories")
    suspend fun getAllCategoriesOnce(): List<TaxCategoryEntity>

    @Query("SELECT * FROM tax_categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: Long): TaxCategoryEntity?

    @Query("UPDATE tax_categories SET isDefault = 0 WHERE countryCode = :countryCode")
    suspend fun clearDefaultForCountry(countryCode: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: TaxCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<TaxCategoryEntity>)

    @Update
    suspend fun updateCategory(category: TaxCategoryEntity)

    @Delete
    suspend fun deleteCategory(category: TaxCategoryEntity)

    @Query("SELECT * FROM tax_audit_logs ORDER BY timestamp DESC")
    fun observeAuditLogs(): Flow<List<TaxAuditLogEntity>>

    @Query("SELECT * FROM tax_audit_logs ORDER BY timestamp DESC")
    suspend fun getAuditLogsOnce(): List<TaxAuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: TaxAuditLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLogs(logs: List<TaxAuditLogEntity>)

    @Query("DELETE FROM tax_categories")
    suspend fun clearAllCategories()

    @Query("DELETE FROM tax_audit_logs")
    suspend fun clearAllAuditLogs()
}

@Dao
interface PrinterDao {
    @Query("SELECT * FROM saved_printers ORDER BY isDefault DESC, name ASC")
    fun observePrinters(): Flow<List<SavedPrinterEntity>>

    @Query("SELECT * FROM saved_printers WHERE address = :address LIMIT 1")
    suspend fun findByAddress(address: String): SavedPrinterEntity?

    @Query("UPDATE saved_printers SET isDefault = 0")
    suspend fun clearDefaultPrinter()

    @Query("UPDATE saved_printers SET isDefault = 1 WHERE id = :printerId")
    suspend fun markDefaultPrinter(printerId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrinter(printer: SavedPrinterEntity): Long

    @Update
    suspend fun updatePrinter(printer: SavedPrinterEntity)

    @Delete
    suspend fun deletePrinter(printer: SavedPrinterEntity)

    @Query("SELECT * FROM print_jobs ORDER BY timestamp DESC LIMIT 100")
    fun observePrintJobs(): Flow<List<PrintJobEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrintJob(job: PrintJobEntity): Long
}
