package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.BizMasterDatabase
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtTransactionEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PrintJobEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.SaleWithItems
import com.example.data.local.SavedPrinterEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.TaxAuditLogEntity
import com.example.data.local.TaxCategoryEntity
import com.example.data.tax.CountryProfile
import com.example.data.tax.TaxCalculator
import com.example.data.tax.TaxableLineInput
import com.example.util.Formatters
import com.example.util.PinSecurity
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class CartItemDraft(
    val product: ProductEntity,
    val quantity: Int
)

class BusinessRepository(private val db: BizMasterDatabase) {
    private val productDao = db.productDao()
    private val stockMovementDao = db.stockMovementDao()
    private val customerDao = db.customerDao()
    private val debtDao = db.debtTransactionDao()
    private val saleDao = db.saleDao()
    private val expenseDao = db.expenseDao()
    private val employeeDao = db.employeeDao()
    private val syncOutboxDao = db.syncOutboxDao()
    private val taxDao = db.taxDao()
    private val printerDao = db.printerDao()

    val products: Flow<List<ProductEntity>> = productDao.observeAllProducts()
    val stockMovements: Flow<List<StockMovementEntity>> = stockMovementDao.observeAllMovements()
    val customers: Flow<List<CustomerEntity>> = customerDao.observeAllCustomers()
    val debtTransactions: Flow<List<DebtTransactionEntity>> = debtDao.observeAllTransactions()
    val sales: Flow<List<SaleWithItems>> = saleDao.observeAllSalesWithItems()
    val expenses: Flow<List<ExpenseEntity>> = expenseDao.observeAllExpenses()
    val employees: Flow<List<EmployeeEntity>> = employeeDao.observeAllEmployees()
    val syncOutbox: Flow<List<SyncOutboxEntity>> = syncOutboxDao.observeOutbox()
    val pendingSyncCount: Flow<Int> = syncOutboxDao.observePendingCount()
    val taxCategories: Flow<List<TaxCategoryEntity>> = taxDao.observeAllCategories()
    val taxAuditLogs: Flow<List<TaxAuditLogEntity>> = taxDao.observeAuditLogs()
    val savedPrinters: Flow<List<SavedPrinterEntity>> = printerDao.observePrinters()
    val printJobs: Flow<List<PrintJobEntity>> = printerDao.observePrintJobs()

    // region Products & Stock
    suspend fun saveProduct(
        id: Long = 0,
        name: String,
        sku: String,
        category: String,
        buyingPrice: Double,
        sellingPrice: Double,
        quantity: Int,
        lowStockThreshold: Int,
        unit: String,
        imagePath: String?,
        notes: String,
        taxCategoryId: Long? = null
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        if (id == 0L) {
            val newId = productDao.insertProduct(
                ProductEntity(
                    name = name.trim(),
                    sku = sku.trim(),
                    category = category.trim().ifBlank { "Other" },
                    buyingPrice = buyingPrice,
                    sellingPrice = sellingPrice,
                    quantity = quantity,
                    lowStockThreshold = lowStockThreshold.coerceAtLeast(0),
                    unit = unit.trim().ifBlank { "pcs" },
                    imagePath = imagePath,
                    notes = notes.trim(),
                    taxCategoryId = taxCategoryId,
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (quantity > 0) {
                stockMovementDao.insertMovement(
                    StockMovementEntity(
                        productId = newId,
                        productName = name.trim(),
                        type = "INITIAL",
                        quantityChange = quantity,
                        quantityAfter = quantity,
                        unitCost = buyingPrice,
                        note = "Opening stock",
                        timestamp = now
                    )
                )
            }
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "PRODUCT",
                    entityId = newId,
                    action = "CREATE",
                    payloadSummary = "Added product: ${name.trim()}",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
            newId
        } else {
            val existing = productDao.getProductById(id)
            val delta = if (existing != null) quantity - existing.quantity else 0
            productDao.updateProduct(
                ProductEntity(
                    id = id,
                    remoteId = existing?.remoteId,
                    name = name.trim(),
                    sku = sku.trim(),
                    category = category.trim().ifBlank { "Other" },
                    buyingPrice = buyingPrice,
                    sellingPrice = sellingPrice,
                    quantity = quantity,
                    lowStockThreshold = lowStockThreshold.coerceAtLeast(0),
                    unit = unit.trim().ifBlank { "pcs" },
                    imagePath = imagePath,
                    notes = notes.trim(),
                    taxCategoryId = taxCategoryId,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
            )
            if (delta != 0) {
                stockMovementDao.insertMovement(
                    StockMovementEntity(
                        productId = id,
                        productName = name.trim(),
                        type = if (delta > 0) "RESTOCK" else "ADJUSTMENT",
                        quantityChange = delta,
                        quantityAfter = quantity,
                        unitCost = buyingPrice,
                        note = "Edited product quantity",
                        timestamp = now
                    )
                )
            }
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "PRODUCT",
                    entityId = id,
                    action = "UPDATE",
                    payloadSummary = "Updated product: ${name.trim()}",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
            id
        }
    }

    suspend fun adjustStock(
        productId: Long,
        changeAmount: Int,
        movementType: String,
        note: String
    ) = db.withTransaction {
        val product = productDao.getProductById(productId) ?: return@withTransaction
        val newQty = (product.quantity + changeAmount).coerceAtLeast(0)
        val actualDelta = newQty - product.quantity
        if (actualDelta == 0) return@withTransaction
        val now = System.currentTimeMillis()
        productDao.updateProduct(product.copy(quantity = newQty, updatedAt = now))
        stockMovementDao.insertMovement(
            StockMovementEntity(
                productId = product.id,
                productName = product.name,
                type = movementType,
                quantityChange = actualDelta,
                quantityAfter = newQty,
                unitCost = product.buyingPrice,
                note = note.trim().ifBlank { movementType.lowercase().replaceFirstChar { it.uppercase() } },
                timestamp = now
            )
        )
        syncOutboxDao.enqueue(
            SyncOutboxEntity(
                entityType = "PRODUCT",
                entityId = product.id,
                action = "UPDATE",
                payloadSummary = "Stock ${if (actualDelta > 0) "+" else ""}$actualDelta: ${product.name}",
                idempotencyKey = UUID.randomUUID().toString()
            )
        )
    }

    suspend fun deleteProduct(product: ProductEntity) = db.withTransaction {
        productDao.deleteProduct(product)
        val remoteTag = product.remoteId?.takeIf { it.isNotBlank() }?.let { " | REMOTE:$it" } ?: ""
        syncOutboxDao.enqueue(
            SyncOutboxEntity(
                entityType = "PRODUCT",
                entityId = product.id,
                action = "DELETE",
                payloadSummary = "Deleted product: ${product.name}$remoteTag",
                idempotencyKey = UUID.randomUUID().toString()
            )
        )
    }
    // endregion

    // region Tax Management
    suspend fun ensureCountryTaxCategories(profile: CountryProfile) = db.withTransaction {
        val existing = taxDao.getCategoriesForCountryOnce(profile.code)
        if (existing.isEmpty()) {
            val now = System.currentTimeMillis()
            profile.defaultCategories.forEachIndexed { index, catName ->
                val type = when {
                    catName.contains("Exempt", ignoreCase = true) || catName.contains("Isento", ignoreCase = true) -> "EXEMPT"
                    catName.contains("Zero", ignoreCase = true) -> "ZERO_RATED"
                    else -> profile.taxSystem
                }
                taxDao.insertCategory(
                    TaxCategoryEntity(
                        countryCode = profile.code,
                        name = catName,
                        taxType = type,
                        ratePercent = 0.0, // Never invent tax rates — admin enters verified statutory rate
                        isDefault = index == 0,
                        isActive = true,
                        effectiveFrom = now,
                        updatedBy = "System Setup",
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun saveTaxCategory(
        id: Long = 0,
        countryCode: String,
        name: String,
        taxType: String,
        ratePercent: Double,
        isDefault: Boolean,
        effectiveFrom: Long,
        changedBy: String,
        reason: String
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        if (isDefault) taxDao.clearDefaultForCountry(countryCode)
        val safeRate = ratePercent.coerceIn(0.0, 100.0)
        if (id == 0L) {
            val newId = taxDao.insertCategory(
                TaxCategoryEntity(
                    countryCode = countryCode,
                    name = name.trim(),
                    taxType = taxType,
                    ratePercent = safeRate,
                    isDefault = isDefault,
                    isActive = true,
                    effectiveFrom = effectiveFrom,
                    updatedBy = changedBy.ifBlank { "Admin" },
                    updatedAt = now
                )
            )
            taxDao.insertAuditLog(
                TaxAuditLogEntity(
                    countryCode = countryCode,
                    taxCategoryName = name.trim(),
                    previousRate = 0.0,
                    newRate = safeRate,
                    effectiveDate = effectiveFrom,
                    changedBy = changedBy.ifBlank { "Admin" },
                    reason = reason.ifBlank { "Created tax category" },
                    timestamp = now
                )
            )
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "TAX_CATEGORY",
                    entityId = newId,
                    action = "CREATE",
                    payloadSummary = "Tax $name ($safeRate%) for $countryCode",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
            newId
        } else {
            val existing = taxDao.getCategoryById(id)
            val prevRate = existing?.ratePercent ?: 0.0
            taxDao.updateCategory(
                TaxCategoryEntity(
                    id = id,
                    countryCode = countryCode,
                    name = name.trim(),
                    taxType = taxType,
                    ratePercent = safeRate,
                    isDefault = isDefault,
                    isActive = existing?.isActive ?: true,
                    effectiveFrom = effectiveFrom,
                    updatedBy = changedBy.ifBlank { "Admin" },
                    updatedAt = now
                )
            )
            taxDao.insertAuditLog(
                TaxAuditLogEntity(
                    countryCode = countryCode,
                    taxCategoryName = name.trim(),
                    previousRate = prevRate,
                    newRate = safeRate,
                    effectiveDate = effectiveFrom,
                    changedBy = changedBy.ifBlank { "Admin" },
                    reason = reason.ifBlank { "Updated tax rate" },
                    timestamp = now
                )
            )
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "TAX_CATEGORY",
                    entityId = id,
                    action = "UPDATE",
                    payloadSummary = "Updated tax $name: $prevRate% -> $safeRate%",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
            id
        }
    }

    suspend fun deleteTaxCategory(category: TaxCategoryEntity) {
        taxDao.deleteCategory(category)
    }
    // endregion

    // region Printers & Print Jobs
    suspend fun savePrinter(printer: SavedPrinterEntity): Long = db.withTransaction {
        if (printer.isDefault) printerDao.clearDefaultPrinter()
        val existing = if (printer.id == 0L) printerDao.findByAddress(printer.address) else null
        if (existing != null) {
            val updated = existing.copy(
                name = printer.name,
                connectionType = printer.connectionType,
                paperWidthMm = printer.paperWidthMm,
                isDefault = printer.isDefault || existing.isDefault,
                lastConnectedAt = System.currentTimeMillis()
            )
            printerDao.updatePrinter(updated)
            existing.id
        } else {
            printerDao.insertPrinter(printer)
        }
    }

    suspend fun setDefaultPrinter(printerId: Long) = db.withTransaction {
        printerDao.clearDefaultPrinter()
        printerDao.markDefaultPrinter(printerId)
    }

    suspend fun deletePrinter(printer: SavedPrinterEntity) {
        printerDao.deletePrinter(printer)
    }

    suspend fun logPrintJob(
        saleId: Long?,
        receiptNumber: String,
        printerName: String,
        paperWidthMm: Int,
        status: String,
        errorMessage: String = ""
    ) {
        printerDao.insertPrintJob(
            PrintJobEntity(
                saleId = saleId,
                receiptNumber = receiptNumber,
                printerName = printerName,
                paperWidthMm = paperWidthMm,
                status = status,
                errorMessage = errorMessage,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun incrementReprintCount(saleId: Long) {
        saleDao.incrementReprintCount(saleId)
    }
    // endregion

    // region Sales POS (with Tax Engine + Idempotency Key)
    suspend fun completeSale(
        cart: List<CartItemDraft>,
        discountAmount: Double,
        paymentMethod: String, // CASH, MOBILE_MONEY, CREDIT
        paymentReference: String,
        amountPaid: Double,
        customerId: Long?,
        cashierName: String,
        note: String,
        countryCode: String = "MW",
        taxType: String = "VAT",
        taxEnabled: Boolean = false,
        taxInclusive: Boolean = true,
        taxCategories: List<TaxCategoryEntity> = emptyList(),
        idempotencyKey: String = UUID.randomUUID().toString()
    ): Result<SaleWithItems> {
        if (cart.isEmpty()) return Result.failure(IllegalArgumentException("Cart is empty"))
        return runCatching {
            db.withTransaction {
                // Duplicate transaction protection via idempotency key
                saleDao.getSaleByIdempotencyKey(idempotencyKey)?.let { existing ->
                    val existingItems = saleDao.getAllSaleItemsOnce().filter { it.saleId == existing.id }
                    return@withTransaction SaleWithItems(existing, existingItems)
                }

                val now = System.currentTimeMillis()
                val countryTaxCats = taxCategories.filter { it.countryCode == countryCode }
                val defaultTaxCat = countryTaxCats.firstOrNull { it.isDefault } ?: countryTaxCats.firstOrNull()
                val taxCatMap = taxCategories.associateBy { it.id }

                // Verify live stock quantities inside transaction
                val freshProducts = mutableMapOf<Long, ProductEntity>()
                for (item in cart) {
                    val fresh = productDao.getProductById(item.product.id)
                        ?: throw IllegalStateException("${item.product.name} no longer exists")
                    if (fresh.quantity < item.quantity) {
                        throw IllegalStateException("Not enough stock for ${fresh.name} (${fresh.quantity} left)")
                    }
                    freshProducts[fresh.id] = fresh
                }

                val taxInputs = cart.map { draft ->
                    val fresh = freshProducts[draft.product.id]!!
                    val cat = fresh.taxCategoryId?.let { taxCatMap[it] } ?: defaultTaxCat
                    TaxableLineInput(
                        lineId = fresh.id,
                        grossLineTotal = fresh.sellingPrice * draft.quantity,
                        taxCategoryName = cat?.name ?: "",
                        taxRatePercent = if (taxEnabled) (cat?.ratePercent ?: 0.0) else 0.0
                    )
                }

                val taxResult = TaxCalculator.calculate(
                    lines = taxInputs,
                    discountAmount = discountAmount,
                    taxEnabled = taxEnabled,
                    taxInclusive = taxInclusive
                )

                val totalCost = cart.sumOf { it.product.buyingPrice * it.quantity }
                val customer = if (customerId != null) customerDao.getCustomerById(customerId) else null
                if (paymentMethod == "CREDIT" && customer == null) {
                    throw IllegalArgumentException("Please select a customer for credit sales")
                }

                val paid = when (paymentMethod) {
                    "CREDIT" -> amountPaid.coerceIn(0.0, taxResult.grandTotal)
                    else -> amountPaid.coerceAtLeast(0.0)
                }
                val changeGiven = if (paymentMethod != "CREDIT" && paid > taxResult.grandTotal) paid - taxResult.grandTotal else 0.0
                val balanceDue = if (paymentMethod == "CREDIT") (taxResult.grandTotal - paid).coerceAtLeast(0.0) else 0.0

                val count = saleDao.getSalesCount() + 1
                val receiptNo = String.format(
                    Locale.US,
                    "BM-%s-%04d",
                    Formatters.formatFileTimestamp(now).take(8),
                    count
                )

                val saleEntity = SaleEntity(
                    receiptNumber = receiptNo,
                    subtotal = taxResult.subtotal,
                    discountAmount = taxResult.discountAmount,
                    totalAmount = taxResult.grandTotal,
                    totalCost = totalCost,
                    amountPaid = paid,
                    changeGiven = changeGiven,
                    balanceDue = balanceDue,
                    paymentMethod = paymentMethod,
                    paymentReference = paymentReference.trim(),
                    customerId = customer?.id,
                    customerName = customer?.name,
                    cashierName = cashierName.ifBlank { "Owner" },
                    note = note.trim(),
                    countryCode = countryCode,
                    taxType = taxType,
                    taxInclusive = taxInclusive,
                    taxableAmount = taxResult.taxableAmount,
                    taxAmount = taxResult.totalTax,
                    taxBreakdownJson = TaxCalculator.breakdownToJson(taxResult.breakdown),
                    fiscalStatus = "NOT_CONFIGURED",
                    fiscalReference = "",
                    idempotencyKey = idempotencyKey,
                    reprintCount = 0,
                    timestamp = now
                )
                val saleId = saleDao.insertSale(saleEntity)

                val lineTaxMap = taxResult.lines.associateBy { it.lineId }
                val saleItems = cart.map { draft ->
                    val fresh = freshProducts[draft.product.id]!!
                    val lineTax = lineTaxMap[fresh.id]
                    SaleItemEntity(
                        saleId = saleId,
                        productId = fresh.id,
                        productName = fresh.name,
                        unit = fresh.unit,
                        quantity = draft.quantity,
                        buyingPrice = fresh.buyingPrice,
                        sellingPrice = fresh.sellingPrice,
                        lineTotal = fresh.sellingPrice * draft.quantity,
                        taxCategoryName = lineTax?.taxCategoryName ?: "",
                        taxRatePercent = lineTax?.taxRatePercent ?: 0.0,
                        taxAmount = lineTax?.taxAmount ?: 0.0
                    )
                }
                saleDao.insertSaleItems(saleItems)

                for (draft in cart) {
                    val fresh = freshProducts[draft.product.id]!!
                    val updatedQty = (fresh.quantity - draft.quantity).coerceAtLeast(0)
                    productDao.updateProduct(fresh.copy(quantity = updatedQty, updatedAt = now))
                    stockMovementDao.insertMovement(
                        StockMovementEntity(
                            productId = fresh.id,
                            productName = fresh.name,
                            type = "SALE",
                            quantityChange = -draft.quantity,
                            quantityAfter = updatedQty,
                            unitCost = fresh.buyingPrice,
                            note = "Sale $receiptNo",
                            timestamp = now
                        )
                    )
                }

                if (customer != null && balanceDue > 0.004) {
                    val newBalance = customer.balance + balanceDue
                    customerDao.updateCustomer(customer.copy(balance = newBalance, updatedAt = now))
                    debtDao.insertTransaction(
                        DebtTransactionEntity(
                            customerId = customer.id,
                            type = "DEBT",
                            amount = balanceDue,
                            balanceAfter = newBalance,
                            paymentMethod = "CREDIT_SALE",
                            referenceSaleId = saleId,
                            note = "Credit sale $receiptNo" + if (paid > 0) " (deposit paid)" else "",
                            timestamp = now
                        )
                    )
                }

                syncOutboxDao.enqueue(
                    SyncOutboxEntity(
                        entityType = "SALE",
                        entityId = saleId,
                        action = "CREATE",
                        payloadSummary = "Sale $receiptNo ($paymentMethod)",
                        idempotencyKey = "sale:$idempotencyKey"
                    )
                )

                SaleWithItems(sale = saleEntity.copy(id = saleId), items = saleItems)
            }
        }
    }
    // endregion

    // region Customers & Debts
    suspend fun saveCustomer(
        id: Long = 0,
        name: String,
        phone: String,
        address: String,
        creditLimit: Double,
        notes: String
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        if (id == 0L) {
            val newId = customerDao.insertCustomer(
                CustomerEntity(
                    name = name.trim(),
                    phone = phone.trim(),
                    address = address.trim(),
                    creditLimit = creditLimit.coerceAtLeast(0.0),
                    balance = 0.0,
                    notes = notes.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "CUSTOMER",
                    entityId = newId,
                    action = "CREATE",
                    payloadSummary = "Added customer: ${name.trim()}",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
            newId
        } else {
            val existing = customerDao.getCustomerById(id) ?: return@withTransaction id
            customerDao.updateCustomer(
                existing.copy(
                    name = name.trim(),
                    phone = phone.trim(),
                    address = address.trim(),
                    creditLimit = creditLimit.coerceAtLeast(0.0),
                    notes = notes.trim(),
                    updatedAt = now
                )
            )
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "CUSTOMER",
                    entityId = id,
                    action = "UPDATE",
                    payloadSummary = "Updated customer: ${name.trim()}",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
            id
        }
    }

    suspend fun deleteCustomer(customer: CustomerEntity) = db.withTransaction {
        customerDao.deleteCustomer(customer)
        val remoteTag = customer.remoteId?.takeIf { it.isNotBlank() }?.let { " | REMOTE:$it" } ?: ""
        syncOutboxDao.enqueue(
            SyncOutboxEntity(
                entityType = "CUSTOMER",
                entityId = customer.id,
                action = "DELETE",
                payloadSummary = "Deleted customer: ${customer.name}$remoteTag",
                idempotencyKey = UUID.randomUUID().toString()
            )
        )
    }

    suspend fun recordDebtTransaction(
        customerId: Long,
        type: String,
        amount: Double,
        paymentMethod: String,
        note: String,
        timestamp: Long = System.currentTimeMillis()
    ): Result<Unit> = runCatching {
        if (amount <= 0) throw IllegalArgumentException("Amount must be greater than zero")
        db.withTransaction {
            val customer = customerDao.getCustomerById(customerId)
                ?: throw IllegalStateException("Customer not found")
            val newBalance = if (type == "DEBT") {
                customer.balance + amount
            } else {
                (customer.balance - amount).coerceAtLeast(0.0)
            }
            customerDao.updateCustomer(
                customer.copy(
                    balance = newBalance,
                    updatedAt = System.currentTimeMillis()
                )
            )
            val txId = debtDao.insertTransaction(
                DebtTransactionEntity(
                    customerId = customerId,
                    type = type,
                    amount = amount,
                    balanceAfter = newBalance,
                    paymentMethod = paymentMethod,
                    note = note.trim().ifBlank { if (type == "DEBT") "Manual debt entry" else "Debt payment" },
                    timestamp = timestamp
                )
            )
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "DEBT",
                    entityId = txId,
                    action = "CREATE",
                    payloadSummary = "$type for ${customer.name}: $amount",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
        }
    }
    // endregion

    // region Expenses
    suspend fun saveExpense(
        id: Long = 0,
        category: String,
        description: String,
        amount: Double,
        paymentMethod: String,
        note: String,
        timestamp: Long
    ): Long = db.withTransaction {
        if (id == 0L) {
            val newId = expenseDao.insertExpense(
                ExpenseEntity(
                    category = category,
                    description = description.trim(),
                    amount = amount,
                    paymentMethod = paymentMethod,
                    note = note.trim(),
                    timestamp = timestamp
                )
            )
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "EXPENSE",
                    entityId = newId,
                    action = "CREATE",
                    payloadSummary = "Expense: $category ($amount)",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
            newId
        } else {
            expenseDao.updateExpense(
                ExpenseEntity(
                    id = id,
                    category = category,
                    description = description.trim(),
                    amount = amount,
                    paymentMethod = paymentMethod,
                    note = note.trim(),
                    timestamp = timestamp
                )
            )
            syncOutboxDao.enqueue(
                SyncOutboxEntity(
                    entityType = "EXPENSE",
                    entityId = id,
                    action = "UPDATE",
                    payloadSummary = "Updated expense: $category ($amount)",
                    idempotencyKey = UUID.randomUUID().toString()
                )
            )
            id
        }
    }

    suspend fun deleteExpense(expense: ExpenseEntity) = db.withTransaction {
        expenseDao.deleteExpense(expense)
        val remoteTag = expense.remoteId?.takeIf { it.isNotBlank() }?.let { " | REMOTE:$it" } ?: ""
        syncOutboxDao.enqueue(
            SyncOutboxEntity(
                entityType = "EXPENSE",
                entityId = expense.id,
                action = "DELETE",
                payloadSummary = "Deleted expense: ${expense.description}$remoteTag",
                idempotencyKey = UUID.randomUUID().toString()
            )
        )
    }
    // endregion

    // region Employees
    suspend fun addEmployee(name: String, role: String, phone: String, optionalPin: String): Long {
        val pinHash = if (optionalPin.isNotBlank()) {
            val salt = PinSecurity.generateSalt()
            "$salt$${PinSecurity.hashPin(optionalPin, salt)}"
        } else {
            ""
        }
        val id = employeeDao.insertEmployee(
            EmployeeEntity(
                name = name.trim(),
                role = role,
                phone = phone.trim(),
                pinHash = pinHash,
                isActive = true
            )
        )
        syncOutboxDao.enqueue(
            SyncOutboxEntity(
                entityType = "EMPLOYEE",
                entityId = id,
                action = "CREATE",
                payloadSummary = "Added staff profile: ${name.trim()}",
                idempotencyKey = UUID.randomUUID().toString()
            )
        )
        return id
    }

    suspend fun toggleEmployeeActive(employee: EmployeeEntity) {
        employeeDao.updateEmployee(employee.copy(isActive = !employee.isActive))
    }

    suspend fun deleteEmployee(employee: EmployeeEntity) {
        employeeDao.deleteEmployee(employee)
    }
    // endregion

    // region Offline JSON Backup & Restore (v2 incl. Tax tables)
    suspend fun exportBackupJson(businessName: String, currencyCode: String): String {
        val root = JSONObject()
        root.put("app", "BizMaster Africa")
        root.put("schemaVersion", 2)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("businessName", businessName)
        root.put("currencyCode", currencyCode)

        val productsArr = JSONArray()
        productDao.getAllProductsOnce().forEach { p ->
            productsArr.put(JSONObject().apply {
                put("id", p.id); put("name", p.name); put("sku", p.sku); put("category", p.category)
                put("buyingPrice", p.buyingPrice); put("sellingPrice", p.sellingPrice)
                put("quantity", p.quantity); put("lowStockThreshold", p.lowStockThreshold)
                put("unit", p.unit); put("notes", p.notes)
                put("taxCategoryId", p.taxCategoryId ?: JSONObject.NULL)
                put("createdAt", p.createdAt); put("updatedAt", p.updatedAt)
            })
        }
        root.put("products", productsArr)

        val movementsArr = JSONArray()
        stockMovementDao.getAllMovementsOnce().forEach { m ->
            movementsArr.put(JSONObject().apply {
                put("id", m.id); put("productId", m.productId); put("productName", m.productName)
                put("type", m.type); put("quantityChange", m.quantityChange)
                put("quantityAfter", m.quantityAfter); put("unitCost", m.unitCost)
                put("note", m.note); put("timestamp", m.timestamp)
            })
        }
        root.put("stockMovements", movementsArr)

        val customersArr = JSONArray()
        customerDao.getAllCustomersOnce().forEach { c ->
            customersArr.put(JSONObject().apply {
                put("id", c.id); put("name", c.name); put("phone", c.phone); put("address", c.address)
                put("creditLimit", c.creditLimit); put("balance", c.balance); put("notes", c.notes)
                put("createdAt", c.createdAt); put("updatedAt", c.updatedAt)
            })
        }
        root.put("customers", customersArr)

        val debtsArr = JSONArray()
        debtDao.getAllTransactionsOnce().forEach { d ->
            debtsArr.put(JSONObject().apply {
                put("id", d.id); put("customerId", d.customerId); put("type", d.type)
                put("amount", d.amount); put("balanceAfter", d.balanceAfter)
                put("paymentMethod", d.paymentMethod)
                put("referenceSaleId", d.referenceSaleId ?: JSONObject.NULL)
                put("note", d.note); put("timestamp", d.timestamp)
            })
        }
        root.put("debtTransactions", debtsArr)

        val salesArr = JSONArray()
        saleDao.getAllSalesOnce().forEach { s ->
            salesArr.put(JSONObject().apply {
                put("id", s.id); put("receiptNumber", s.receiptNumber)
                put("subtotal", s.subtotal); put("discountAmount", s.discountAmount)
                put("totalAmount", s.totalAmount); put("totalCost", s.totalCost)
                put("amountPaid", s.amountPaid); put("changeGiven", s.changeGiven)
                put("balanceDue", s.balanceDue); put("paymentMethod", s.paymentMethod)
                put("paymentReference", s.paymentReference)
                put("customerId", s.customerId ?: JSONObject.NULL)
                put("customerName", s.customerName ?: JSONObject.NULL)
                put("cashierName", s.cashierName); put("note", s.note)
                put("countryCode", s.countryCode); put("taxType", s.taxType)
                put("taxInclusive", s.taxInclusive); put("taxableAmount", s.taxableAmount)
                put("taxAmount", s.taxAmount); put("taxBreakdownJson", s.taxBreakdownJson)
                put("fiscalStatus", s.fiscalStatus); put("fiscalReference", s.fiscalReference)
                put("idempotencyKey", s.idempotencyKey ?: JSONObject.NULL)
                put("reprintCount", s.reprintCount); put("timestamp", s.timestamp)
            })
        }
        root.put("sales", salesArr)

        val saleItemsArr = JSONArray()
        saleDao.getAllSaleItemsOnce().forEach { i ->
            saleItemsArr.put(JSONObject().apply {
                put("id", i.id); put("saleId", i.saleId); put("productId", i.productId)
                put("productName", i.productName); put("unit", i.unit); put("quantity", i.quantity)
                put("buyingPrice", i.buyingPrice); put("sellingPrice", i.sellingPrice)
                put("lineTotal", i.lineTotal); put("taxCategoryName", i.taxCategoryName)
                put("taxRatePercent", i.taxRatePercent); put("taxAmount", i.taxAmount)
            })
        }
        root.put("saleItems", saleItemsArr)

        val expensesArr = JSONArray()
        expenseDao.getAllExpensesOnce().forEach { e ->
            expensesArr.put(JSONObject().apply {
                put("id", e.id); put("category", e.category); put("description", e.description)
                put("amount", e.amount); put("paymentMethod", e.paymentMethod)
                put("note", e.note); put("timestamp", e.timestamp)
            })
        }
        root.put("expenses", expensesArr)

        val empArr = JSONArray()
        employeeDao.getAllEmployeesOnce().forEach { e ->
            empArr.put(JSONObject().apply {
                put("id", e.id); put("name", e.name); put("role", e.role)
                put("phone", e.phone); put("isActive", e.isActive); put("createdAt", e.createdAt)
            })
        }
        root.put("employees", empArr)

        val taxCatArr = JSONArray()
        taxDao.getAllCategoriesOnce().forEach { t ->
            taxCatArr.put(JSONObject().apply {
                put("id", t.id); put("countryCode", t.countryCode); put("name", t.name)
                put("taxType", t.taxType); put("ratePercent", t.ratePercent)
                put("isDefault", t.isDefault); put("isActive", t.isActive)
                put("effectiveFrom", t.effectiveFrom); put("updatedBy", t.updatedBy)
                put("updatedAt", t.updatedAt)
            })
        }
        root.put("taxCategories", taxCatArr)

        val taxLogArr = JSONArray()
        taxDao.getAuditLogsOnce().forEach { l ->
            taxLogArr.put(JSONObject().apply {
                put("id", l.id); put("countryCode", l.countryCode); put("taxCategoryName", l.taxCategoryName)
                put("previousRate", l.previousRate); put("newRate", l.newRate)
                put("effectiveDate", l.effectiveDate); put("changedBy", l.changedBy)
                put("reason", l.reason); put("timestamp", l.timestamp)
            })
        }
        root.put("taxAuditLogs", taxLogArr)

        return root.toString(2)
    }

    suspend fun restoreFromBackupJson(jsonString: String): Result<String> = runCatching {
        val root = JSONObject(jsonString)
        if (root.optString("app") != "BizMaster Africa") {
            throw IllegalArgumentException("This file is not a valid BizMaster Africa backup.")
        }

        val products = mutableListOf<ProductEntity>()
        root.optJSONArray("products")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                products.add(
                    ProductEntity(
                        id = o.getLong("id"), name = o.getString("name"),
                        sku = o.optString("sku"), category = o.optString("category", "Groceries"),
                        buyingPrice = o.optDouble("buyingPrice", 0.0),
                        sellingPrice = o.optDouble("sellingPrice", 0.0),
                        quantity = o.optInt("quantity", 0),
                        lowStockThreshold = o.optInt("lowStockThreshold", 5),
                        unit = o.optString("unit", "pcs"), notes = o.optString("notes"),
                        taxCategoryId = if (o.isNull("taxCategoryId")) null else o.optLong("taxCategoryId"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val customers = mutableListOf<CustomerEntity>()
        root.optJSONArray("customers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                customers.add(
                    CustomerEntity(
                        id = o.getLong("id"), name = o.getString("name"),
                        phone = o.optString("phone"), address = o.optString("address"),
                        creditLimit = o.optDouble("creditLimit", 0.0),
                        balance = o.optDouble("balance", 0.0), notes = o.optString("notes"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val sales = mutableListOf<SaleEntity>()
        root.optJSONArray("sales")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                sales.add(
                    SaleEntity(
                        id = o.getLong("id"), receiptNumber = o.getString("receiptNumber"),
                        subtotal = o.optDouble("subtotal", 0.0),
                        discountAmount = o.optDouble("discountAmount", 0.0),
                        totalAmount = o.optDouble("totalAmount", 0.0),
                        totalCost = o.optDouble("totalCost", 0.0),
                        amountPaid = o.optDouble("amountPaid", 0.0),
                        changeGiven = o.optDouble("changeGiven", 0.0),
                        balanceDue = o.optDouble("balanceDue", 0.0),
                        paymentMethod = o.optString("paymentMethod", "CASH"),
                        paymentReference = o.optString("paymentReference"),
                        customerId = if (o.isNull("customerId")) null else o.getLong("customerId"),
                        customerName = if (o.isNull("customerName")) null else o.getString("customerName"),
                        cashierName = o.optString("cashierName", "Owner"),
                        note = o.optString("note"),
                        countryCode = o.optString("countryCode", "MW"),
                        taxType = o.optString("taxType", "VAT"),
                        taxInclusive = o.optBoolean("taxInclusive", true),
                        taxableAmount = o.optDouble("taxableAmount", 0.0),
                        taxAmount = o.optDouble("taxAmount", 0.0),
                        taxBreakdownJson = o.optString("taxBreakdownJson", "[]"),
                        fiscalStatus = o.optString("fiscalStatus", "NOT_CONFIGURED"),
                        fiscalReference = o.optString("fiscalReference", ""),
                        idempotencyKey = if (o.isNull("idempotencyKey")) null else o.optString("idempotencyKey"),
                        reprintCount = o.optInt("reprintCount", 0),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        val saleItems = mutableListOf<SaleItemEntity>()
        root.optJSONArray("saleItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                saleItems.add(
                    SaleItemEntity(
                        id = o.getLong("id"), saleId = o.getLong("saleId"),
                        productId = o.getLong("productId"), productName = o.getString("productName"),
                        unit = o.optString("unit", "pcs"), quantity = o.optInt("quantity", 1),
                        buyingPrice = o.optDouble("buyingPrice", 0.0),
                        sellingPrice = o.optDouble("sellingPrice", 0.0),
                        lineTotal = o.optDouble("lineTotal", 0.0),
                        taxCategoryName = o.optString("taxCategoryName", ""),
                        taxRatePercent = o.optDouble("taxRatePercent", 0.0),
                        taxAmount = o.optDouble("taxAmount", 0.0)
                    )
                )
            }
        }

        val movements = mutableListOf<StockMovementEntity>()
        root.optJSONArray("stockMovements")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                movements.add(
                    StockMovementEntity(
                        id = o.getLong("id"), productId = o.getLong("productId"),
                        productName = o.optString("productName"),
                        type = o.optString("type", "ADJUSTMENT"),
                        quantityChange = o.optInt("quantityChange", 0),
                        quantityAfter = o.optInt("quantityAfter", 0),
                        unitCost = o.optDouble("unitCost", 0.0),
                        note = o.optString("note"),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        val debts = mutableListOf<DebtTransactionEntity>()
        root.optJSONArray("debtTransactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                debts.add(
                    DebtTransactionEntity(
                        id = o.getLong("id"), customerId = o.getLong("customerId"),
                        type = o.optString("type", "DEBT"), amount = o.optDouble("amount", 0.0),
                        balanceAfter = o.optDouble("balanceAfter", 0.0),
                        paymentMethod = o.optString("paymentMethod", "CASH"),
                        referenceSaleId = if (o.isNull("referenceSaleId")) null else o.getLong("referenceSaleId"),
                        note = o.optString("note"),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        val expenses = mutableListOf<ExpenseEntity>()
        root.optJSONArray("expenses")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                expenses.add(
                    ExpenseEntity(
                        id = o.getLong("id"), category = o.optString("category", "Other"),
                        description = o.optString("description"),
                        amount = o.optDouble("amount", 0.0),
                        paymentMethod = o.optString("paymentMethod", "CASH"),
                        note = o.optString("note"),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        val employees = mutableListOf<EmployeeEntity>()
        root.optJSONArray("employees")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                employees.add(
                    EmployeeEntity(
                        id = o.getLong("id"), name = o.optString("name"),
                        role = o.optString("role", "Cashier"), phone = o.optString("phone"),
                        isActive = o.optBoolean("isActive", true),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val taxCats = mutableListOf<TaxCategoryEntity>()
        root.optJSONArray("taxCategories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                taxCats.add(
                    TaxCategoryEntity(
                        id = o.getLong("id"), countryCode = o.optString("countryCode", "MW"),
                        name = o.optString("name"), taxType = o.optString("taxType", "VAT"),
                        ratePercent = o.optDouble("ratePercent", 0.0),
                        isDefault = o.optBoolean("isDefault", false),
                        isActive = o.optBoolean("isActive", true),
                        effectiveFrom = o.optLong("effectiveFrom", System.currentTimeMillis()),
                        updatedBy = o.optString("updatedBy", "Admin"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val taxLogs = mutableListOf<TaxAuditLogEntity>()
        root.optJSONArray("taxAuditLogs")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                taxLogs.add(
                    TaxAuditLogEntity(
                        id = o.getLong("id"), countryCode = o.optString("countryCode", "MW"),
                        taxCategoryName = o.optString("taxCategoryName"),
                        previousRate = o.optDouble("previousRate", 0.0),
                        newRate = o.optDouble("newRate", 0.0),
                        effectiveDate = o.optLong("effectiveDate", System.currentTimeMillis()),
                        changedBy = o.optString("changedBy", "Admin"),
                        reason = o.optString("reason"),
                        timestamp = o.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        db.withTransaction {
            saleDao.clearAllItems(); saleDao.clearAllSales()
            debtDao.clearAll(); stockMovementDao.clearAll()
            productDao.clearAll(); customerDao.clearAll()
            expenseDao.clearAll(); employeeDao.clearAll()
            taxDao.clearAllCategories(); taxDao.clearAllAuditLogs()

            if (taxCats.isNotEmpty()) taxDao.insertCategories(taxCats)
            if (taxLogs.isNotEmpty()) taxDao.insertAuditLogs(taxLogs)
            if (products.isNotEmpty()) productDao.insertProducts(products)
            if (customers.isNotEmpty()) customerDao.insertCustomers(customers)
            if (sales.isNotEmpty()) saleDao.insertSales(sales)
            if (saleItems.isNotEmpty()) saleDao.insertSaleItems(saleItems)
            if (movements.isNotEmpty()) {
                val validProductIds = products.map { it.id }.toSet()
                stockMovementDao.insertMovements(movements.filter { it.productId in validProductIds })
            }
            if (debts.isNotEmpty()) {
                val validCustomerIds = customers.map { it.id }.toSet()
                debtDao.insertTransactions(debts.filter { it.customerId in validCustomerIds })
            }
            if (expenses.isNotEmpty()) expenseDao.insertExpenses(expenses)
            if (employees.isNotEmpty()) employeeDao.insertEmployees(employees)
        }
        "Restored ${products.size} products, ${sales.size} sales, ${customers.size} customers, ${expenses.size} expenses, ${taxCats.size} tax categories."
    }
    // endregion
}
