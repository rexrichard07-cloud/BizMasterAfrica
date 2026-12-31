package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BizMasterApp
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtTransactionEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleWithItems
import com.example.data.local.StockMovementEntity
import com.example.data.local.SyncOutboxEntity
import com.example.data.preferences.BusinessSettings
import com.example.data.repository.CartItemDraft
import com.example.ui.components.ChartPoint
import com.example.util.BestSellerEntry
import com.example.util.ExportHelper
import com.example.util.Formatters
import com.example.util.PinSecurity
import com.example.util.ReportSummaryData
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class ReportRange(val label: String) {
    TODAY("Today"),
    WEEK("Last 7 Days"),
    MONTH("This Month"),
    LAST_30("Last 30 Days"),
    ALL("All Time"),
    CUSTOM("Custom Range")
}

data class DashboardMetrics(
    val todaySales: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val todayProfit: Double = 0.0,
    val todaySalesCount: Int = 0,
    val totalStockItems: Int = 0,
    val totalStockProducts: Int = 0,
    val totalStockValueCost: Double = 0.0,
    val totalStockValueSell: Double = 0.0,
    val lowStockCount: Int = 0,
    val outstandingDebts: Double = 0.0,
    val debtorCount: Int = 0,
    val weeklySalesPoints: List<ChartPoint> = emptyList(),
    val monthlySalesPoints: List<ChartPoint> = emptyList()
)

data class PosCartState(
    val items: Map<Long, Int> = emptyMap(), // productId -> quantity
    val discountValue: Double = 0.0,
    val discountIsPercent: Boolean = false,
    val paymentMethod: String = "CASH", // CASH, MOBILE_MONEY, CREDIT
    val paymentReference: String = "",
    val selectedCustomerId: Long? = null,
    val amountPaidInput: String = "",
    val note: String = ""
)

class BizMasterViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as BizMasterApp).container
    private val repository = container.repository
    private val settingsRepo = container.settingsRepository
    private val networkMonitor = container.networkMonitor

    val settings: StateFlow<BusinessSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessSettings())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val products: StateFlow<List<ProductEntity>> = repository.products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stockMovements: StateFlow<List<StockMovementEntity>> = repository.stockMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customers: StateFlow<List<CustomerEntity>> = repository.customers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val debtTransactions: StateFlow<List<DebtTransactionEntity>> = repository.debtTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sales: StateFlow<List<SaleWithItems>> = repository.sales
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val employees: StateFlow<List<EmployeeEntity>> = repository.employees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncOutbox: StateFlow<List<SyncOutboxEntity>> = repository.syncOutbox
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingSyncCount: StateFlow<Int> = repository.pendingSyncCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val _cart = MutableStateFlow(PosCartState())
    val cart: StateFlow<PosCartState> = _cart.asStateFlow()

    private val _latestReceipt = MutableStateFlow<SaleWithItems?>(null)
    val latestReceipt: StateFlow<SaleWithItems?> = _latestReceipt.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _selectedReportRange = MutableStateFlow(ReportRange.MONTH)
    val selectedReportRange: StateFlow<ReportRange> = _selectedReportRange.asStateFlow()

    private val _customRangeStart = MutableStateFlow(Formatters.startOfMonth())
    val customRangeStart: StateFlow<Long> = _customRangeStart.asStateFlow()

    private val _customRangeEnd = MutableStateFlow(Formatters.endOfDay())
    val customRangeEnd: StateFlow<Long> = _customRangeEnd.asStateFlow()

    private val _message = MutableSharedFlow<String>()
    val message: SharedFlow<String> = _message.asSharedFlow()

    val dashboard: StateFlow<DashboardMetrics> = combine(
        products,
        sales,
        expenses,
        customers
    ) { prodList, saleList, expList, custList ->
        val todayStart = Formatters.startOfDay()
        val todayEnd = Formatters.endOfDay()

        val todaysSalesList = saleList.filter { it.sale.timestamp in todayStart..todayEnd }
        val todaySalesTotal = todaysSalesList.sumOf { it.sale.totalAmount }
        val todayCostTotal = todaysSalesList.sumOf { it.sale.totalCost }
        val todayExpensesTotal = expList
            .filter { it.timestamp in todayStart..todayEnd }
            .sumOf { it.amount }
        val todayProfit = (todaySalesTotal - todayCostTotal) - todayExpensesTotal

        val totalStockUnits = prodList.sumOf { it.quantity }
        val stockValueCost = prodList.sumOf { it.buyingPrice * it.quantity }
        val stockValueSell = prodList.sumOf { it.sellingPrice * it.quantity }
        val lowStockCount = prodList.count { it.quantity <= it.lowStockThreshold }
        val outstandingDebt = custList.sumOf { it.balance.coerceAtLeast(0.0) }
        val debtorCount = custList.count { it.balance > 0.004 }

        // Weekly sales (last 7 days including today)
        val weeklyPoints = (6 downTo 0).map { daysAgo ->
            val start = Formatters.daysAgoStart(daysAgo)
            val end = Formatters.endOfDay(start)
            val sum = saleList.filter { it.sale.timestamp in start..end }.sumOf { it.sale.totalAmount }
            ChartPoint(label = Formatters.formatDayLabel(start), value = sum)
        }

        // Monthly sales (last 6 months including current)
        val monthlyPoints = (5 downTo 0).map { monthsAgo ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.MONTH, -monthsAgo)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            val monthStart = Formatters.startOfDay(cal.timeInMillis)
            val targetMonth = cal.get(Calendar.MONTH)
            val targetYear = cal.get(Calendar.YEAR)
            val sum = saleList.filter { swi ->
                val c = Calendar.getInstance().apply { timeInMillis = swi.sale.timestamp }
                c.get(Calendar.MONTH) == targetMonth && c.get(Calendar.YEAR) == targetYear
            }.sumOf { it.sale.totalAmount }
            ChartPoint(label = Formatters.formatMonthLabel(monthStart), value = sum)
        }

        DashboardMetrics(
            todaySales = todaySalesTotal,
            todayExpenses = todayExpensesTotal,
            todayProfit = todayProfit,
            todaySalesCount = todaysSalesList.size,
            totalStockItems = totalStockUnits,
            totalStockProducts = prodList.size,
            totalStockValueCost = stockValueCost,
            totalStockValueSell = stockValueSell,
            lowStockCount = lowStockCount,
            outstandingDebts = outstandingDebt,
            debtorCount = debtorCount,
            weeklySalesPoints = weeklyPoints,
            monthlySalesPoints = monthlyPoints
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    val reportData: StateFlow<ReportSummaryData> = combine(
        _selectedReportRange,
        _customRangeStart,
        _customRangeEnd,
        sales,
        expenses,
        products,
        customers
    ) { values ->
        val range = values[0] as ReportRange
        val customStart = values[1] as Long
        val customEnd = values[2] as Long
        @Suppress("UNCHECKED_CAST")
        val allSales = values[3] as List<SaleWithItems>
        @Suppress("UNCHECKED_CAST")
        val allExpenses = values[4] as List<ExpenseEntity>
        @Suppress("UNCHECKED_CAST")
        val allProducts = values[5] as List<ProductEntity>
        @Suppress("UNCHECKED_CAST")
        val allCustomers = values[6] as List<CustomerEntity>

        val (start, end, label) = when (range) {
            ReportRange.TODAY -> Triple(Formatters.startOfDay(), Formatters.endOfDay(), "Today")
            ReportRange.WEEK -> Triple(Formatters.daysAgoStart(6), Formatters.endOfDay(), "Last 7 Days")
            ReportRange.MONTH -> Triple(Formatters.startOfMonth(), Formatters.endOfDay(), "This Month")
            ReportRange.LAST_30 -> Triple(Formatters.daysAgoStart(29), Formatters.endOfDay(), "Last 30 Days")
            ReportRange.ALL -> Triple(0L, Long.MAX_VALUE, "All Time")
            ReportRange.CUSTOM -> Triple(
                Formatters.startOfDay(customStart),
                Formatters.endOfDay(customEnd),
                "${Formatters.formatShortDate(customStart)} - ${Formatters.formatShortDate(customEnd)}"
            )
        }

        val filteredSales = allSales.filter { it.sale.timestamp in start..end }
        val filteredExpenses = allExpenses.filter { it.timestamp in start..end }

        val grossSales = filteredSales.sumOf { it.sale.subtotal }
        val discounts = filteredSales.sumOf { it.sale.discountAmount }
        val netSales = filteredSales.sumOf { it.sale.totalAmount }
        val totalCost = filteredSales.sumOf { it.sale.totalCost }
        val grossProfit = netSales - totalCost
        val totalExpenses = filteredExpenses.sumOf { it.amount }
        val netProfit = grossProfit - totalExpenses
        val outstandingDebts = allCustomers.sumOf { it.balance.coerceAtLeast(0.0) }

        val expByCat = filteredExpenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }

        val bestSellers = filteredSales
            .flatMap { it.items }
            .groupBy { it.productName }
            .map { (name, items) ->
                BestSellerEntry(
                    productName = name,
                    quantitySold = items.sumOf { it.quantity },
                    revenue = items.sumOf { it.lineTotal }
                )
            }
            .sortedByDescending { it.quantitySold }

        val lowStock = allProducts
            .filter { it.quantity <= it.lowStockThreshold }
            .sortedBy { it.quantity }

        ReportSummaryData(
            rangeLabel = label,
            grossSales = grossSales,
            totalDiscounts = discounts,
            netSales = netSales,
            totalCost = totalCost,
            grossProfit = grossProfit,
            totalExpenses = totalExpenses,
            netProfit = netProfit,
            outstandingDebts = outstandingDebts,
            transactionCount = filteredSales.size,
            expensesByCategory = expByCat,
            bestSellers = bestSellers,
            lowStockProducts = lowStock,
            salesInRange = filteredSales,
            expensesInRange = filteredExpenses
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        ReportSummaryData(
            rangeLabel = "This Month",
            grossSales = 0.0,
            totalDiscounts = 0.0,
            netSales = 0.0,
            totalCost = 0.0,
            grossProfit = 0.0,
            totalExpenses = 0.0,
            netProfit = 0.0,
            outstandingDebts = 0.0,
            transactionCount = 0,
            expensesByCategory = emptyList(),
            bestSellers = emptyList(),
            lowStockProducts = emptyList(),
            salesInRange = emptyList(),
            expensesInRange = emptyList()
        )
    )

    // region Auth / PIN
    fun verifyPin(pin: String): Boolean {
        val s = settings.value
        return PinSecurity.verifyPin(pin, s.pinSalt, s.pinHash)
    }

    fun unlock() {
        _isUnlocked.value = true
    }

    fun lockApp() {
        if (settings.value.pinEnabled) {
            _isUnlocked.value = false
        }
    }

    fun enablePin(pin: String) {
        viewModelScope.launch {
            settingsRepo.setPin(pin)
            _isUnlocked.value = true
            _message.emit("PIN protection enabled")
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            settingsRepo.disablePin()
            _message.emit("PIN protection disabled")
        }
    }
    // endregion

    // region Products
    fun saveProduct(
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
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveProduct(
                id, name, sku, category, buyingPrice, sellingPrice,
                quantity, lowStockThreshold, unit, imagePath, notes
            )
            _message.emit(if (id == 0L) "Product added" else "Product updated")
        }
    }

    fun adjustStock(productId: Long, delta: Int, type: String, note: String) {
        viewModelScope.launch {
            repository.adjustStock(productId, delta, type, note)
            _message.emit("Stock updated")
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            // Remove from cart if present
            _cart.update { it.copy(items = it.items - product.id) }
            _message.emit("Product deleted")
        }
    }
    // endregion

    // region POS Cart
    fun addToCart(product: ProductEntity) {
        if (product.quantity <= 0) {
            emitMessage("${product.name} is out of stock")
            return
        }
        _cart.update { state ->
            val current = state.items[product.id] ?: 0
            if (current >= product.quantity) {
                emitMessage("Only ${product.quantity} ${product.unit} available")
                return@update state
            }
            state.copy(items = state.items + (product.id to (current + 1)))
        }
    }

    fun decrementCartItem(productId: Long) {
        _cart.update { state ->
            val current = state.items[productId] ?: return@update state
            val updated = if (current <= 1) state.items - productId else state.items + (productId to (current - 1))
            state.copy(items = updated)
        }
    }

    fun setCartQuantity(product: ProductEntity, qty: Int) {
        _cart.update { state ->
            if (qty <= 0) {
                state.copy(items = state.items - product.id)
            } else {
                val clamped = qty.coerceAtMost(product.quantity)
                state.copy(items = state.items + (product.id to clamped))
            }
        }
    }

    fun clearCart() {
        _cart.value = PosCartState()
    }

    fun updateDiscount(value: Double, isPercent: Boolean) {
        _cart.update { it.copy(discountValue = value.coerceAtLeast(0.0), discountIsPercent = isPercent) }
    }

    fun updatePaymentMethod(method: String) {
        _cart.update { it.copy(paymentMethod = method) }
    }

    fun updatePaymentReference(ref: String) {
        _cart.update { it.copy(paymentReference = ref) }
    }

    fun updateSelectedCustomer(customerId: Long?) {
        _cart.update { it.copy(selectedCustomerId = customerId) }
    }

    fun updateAmountPaidInput(value: String) {
        _cart.update { it.copy(amountPaidInput = value) }
    }

    fun updateSaleNote(note: String) {
        _cart.update { it.copy(note = note) }
    }

    fun completeSale(onCompleted: (SaleWithItems) -> Unit) {
        val currentCart = _cart.value
        val productMap = products.value.associateBy { it.id }
        val drafts = currentCart.items.mapNotNull { (pid, qty) ->
            productMap[pid]?.let { CartItemDraft(it, qty) }
        }
        if (drafts.isEmpty()) {
            emitMessage("Add at least one product to complete the sale")
            return
        }
        val subtotal = drafts.sumOf { it.product.sellingPrice * it.quantity }
        val discountAmt = if (currentCart.discountIsPercent) {
            subtotal * (currentCart.discountValue.coerceIn(0.0, 100.0) / 100.0)
        } else {
            currentCart.discountValue.coerceIn(0.0, subtotal)
        }
        val total = (subtotal - discountAmt).coerceAtLeast(0.0)
        val parsedPaid = Formatters.parseDoubleSafe(currentCart.amountPaidInput)
        val effectivePaid = when (currentCart.paymentMethod) {
            "CREDIT" -> parsedPaid ?: 0.0
            else -> parsedPaid ?: total
        }

        if (currentCart.paymentMethod != "CREDIT" && effectivePaid < total - 0.01) {
            emitMessage("Amount paid is less than total. Choose Credit for partial payment.")
            return
        }
        if (currentCart.paymentMethod == "CREDIT" && currentCart.selectedCustomerId == null) {
            emitMessage("Select a customer for a credit sale")
            return
        }

        viewModelScope.launch {
            val result = repository.completeSale(
                cart = drafts,
                discountAmount = discountAmt,
                paymentMethod = currentCart.paymentMethod,
                paymentReference = currentCart.paymentReference,
                amountPaid = effectivePaid,
                customerId = currentCart.selectedCustomerId,
                cashierName = settings.value.ownerName,
                note = currentCart.note
            )
            result.onSuccess { saleWithItems ->
                _latestReceipt.value = saleWithItems
                clearCart()
                _message.emit("Sale completed · ${saleWithItems.sale.receiptNumber}")
                onCompleted(saleWithItems)
            }.onFailure { err ->
                _message.emit(err.message ?: "Failed to complete sale")
            }
        }
    }

    fun showReceipt(saleWithItems: SaleWithItems?) {
        _latestReceipt.value = saleWithItems
    }
    // endregion

    // region Customers & Debts
    fun saveCustomer(
        id: Long = 0,
        name: String,
        phone: String,
        address: String,
        creditLimit: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveCustomer(id, name, phone, address, creditLimit, notes)
            _message.emit(if (id == 0L) "Customer added" else "Customer updated")
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.deleteCustomer(customer)
            _message.emit("Customer deleted")
        }
    }

    fun recordDebtTransaction(
        customerId: Long,
        type: String,
        amount: Double,
        paymentMethod: String,
        note: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            repository.recordDebtTransaction(customerId, type, amount, paymentMethod, note, timestamp)
                .onSuccess {
                    _message.emit(if (type == "DEBT") "Debt recorded" else "Payment recorded")
                }
                .onFailure {
                    _message.emit(it.message ?: "Could not save transaction")
                }
        }
    }
    // endregion

    // region Expenses
    fun saveExpense(
        id: Long = 0,
        category: String,
        description: String,
        amount: Double,
        paymentMethod: String,
        note: String,
        timestamp: Long
    ) {
        viewModelScope.launch {
            repository.saveExpense(id, category, description, amount, paymentMethod, note, timestamp)
            _message.emit(if (id == 0L) "Expense recorded" else "Expense updated")
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
            _message.emit("Expense deleted")
        }
    }
    // endregion

    // region Reports
    fun selectReportRange(range: ReportRange) {
        _selectedReportRange.value = range
    }

    fun setCustomReportRange(startMillis: Long, endMillis: Long) {
        _customRangeStart.value = startMillis
        _customRangeEnd.value = endMillis
        _selectedReportRange.value = ReportRange.CUSTOM
    }

    fun buildCsvBytes(): ByteArray {
        val csv = ExportHelper.buildReportCsv(reportData.value, settings.value)
        return csv.toByteArray(Charsets.UTF_8)
    }

    fun buildPdfBytes(): ByteArray {
        return ExportHelper.buildReportPdfBytes(reportData.value, settings.value)
    }
    // endregion

    // region Settings & Employees
    fun updateBusinessProfile(
        businessName: String,
        ownerName: String,
        phone: String,
        address: String,
        tagline: String
    ) {
        viewModelScope.launch {
            settingsRepo.updateBusinessProfile(businessName, ownerName, phone, address, tagline)
            _message.emit("Business profile saved")
        }
    }

    fun updateLogoPath(path: String?) {
        viewModelScope.launch {
            settingsRepo.updateLogoPath(path)
            _message.emit("Business logo updated")
        }
    }

    fun updateCurrency(code: String) {
        viewModelScope.launch {
            settingsRepo.updateCurrency(code)
            _message.emit("Currency updated to $code")
        }
    }

    fun updateLanguage(code: String) {
        viewModelScope.launch {
            settingsRepo.updateLanguage(code)
            _message.emit(if (code == "ny") "Chichewa selected" else "English selected")
        }
    }

    fun updateTheme(mode: String) {
        viewModelScope.launch {
            settingsRepo.updateTheme(mode)
        }
    }

    fun updateReceiptSettings(header: String, footer: String, showLogo: Boolean, showPhone: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateReceiptSettings(header, footer, showLogo, showPhone)
            _message.emit("Receipt layout saved")
        }
    }

    fun addEmployee(name: String, role: String, phone: String, optionalPin: String) {
        viewModelScope.launch {
            repository.addEmployee(name, role, phone, optionalPin)
            _message.emit("Staff profile added")
        }
    }

    fun toggleEmployeeActive(employee: EmployeeEntity) {
        viewModelScope.launch {
            repository.toggleEmployeeActive(employee)
        }
    }

    fun deleteEmployee(employee: EmployeeEntity) {
        viewModelScope.launch {
            repository.deleteEmployee(employee)
            _message.emit("Staff profile removed")
        }
    }

    fun dismissOnboarding() {
        viewModelScope.launch { settingsRepo.dismissOnboarding() }
    }
    // endregion

    // region Backup & Restore
    suspend fun createBackupJsonBytes(): ByteArray {
        val json = repository.exportBackupJson(
            businessName = settings.value.businessName,
            currencyCode = settings.value.currencyCode
        )
        settingsRepo.markBackupCompleted()
        return json.toByteArray(Charsets.UTF_8)
    }

    fun restoreBackupJson(jsonString: String) {
        viewModelScope.launch {
            repository.restoreFromBackupJson(jsonString)
                .onSuccess { summary ->
                    _message.emit(summary)
                }
                .onFailure { err ->
                    _message.emit(err.message ?: "Restore failed. Existing local data kept safe.")
                }
        }
    }
    // endregion

    fun emitMessage(text: String) {
        viewModelScope.launch { _message.emit(text) }
    }
}
