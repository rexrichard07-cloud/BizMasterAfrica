package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.PinLockOverlay
import com.example.ui.i18n.Strings
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.LanguageSettingsScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PrinterSettingsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StockScreen
import com.example.ui.screens.TaxSettingsScreen
import com.example.ui.state.BizMasterViewModel
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NavyPrimary

enum class MainTab(val route: String) {
    HOME("home"),
    STOCK("stock"),
    SALES("sales"),
    REPORTS("reports"),
    MORE("more")
}

enum class MoreSubScreen {
    HUB,
    CUSTOMERS,
    EXPENSES,
    SETTINGS,
    LANGUAGES,
    TAX_SETTINGS,
    PRINTER_SETTINGS
}

@Composable
fun BizMasterRoot(viewModel: BizMasterViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboard.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val movements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val debtTxs by viewModel.debtTransactions.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val latestReceipt by viewModel.latestReceipt.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val syncOutbox by viewModel.syncOutbox.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val reportData by viewModel.reportData.collectAsStateWithLifecycle()
    val selectedReportRange by viewModel.selectedReportRange.collectAsStateWithLifecycle()
    val taxCategories by viewModel.taxCategories.collectAsStateWithLifecycle()
    val taxAuditLogs by viewModel.taxAuditLogs.collectAsStateWithLifecycle()
    val savedPrinters by viewModel.savedPrinters.collectAsStateWithLifecycle()
    val printJobs by viewModel.printJobs.collectAsStateWithLifecycle()
    val lastPrintError by viewModel.lastPrintError.collectAsStateWithLifecycle()

    val strings = remember(settings.languageCode) { Strings.forLanguage(settings.languageCode) }
    val layoutDirection = remember(settings.languageCode) {
        if (Strings.isRtl(settings.languageCode)) LayoutDirection.Rtl else LayoutDirection.Ltr
    }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.message.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Security PIN lock gate when PIN protection is enabled
    if (settings.pinEnabled && !isUnlocked) {
        PinLockOverlay(
            businessName = settings.businessName,
            onVerifyPin = { viewModel.verifyPin(it) },
            onUnlocked = { viewModel.unlock() }
        )
        return
    }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var moreSubScreen by remember { mutableStateOf(MoreSubScreen.HUB) }

    // One-shot navigation shortcut flags
    var openAddProductFlag by remember { mutableStateOf(false) }
    var filterLowStockFlag by remember { mutableStateOf(false) }
    var openAddCustomerFlag by remember { mutableStateOf(false) }
    var openAddExpenseFlag by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                windowInsets = WindowInsets.navigationBars
            ) {
                NavigationBarItem(
                    selected = currentTab == MainTab.HOME,
                    onClick = { currentTab = MainTab.HOME },
                    icon = {
                        Icon(
                            if (currentTab == MainTab.HOME) Icons.Filled.Home else Icons.Outlined.Home,
                            contentDescription = strings.navHome
                        )
                    },
                    label = { Text(strings.navHome, maxLines = 1) },
                    colors = navItemColors(),
                    modifier = Modifier.testTag("nav_home")
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.STOCK,
                    onClick = { currentTab = MainTab.STOCK },
                    icon = {
                        Icon(
                            if (currentTab == MainTab.STOCK) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2,
                            contentDescription = strings.navStock
                        )
                    },
                    label = { Text(strings.navStock, maxLines = 1) },
                    colors = navItemColors(),
                    modifier = Modifier.testTag("nav_stock")
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.SALES,
                    onClick = { currentTab = MainTab.SALES },
                    icon = {
                        Icon(
                            if (currentTab == MainTab.SALES) Icons.Filled.PointOfSale else Icons.Outlined.PointOfSale,
                            contentDescription = strings.navSales
                        )
                    },
                    label = { Text(strings.navSales, maxLines = 1) },
                    colors = navItemColors(),
                    modifier = Modifier.testTag("nav_sales")
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.REPORTS,
                    onClick = { currentTab = MainTab.REPORTS },
                    icon = {
                        Icon(
                            if (currentTab == MainTab.REPORTS) Icons.Filled.Assessment else Icons.Outlined.Assessment,
                            contentDescription = strings.navReports
                        )
                    },
                    label = { Text(strings.navReports, maxLines = 1) },
                    colors = navItemColors(),
                    modifier = Modifier.testTag("nav_reports")
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.MORE,
                    onClick = {
                        currentTab = MainTab.MORE
                        moreSubScreen = MoreSubScreen.HUB
                    },
                    icon = {
                        Icon(
                            if (currentTab == MainTab.MORE) Icons.Filled.MoreHoriz else Icons.Outlined.MoreHoriz,
                            contentDescription = strings.navMore
                        )
                    },
                    label = { Text(strings.navMore, maxLines = 1) },
                    colors = navItemColors(),
                    modifier = Modifier.testTag("nav_more")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (currentTab) {
                MainTab.HOME -> DashboardScreen(
                    settings = settings,
                    strings = strings,
                    metrics = dashboard,
                    isOnline = isOnline,
                    pendingSyncCount = pendingSyncCount,
                    onNewSale = { currentTab = MainTab.SALES },
                    onAddProduct = {
                        openAddProductFlag = true
                        currentTab = MainTab.STOCK
                    },
                    onRecordExpense = {
                        openAddExpenseFlag = true
                        moreSubScreen = MoreSubScreen.EXPENSES
                        currentTab = MainTab.MORE
                    },
                    onAddCustomer = {
                        openAddCustomerFlag = true
                        moreSubScreen = MoreSubScreen.CUSTOMERS
                        currentTab = MainTab.MORE
                    },
                    onViewReports = { currentTab = MainTab.REPORTS },
                    onOpenLowStock = {
                        filterLowStockFlag = true
                        currentTab = MainTab.STOCK
                    },
                    onOpenDebts = {
                        moreSubScreen = MoreSubScreen.CUSTOMERS
                        currentTab = MainTab.MORE
                    },
                    onOpenSettings = {
                        moreSubScreen = MoreSubScreen.SETTINGS
                        currentTab = MainTab.MORE
                    },
                    onLockApp = { viewModel.lockApp() }
                )

                MainTab.STOCK -> StockScreen(
                    products = products,
                    movements = movements,
                    currencyCode = settings.currencyCode,
                    strings = strings,
                    taxCategories = taxCategories,
                    countryCode = settings.countryCode,
                    openAddOnLaunch = openAddProductFlag,
                    filterLowStockOnLaunch = filterLowStockFlag,
                    onConsumeLaunchFlags = {
                        openAddProductFlag = false
                        filterLowStockFlag = false
                    },
                    onSaveProduct = { id, name, sku, cat, buy, sell, qty, low, unit, img, notes, taxCatId ->
                        viewModel.saveProduct(id, name, sku, cat, buy, sell, qty, low, unit, img, notes, taxCatId)
                    },
                    onAdjustStock = { pid, delta, type, note ->
                        viewModel.adjustStock(pid, delta, type, note)
                    },
                    onDeleteProduct = { viewModel.deleteProduct(it) }
                )

                MainTab.SALES -> SalesScreen(
                    products = products,
                    customers = customers,
                    sales = sales,
                    cart = cart,
                    latestReceipt = latestReceipt,
                    settings = settings,
                    strings = strings,
                    taxCategories = taxCategories,
                    lastPrintError = lastPrintError,
                    onAddToCart = { viewModel.addToCart(it) },
                    onDecrementCart = { viewModel.decrementCartItem(it) },
                    onClearCart = { viewModel.clearCart() },
                    onUpdateDiscount = { v, pct -> viewModel.updateDiscount(v, pct) },
                    onUpdatePaymentMethod = { viewModel.updatePaymentMethod(it) },
                    onUpdatePaymentReference = { viewModel.updatePaymentReference(it) },
                    onSelectCustomer = { viewModel.updateSelectedCustomer(it) },
                    onUpdateAmountPaid = { viewModel.updateAmountPaidInput(it) },
                    onUpdateNote = { viewModel.updateSaleNote(it) },
                    onCompleteSale = { viewModel.completeSale {} },
                    onShowReceipt = { viewModel.showReceipt(it) },
                    onPrintReceipt = { receipt, isReprint -> viewModel.printReceipt(context, receipt, isReprint) },
                    onClearPrintError = { viewModel.clearPrintError() },
                    onNotify = { viewModel.emitMessage(it) },
                    onGoToStock = { currentTab = MainTab.STOCK }
                )

                MainTab.REPORTS -> ReportsScreen(
                    report = reportData,
                    selectedRange = selectedReportRange,
                    currencyCode = settings.currencyCode,
                    strings = strings,
                    settings = settings,
                    onSelectRange = { viewModel.selectReportRange(it) },
                    onSetCustomRange = { s, e -> viewModel.setCustomReportRange(s, e) },
                    onBuildPdfBytes = { viewModel.buildPdfBytes() },
                    onBuildCsvBytes = { viewModel.buildCsvBytes() },
                    onNotify = { viewModel.emitMessage(it) }
                )

                MainTab.MORE -> when (moreSubScreen) {
                    MoreSubScreen.HUB -> MoreScreen(
                        settings = settings,
                        strings = strings,
                        isOnline = isOnline,
                        customerCount = customers.size,
                        outstandingDebtTotal = dashboard.outstandingDebts,
                        expenseCount = expenses.size,
                        pendingSyncCount = pendingSyncCount,
                        syncOutbox = syncOutbox,
                        onOpenCustomers = { moreSubScreen = MoreSubScreen.CUSTOMERS },
                        onOpenExpenses = { moreSubScreen = MoreSubScreen.EXPENSES },
                        onOpenSettings = { moreSubScreen = MoreSubScreen.SETTINGS },
                        onLockApp = { viewModel.lockApp() }
                    )

                    MoreSubScreen.CUSTOMERS -> CustomersScreen(
                        customers = customers,
                        debtTransactions = debtTxs,
                        settings = settings,
                        strings = strings,
                        openAddOnLaunch = openAddCustomerFlag,
                        onConsumeLaunchFlag = { openAddCustomerFlag = false },
                        onBack = { moreSubScreen = MoreSubScreen.HUB },
                        onSaveCustomer = { id, name, phone, addr, limit, notes ->
                            viewModel.saveCustomer(id, name, phone, addr, limit, notes)
                        },
                        onDeleteCustomer = { viewModel.deleteCustomer(it) },
                        onRecordDebtTx = { cid, type, amt, method, note ->
                            viewModel.recordDebtTransaction(cid, type, amt, method, note)
                        }
                    )

                    MoreSubScreen.EXPENSES -> ExpensesScreen(
                        expenses = expenses,
                        currencyCode = settings.currencyCode,
                        strings = strings,
                        openAddOnLaunch = openAddExpenseFlag,
                        onConsumeLaunchFlag = { openAddExpenseFlag = false },
                        onBack = { moreSubScreen = MoreSubScreen.HUB },
                        onSaveExpense = { id, cat, desc, amt, method, note, ts ->
                            viewModel.saveExpense(id, cat, desc, amt, method, note, ts)
                        },
                        onDeleteExpense = { viewModel.deleteExpense(it) }
                    )

                    MoreSubScreen.SETTINGS -> SettingsScreen(
                        settings = settings,
                        strings = strings,
                        employees = employees,
                        onBack = { moreSubScreen = MoreSubScreen.HUB },
                        onUpdateProfile = { b, o, p, a, t -> viewModel.updateBusinessProfile(b, o, p, a, t) },
                        onUpdateLogo = { viewModel.updateLogoPath(it) },
                        onUpdateCurrency = { viewModel.updateCurrency(it) },
                        onUpdateLanguage = { viewModel.updateLanguage(it) },
                        onUpdateTheme = { viewModel.updateTheme(it) },
                        onUpdateReceipt = { h, f, l, p -> viewModel.updateReceiptSettings(h, f, l, p) },
                        onEnablePin = { viewModel.enablePin(it) },
                        onDisablePin = { viewModel.disablePin() },
                        onAddEmployee = { n, r, p, pin -> viewModel.addEmployee(n, r, p, pin) },
                        onDeleteEmployee = { viewModel.deleteEmployee(it) },
                        onCreateBackupBytes = { viewModel.createBackupJsonBytes() },
                        onRestoreBackupJson = { viewModel.restoreBackupJson(it) },
                        onOpenLanguageSettings = { moreSubScreen = MoreSubScreen.LANGUAGES },
                        onOpenTaxSettings = { moreSubScreen = MoreSubScreen.TAX_SETTINGS },
                        onOpenPrinterSettings = { moreSubScreen = MoreSubScreen.PRINTER_SETTINGS },
                        onNotify = { viewModel.emitMessage(it) }
                    )

                    MoreSubScreen.LANGUAGES -> LanguageSettingsScreen(
                        selectedLanguageCode = settings.languageCode,
                        strings = strings,
                        onSelectLanguage = { viewModel.updateLanguage(it) },
                        onBack = { moreSubScreen = MoreSubScreen.SETTINGS }
                    )

                    MoreSubScreen.TAX_SETTINGS -> TaxSettingsScreen(
                        settings = settings,
                        strings = strings,
                        taxCategories = taxCategories,
                        taxAuditLogs = taxAuditLogs,
                        onBack = { moreSubScreen = MoreSubScreen.SETTINGS },
                        onApplyCountry = { viewModel.applyCountryProfile(it) },
                        onUpdateTaxSettings = { enabled, incl, sys, id, label, title ->
                            viewModel.updateTaxSettings(enabled, incl, sys, id, label, title)
                        },
                        onUpdateDateAndNumberFormat = { dateFmt, numStyle ->
                            viewModel.updateDateAndNumberFormat(dateFmt, numStyle)
                        },
                        onSaveTaxCategory = { id, cc, name, type, rate, isDef, eff, reason ->
                            viewModel.saveTaxCategory(id, cc, name, type, rate, isDef, eff, reason)
                        },
                        onDeleteTaxCategory = { viewModel.deleteTaxCategory(it) },
                        onVerifyAdminPin = { viewModel.verifyPin(it) },
                        onNotify = { viewModel.emitMessage(it) }
                    )

                    MoreSubScreen.PRINTER_SETTINGS -> PrinterSettingsScreen(
                        settings = settings,
                        strings = strings,
                        savedPrinters = savedPrinters,
                        printJobs = printJobs,
                        onBack = { moreSubScreen = MoreSubScreen.SETTINGS },
                        onUpdatePaperWidth = { viewModel.updatePaperWidth(it) },
                        onSavePrinter = { name, type, addr, mm, isDef ->
                            viewModel.savePrinter(name, type, addr, mm, isDef)
                        },
                        onSetDefaultPrinter = { viewModel.setDefaultPrinter(it) },
                        onDeletePrinter = { viewModel.deletePrinter(it) },
                        onTestPrint = { viewModel.testPrint(context, it) },
                        onNotify = { viewModel.emitMessage(it) }
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = EmeraldPrimary,
    selectedTextColor = NavyPrimary,
    indicatorColor = EmeraldContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)
