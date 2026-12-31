package com.example.ui.state

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BizMasterApp
import com.example.data.local.CustomerEntity
import com.example.data.local.DebtTransactionEntity
import com.example.data.local.EmployeeEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PrintJobEntity
import com.example.data.local.ProductEntity
import com.example.data.local.SaleWithItems
import com.example.data.local.SavedPrinterEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.TaxAuditLogEntity
import com.example.data.local.TaxCategoryEntity
import com.example.data.preferences.BusinessSettings
import com.example.data.repository.CartItemDraft
import com.example.data.tax.CountryProfile
import com.example.data.tax.TaxBreakdownLine
import com.example.data.tax.TaxCalculator
import com.example.data.tax.TaxableLineInput
import com.example.ui.components.ChartPoint
import com.example.util.BestSellerEntry
import com.example.util.ExportHelper
import com.example.util.Formatters
import com.example.util.PinSecurity
import com.example.util.ReceiptPrinterManager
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
import java.util.UUID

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
    val items: Map<Long, Int> = emptyMap(),
    val discountValue: Double = 0.0,
    val discountIsPercent: Boolean = false,
    val paymentMethod: String = "CASH",
    val paymentReference: String = "",
    val selectedCustomerId: Long? = null,
    val amountPaidInput: String = "",
    val note: String = "",
    val pendingIdempotencyKey: String = UUID.randomUUID().toString()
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

    val taxCategories: StateFlow<List<TaxCategoryEntity>> = repository.taxCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val taxAuditLogs: StateFlow<List<TaxAuditLogEntity>> = repository.taxAuditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val savedPrinters: StateFlow<List<SavedPrinterEntity>> = repository.savedPrinters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val printJobs: StateFlow<List<PrintJobEntity>> = repository.printJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    private val _lastPrintError = MutableStateFlow<String?>(null)
    val lastPrintError: StateFlow<String?> = _lastPrintError.asStateFlow()

    private val _message = MutableSharedFlow<String>()
    val message: SharedFlow<String> = _message.asSharedFlow()

    val dashboard: StateFlow<DashboardMetrics> = combine(
        products, sales, expenses, customers
    ) { prodList, saleList, expList, custList ->
        val todayStart = Formatters.startOfDay()
        val todayEnd = Formatters.endOfDay()

        val todaysSalesList = saleList.filter { it.sale.timestamp in todayStart..todayEnd }
        val todaySalesTotal = todaysSalesList.sumOf { it.sale.totalAmount }
        val todayCostTotal = todaysSalesList.sumOf { it.sale.totalCost }
        val todayExpensesTotal = expList.filter { it.timestamp in todayStart..todayEnd }.sumOf { it.amount }
        val todayProfit = (todaySalesTotal - todayCostTotal) - todayExpensesTotal

        val weeklyPoints = (6 downTo 0).map { daysAgo ->
            val start = Formatters.daysAgoStart(daysAgo)
            val end = Formatters.endOfDay(start)
            val sum = saleList.filter { it.sale.timestamp in start..end }.sumOf { it.sale.totalAmount }
            ChartPoint(label = Formatters.formatDayLabel(start), value = sum)
        }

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
            totalStockItems = prodList.sumOf { it.quantity },
            totalStockProducts = prodList.size,
            totalStockValueCost = prodList.sumOf { it.buyingPrice * it.quantity },
            totalStockValueSell = prodList.sumOf { it.sellingPrice * it.quantity },
            lowStockCount = prodList.count { it.quantity <= it.lowStockThreshold },
            outstandingDebts = custList.sumOf { it.balance.coerceAtLeast(0.0) },
            debtorCount = custList.count { it.balance > 0.004 },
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
        val totalTaxable = filteredSales.sumOf { it.sale.taxableAmount }
        val totalTax = filteredSales.sumOf { it.sale.taxAmount }
        val aggregatedTaxBreakdown = filteredSales
            .flatMap { TaxCalculator.breakdownFromJson(it.sale.taxBreakdownJson) }
            .groupBy { it.categoryName to it.ratePercent }
            .map { (key, list) ->
                TaxBreakdownLine(
                    categoryName = key.first,
                    ratePercent = key.second,
                    taxableAmount = list.sumOf { it.taxableAmount },
                    taxAmount = list.sumOf { it.taxAmount }
                )
            }
            .sortedByDescending { it.ratePercent }

        val totalCost = filteredSales.sumOf { it.sale.totalCost }
        val grossProfit = (netSales - totalTax) - totalCost
        val totalExpenses = filteredExpenses.sumOf { it.amount }
        val netProfit = grossProfit - totalExpenses
        val outstandingDebts = allCustomers.sumOf { it.balance.coerceAtLeast(0.0) }

        val expByCat = filteredExpenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries.sortedByDescending { it.value }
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

        val lowStock = allProducts.filter { it.quantity <= it.lowStockThreshold }.sortedBy { it.quantity }

        ReportSummaryData(
            rangeLabel = label,
            grossSales = grossSales,
            totalDiscounts = discounts,
            netSales = netSales,
            totalTaxableAmount = totalTaxable,
            totalTaxCollected = totalTax,
            taxBreakdown = aggregatedTaxBreakdown,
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
            rangeLabel = "This Month", grossSales = 0.0, totalDiscounts = 0.0, netSales = 0.0,
            totalCost = 0.0, grossProfit = 0.0, totalExpenses = 0.0, netProfit = 0.0,
            outstandingDebts = 0.0, transactionCount = 0, expensesByCategory = emptyList(),
            bestSellers = emptyList(), lowStockProducts = emptyList(),
            salesInRange = emptyList(), expensesInRange = emptyList()
        )
    )

    // region Auth / PIN
    fun verifyPin(pin: String): Boolean {
        val s = settings.value
        return PinSecurity.verifyPin(pin, s.pinSalt, s.pinHash)
    }
    fun unlock() { _isUnlocked.value = true }
    fun lockApp() { if (settings.value.pinEnabled) _isUnlocked.value = false }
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
        notes: String,
        taxCategoryId: Long? = null
    ) {
        viewModelScope.launch {
            repository.saveProduct(
                id, name, sku, category, buyingPrice, sellingPrice,
                quantity, lowStockThreshold, unit, imagePath, notes, taxCategoryId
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
            _cart.update { it.copy(items = it.items - product.id) }
            _message.emit("Product deleted")
        }
    }
    // endregion

    // region Country & Tax Management
    fun applyCountryProfile(profile: CountryProfile) {
        viewModelScope.launch {
            settingsRepo.applyCountryProfile(profile)
            repository.ensureCountryTaxCategories(profile)
            _message.emit("Configured for ${profile.name} (${profile.currencyCode})")
        }
    }

    fun updateTaxSettings(
        taxEnabled: Boolean,
        taxInclusive: Boolean,
        taxSystem: String,
        taxId: String,
        taxIdLabel: String,
        invoiceTitle: String
    ) {
        viewModelScope.launch {
            settingsRepo.updateTaxSettings(taxEnabled, taxInclusive, taxSystem, taxId, taxIdLabel, invoiceTitle)
            _message.emit("Tax settings saved")
        }
    }

    fun updateDateAndNumberFormat(datePattern: String, numberStyle: String) {
        viewModelScope.launch {
            settingsRepo.updateNumberAndDateFormat(datePattern, numberStyle)
            _message.emit("Format updated")
        }
    }

    fun saveTaxCategory(
        id: Long = 0,
        countryCode: String,
        name: String,
        taxType: String,
        ratePercent: Double,
        isDefault: Boolean,
        effectiveFrom: Long,
        reason: String
    ) {
        viewModelScope.launch {
            repository.saveTaxCategory(
                id = id,
                countryCode = countryCode,
                name = name,
                taxType = taxType,
                ratePercent = ratePercent,
                isDefault = isDefault,
                effectiveFrom = effectiveFrom,
                changedBy = settings.value.ownerName,
                reason = reason
            )
            _message.emit("Tax category saved & logged")
        }
    }

    fun deleteTaxCategory(category: TaxCategoryEntity) {
        viewModelScope.launch {
            repository.deleteTaxCategory(category)
            _message.emit("Tax category deleted")
        }
    }
    // endregion

    // region Printers & Direct Printing
    fun savePrinter(name: String, type: String, address: String, paperWidthMm: Int, setAsDefault: Boolean) {
        viewModelScope.launch {
            repository.savePrinter(
                SavedPrinterEntity(
                    name = name,
                    connectionType = type,
                    address = address,
                    paperWidthMm = paperWidthMm,
                    isDefault = setAsDefault,
                    lastConnectedAt = System.currentTimeMillis()
                )
            )
            _message.emit("Printer saved: $name")
        }
    }

    fun setDefaultPrinter(printerId: Long) {
        viewModelScope.launch {
            repository.setDefaultPrinter(printerId)
            _message.emit("Default printer updated")
        }
    }

    fun deletePrinter(printer: SavedPrinterEntity) {
        viewModelScope.launch {
            repository.deletePrinter(printer)
            _message.emit("Printer removed")
        }
    }

    fun updatePaperWidth(mm: Int) {
        viewModelScope.launch {
            settingsRepo.updatePaperWidth(mm)
        }
    }

    fun clearPrintError() {
        _lastPrintError.value = null
    }

    fun printReceipt(
        context: Context,
        saleWithItems: SaleWithItems,
        isReprint: Boolean = false
    ) {
        viewModelScope.launch {
            _lastPrintError.value = null
            val currentSettings = settings.value
            val defaultPrinter = savedPrinters.value.firstOrNull { it.isDefault }
                ?: savedPrinters.value.firstOrNull()
            val paperMm = defaultPrinter?.paperWidthMm ?: currentSettings.defaultPaperWidthMm
            val receiptText = ExportHelper.buildReceiptText(saleWithItems, currentSettings, paperMm)
            val pdfBytes = ExportHelper.buildReceiptPdfBytes(saleWithItems, currentSettings, paperMm)

            if (isReprint) {
                repository.incrementReprintCount(saleWithItems.sale.id)
                _latestReceipt.value = saleWithItems.copy(
                    sale = saleWithItems.sale.copy(reprintCount = saleWithItems.sale.reprintCount + 1)
                )
            }

            val result = if (defaultPrinter != null) {
                ReceiptPrinterManager.printToSavedPrinter(
                    context = context,
                    printer = defaultPrinter,
                    receiptText = receiptText,
                    pdfBytes = pdfBytes,
                    jobName = saleWithItems.sale.receiptNumber
                )
            } else {
                // Always fall back seamlessly to Android native PrintManager
                ReceiptPrinterManager.printViaAndroidPrintManager(
                    context = context,
                    jobName = saleWithItems.sale.receiptNumber,
                    pdfBytes = pdfBytes,
                    paperWidthMm = paperMm
                )
            }

            val printerLabel = defaultPrinter?.name ?: "Android System Print"
            result.onSuccess {
                repository.logPrintJob(
                    saleId = saleWithItems.sale.id,
                    receiptNumber = saleWithItems.sale.receiptNumber,
                    printerName = printerLabel,
                    paperWidthMm = paperMm,
                    status = "PRINTED"
                )
                _message.emit(if (isReprint) "Reprint sent to $printerLabel" else "Sent to $printerLabel")
            }.onFailure { err ->
                val msg = err.message ?: "Printer disconnected. Check connection and retry."
                _lastPrintError.value = msg
                repository.logPrintJob(
                    saleId = saleWithItems.sale.id,
                    receiptNumber = saleWithItems.sale.receiptNumber,
                    printerName = printerLabel,
                    paperWidthMm = paperMm,
                    status = "FAILED",
                    errorMessage = msg
                )
                _message.emit(msg)
            }
        }
    }

    fun testPrint(context: Context, printer: SavedPrinterEntity) {
        viewModelScope.launch {
            val s = settings.value
            val sampleText = buildString {
                val cols = if (printer.paperWidthMm == 80) 48 else 32
                appendLine(s.businessName.uppercase())
                appendLine(s.countryName)
                appendLine("-".repeat(cols))
                appendLine("TEST PRINT SUCCESSFUL")
                appendLine("Printer: ${printer.name}")
                appendLine("Paper: ${printer.paperWidthMm}mm")
                appendLine("Date: ${Formatters.formatDateTime(System.currentTimeMillis(), s.dateFormatPattern)}")
                appendLine("-".repeat(cols))
            }
            val result = when (printer.connectionType) {
                "BLUETOOTH" -> ReceiptPrinterManager.printViaBluetooth(context, printer.address, sampleText)
                "WIFI" -> ReceiptPrinterManager.printViaWifi(printer.address, sampleText)
                else -> {
                    val dummyBytes = ExportHelper.buildReportPdfBytes(reportData.value, s)
                    ReceiptPrinterManager.printViaAndroidPrintManager(context, "TestPrint", dummyBytes, printer.paperWidthMm)
                }
            }
            result.onSuccess {
                _message.emit("Test print sent to ${printer.name}")
            }.onFailure { err ->
                _message.emit(err.message ?: "Printer disconnected. Check power/pairing and retry.")
            }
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

    fun clearCart() { _cart.value = PosCartState() }
    fun updateDiscount(value: Double, isPercent: Boolean) { _cart.update { it.copy(discountValue = value.coerceAtLeast(0.0), discountIsPercent = isPercent) } }
    fun updatePaymentMethod(method: String) { _cart.update { it.copy(paymentMethod = method) } }
    fun updatePaymentReference(ref: String) { _cart.update { it.copy(paymentReference = ref) } }
    fun updateSelectedCustomer(customerId: Long?) { _cart.update { it.copy(selectedCustomerId = customerId) } }
    fun updateAmountPaidInput(value: String) { _cart.update { it.copy(amountPaidInput = value) } }
    fun updateSaleNote(note: String) { _cart.update { it.copy(note = note) } }

    fun completeSale(onCompleted: (SaleWithItems) -> Unit) {
        val currentCart = _cart.value
        val s = settings.value
        val productMap = products.value.associateBy { it.id }
        val drafts = currentCart.items.mapNotNull { (pid, qty) ->
            productMap[pid]?.let { CartItemDraft(it, qty) }
        }
        if (drafts.isEmpty()) {
            emitMessage("Add at least one product to complete the sale")
            return
        }

        val allTaxCats = taxCategories.value
        val countryCats = allTaxCats.filter { it.countryCode == s.countryCode }
        val defaultCat = countryCats.firstOrNull { it.isDefault } ?: countryCats.firstOrNull()
        val catMap = allTaxCats.associateBy { it.id }

        val rawSubtotal = drafts.sumOf { it.product.sellingPrice * it.quantity }
        val discountAmt = if (currentCart.discountIsPercent) {
            rawSubtotal * (currentCart.discountValue.coerceIn(0.0, 100.0) / 100.0)
        } else {
            currentCart.discountValue.coerceIn(0.0, rawSubtotal)
        }
        val previewTax = TaxCalculator.calculate(
            lines = drafts.map {
                val cat = it.product.taxCategoryId?.let { id -> catMap[id] } ?: defaultCat
                TaxableLineInput(it.product.id, it.product.sellingPrice * it.quantity, cat?.name ?: "", if (s.taxEnabled) (cat?.ratePercent ?: 0.0) else 0.0)
            },
            discountAmount = discountAmt,
            taxEnabled = s.taxEnabled,
            taxInclusive = s.taxInclusive
        )
        val total = previewTax.grandTotal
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
                cashierName = s.ownerName,
                note = currentCart.note,
                countryCode = s.countryCode,
                taxType = s.taxSystem,
                taxEnabled = s.taxEnabled,
                taxInclusive = s.taxInclusive,
                taxCategories = allTaxCats,
                idempotencyKey = currentCart.pendingIdempotencyKey
            )
            result.onSuccess { saleWithItems ->
                _lastPrintError.value = null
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
        _lastPrintError.value = null
        _latestReceipt.value = saleWithItems
    }
    // endregion

    // region Customers & Debts
    fun saveCustomer(id: Long = 0, name: String, phone: String, address: String, creditLimit: Double, notes: String) {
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
    fun recordDebtTransaction(customerId: Long, type: String, amount: Double, paymentMethod: String, note: String, timestamp: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            repository.recordDebtTransaction(customerId, type, amount, paymentMethod, note, timestamp)
                .onSuccess { _message.emit(if (type == "DEBT") "Debt recorded" else "Payment recorded") }
                .onFailure { _message.emit(it.message ?: "Could not save transaction") }
        }
    }
    // endregion

    // region Expenses
    fun saveExpense(id: Long = 0, category: String, description: String, amount: Double, paymentMethod: String, note: String, timestamp: Long) {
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
    fun selectReportRange(range: ReportRange) { _selectedReportRange.value = range }
    fun setCustomReportRange(startMillis: Long, endMillis: Long) {
        _customRangeStart.value = startMillis
        _customRangeEnd.value = endMillis
        _selectedReportRange.value = ReportRange.CUSTOM
    }
    fun buildCsvBytes(): ByteArray = ExportHelper.buildReportCsv(reportData.value, settings.value).toByteArray(Charsets.UTF_8)
    fun buildPdfBytes(): ByteArray = ExportHelper.buildReportPdfBytes(reportData.value, settings.value)
    // endregion

    // region Settings & Employees
    fun updateBusinessProfile(businessName: String, ownerName: String, phone: String, address: String, tagline: String) {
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
            _message.emit("Language updated")
        }
    }
    fun updateTheme(mode: String) {
        viewModelScope.launch { settingsRepo.updateTheme(mode) }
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
        val json = repository.exportBackupJson(settings.value.businessName, settings.value.currencyCode)
        settingsRepo.markBackupCompleted()
        return json.toByteArray(Charsets.UTF_8)
    }
    fun restoreBackupJson(jsonString: String) {
        viewModelScope.launch {
            repository.restoreFromBackupJson(jsonString)
                .onSuccess { _message.emit(it) }
                .onFailure { _message.emit(it.message ?: "Restore failed. Existing local data kept safe.") }
        }
    }
    // endregion

    fun emitMessage(text: String) {
        viewModelScope.launch { _message.emit(text) }
    }
}
