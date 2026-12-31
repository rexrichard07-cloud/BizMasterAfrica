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
import com.example.ui.screens.BranchesScreen
import com.example.ui.screens.CloudAccountScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceManagementScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.LanguageSettingsScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PrinterSettingsScreen
import com.example.ui.screens.RemoteMonitorScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StockScreen
import com.example.ui.screens.TaxSettingsScreen
import com.example.ui.screens.TeamAndRolesScreen
import com.example.ui.state.BizMasterViewModel
import com.example.ui.state.CloudViewModel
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
    PRINTER_SETTINGS,
    CLOUD_ACCOUNT,
    TEAM_ROLES,
    BRANCHES,
    DEVICES,
    REMOTE_MONITOR
}

@Composable
fun BizMasterRoot(
    viewModel: BizMasterViewModel,
    cloudViewModel: CloudViewModel
) {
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

    // Cloud & multi-user state
    val cloudUser by cloudViewModel.cloudUser.collectAsStateWithLifecycle()
    val authBusy by cloudViewModel.authBusy.collectAsStateWithLifecycle()
    val syncBusy by cloudViewModel.syncBusy.collectAsStateWithLifecycle()
    val syncStatus by cloudViewModel.syncStatus.collectAsStateWithLifecycle()
    val lastSyncError by cloudViewModel.lastSyncError.collectAsStateWithLifecycle()
    val myBusinesses by cloudViewModel.myBusinesses.collectAsStateWithLifecycle()
    val activeRole by cloudViewModel.activeRole.collectAsStateWithLifecycle()
    val cloudMembers by cloudViewModel.cloudMembers.collectAsStateWithLifecycle()
    val cloudInvites by cloudViewModel.cloudInvites.collectAsStateWithLifecycle()
    val cloudBranches by cloudViewModel.cloudBranches.collectAsStateWithLifecycle()
    val cloudDevices by cloudViewModel.cloudDevices.collectAsStateWithLifecycle()
    val remoteMonitor by cloudViewModel.remoteMonitor.collectAsStateWithLifecycle()
    val lastInviteCode by cloudViewModel.lastInviteCode.collectAsStateWithLifecycle()

    val strings = remember(settings.languageCode) { Strings.forLanguage(settings.languageCode) }
    val layoutDirection = remember(settings.languageCode) {
        if (Strings.isRtl(settings.languageCode)) LayoutDirection.Rtl else LayoutDirection.Ltr
    }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        cloudViewModel.attemptAutoSignIn(context)
    }

    LaunchedEffect(Unit) {
        viewModel.message.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        cloudViewModel.message.collect { msg ->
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
                    onNewSale = {
                        if (activeRole.canSell) {
                            currentTab = MainTab.SALES
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot process sales.")
                        }
                    },
                    onAddProduct = {
                        if (activeRole.canManageStock) {
                            openAddProductFlag = true
                            currentTab = MainTab.STOCK
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot add stock.")
                        }
                    },
                    onRecordExpense = {
                        if (activeRole.canManageExpenses) {
                            openAddExpenseFlag = true
                            moreSubScreen = MoreSubScreen.EXPENSES
                            currentTab = MainTab.MORE
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot record expenses.")
                        }
                    },
                    onAddCustomer = {
                        if (activeRole.canManageCustomers) {
                            openAddCustomerFlag = true
                            moreSubScreen = MoreSubScreen.CUSTOMERS
                            currentTab = MainTab.MORE
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot add customers.")
                        }
                    },
                    onViewReports = {
                        if (activeRole.canViewReports) {
                            currentTab = MainTab.REPORTS
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot view financial reports.")
                        }
                    },
                    onOpenLowStock = {
                        filterLowStockFlag = true
                        currentTab = MainTab.STOCK
                    },
                    onOpenDebts = {
                        if (activeRole.canManageCustomers || activeRole == com.example.data.cloud.UserRole.VIEWER) {
                            moreSubScreen = MoreSubScreen.CUSTOMERS
                            currentTab = MainTab.MORE
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot view customer debts.")
                        }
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
                        if (activeRole.canManageStock) {
                            viewModel.saveProduct(id, name, sku, cat, buy, sell, qty, low, unit, img, notes, taxCatId)
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot modify stock items.")
                        }
                    },
                    onAdjustStock = { pid, delta, type, note ->
                        if (activeRole.canManageStock) {
                            viewModel.adjustStock(pid, delta, type, note)
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot adjust stock quantities.")
                        }
                    },
                    onDeleteProduct = {
                        if (activeRole.canManageStock) {
                            viewModel.deleteProduct(it)
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot delete products.")
                        }
                    }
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
                    onCompleteSale = {
                        if (activeRole.canSell) {
                            viewModel.completeSale {}
                        } else {
                            viewModel.emitMessage("Your role (${activeRole.label}) cannot complete sales.")
                        }
                    },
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
                        onLockApp = { viewModel.lockApp() },
                        cloudUser = cloudUser,
                        activeRole = activeRole,
                        syncStatus = syncStatus,
                        onOpenCloudAccount = { moreSubScreen = MoreSubScreen.CLOUD_ACCOUNT },
                        onOpenRemoteMonitor = { moreSubScreen = MoreSubScreen.REMOTE_MONITOR },
                        onOpenBranches = { moreSubScreen = MoreSubScreen.BRANCHES },
                        onOpenTeamRoles = { moreSubScreen = MoreSubScreen.TEAM_ROLES },
                        onOpenDevices = { moreSubScreen = MoreSubScreen.DEVICES }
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
                            if (activeRole.canManageCustomers) {
                                viewModel.saveCustomer(id, name, phone, addr, limit, notes)
                            } else {
                                viewModel.emitMessage("Your role (${activeRole.label}) cannot edit customers.")
                            }
                        },
                        onDeleteCustomer = {
                            if (activeRole.canManageCustomers) {
                                viewModel.deleteCustomer(it)
                            } else {
                                viewModel.emitMessage("Your role (${activeRole.label}) cannot delete customers.")
                            }
                        },
                        onRecordDebtTx = { cid, type, amt, method, note ->
                            if (activeRole.canManageCustomers) {
                                viewModel.recordDebtTransaction(cid, type, amt, method, note)
                            } else {
                                viewModel.emitMessage("Your role (${activeRole.label}) cannot record debt transactions.")
                            }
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
                            if (activeRole.canManageExpenses) {
                                viewModel.saveExpense(id, cat, desc, amt, method, note, ts)
                            } else {
                                viewModel.emitMessage("Your role (${activeRole.label}) cannot record expenses.")
                            }
                        },
                        onDeleteExpense = {
                            if (activeRole.canManageExpenses) {
                                viewModel.deleteExpense(it)
                            } else {
                                viewModel.emitMessage("Your role (${activeRole.label}) cannot delete expenses.")
                            }
                        }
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
                        onApplyCountry = {
                            if (activeRole.canManageTax) viewModel.applyCountryProfile(it)
                            else viewModel.emitMessage("Only the Owner can change tax configuration.")
                        },
                        onUpdateTaxSettings = { enabled, incl, sys, id, label, title ->
                            if (activeRole.canManageTax) viewModel.updateTaxSettings(enabled, incl, sys, id, label, title)
                            else viewModel.emitMessage("Only the Owner can change tax configuration.")
                        },
                        onUpdateDateAndNumberFormat = { dateFmt, numStyle ->
                            viewModel.updateDateAndNumberFormat(dateFmt, numStyle)
                        },
                        onSaveTaxCategory = { id, cc, name, type, rate, isDef, eff, reason ->
                            if (activeRole.canManageTax) viewModel.saveTaxCategory(id, cc, name, type, rate, isDef, eff, reason)
                            else viewModel.emitMessage("Only the Owner can edit tax rates.")
                        },
                        onDeleteTaxCategory = {
                            if (activeRole.canManageTax) viewModel.deleteTaxCategory(it)
                            else viewModel.emitMessage("Only the Owner can delete tax categories.")
                        },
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

                    MoreSubScreen.CLOUD_ACCOUNT -> CloudAccountScreen(
                        settings = settings,
                        user = cloudUser,
                        authBusy = authBusy,
                        syncBusy = syncBusy,
                        isOnline = isOnline,
                        syncStatus = syncStatus,
                        lastSyncError = lastSyncError,
                        pendingSyncCount = pendingSyncCount,
                        businesses = myBusinesses,
                        activeRole = activeRole,
                        onBack = { moreSubScreen = MoreSubScreen.HUB },
                        onSignInWithGoogle = { cloudViewModel.signInWithGoogle(context) },
                        onSignOut = { cloudViewModel.signOut(context) },
                        onCreateBusiness = { n, c, t, en, inc -> cloudViewModel.createBusiness(n, c, t, en, inc) },
                        onSelectBusiness = { cloudViewModel.selectBusiness(it) },
                        onJoinWithInvite = { cloudViewModel.acceptInvite(it) },
                        onSyncNow = { cloudViewModel.syncNow() },
                        onUploadAll = { cloudViewModel.uploadAllLocalRecords() },
                        onLeaveCloudMode = { cloudViewModel.leaveCloudMode() },
                        onOpenTeam = { moreSubScreen = MoreSubScreen.TEAM_ROLES },
                        onOpenBranches = { moreSubScreen = MoreSubScreen.BRANCHES },
                        onOpenDevices = { moreSubScreen = MoreSubScreen.DEVICES },
                        onOpenRemoteMonitor = { moreSubScreen = MoreSubScreen.REMOTE_MONITOR }
                    )

                    MoreSubScreen.TEAM_ROLES -> TeamAndRolesScreen(
                        activeRole = activeRole,
                        currentUid = cloudUser?.uid,
                        members = cloudMembers,
                        invites = cloudInvites,
                        branches = cloudBranches,
                        lastGeneratedInviteCode = lastInviteCode,
                        onBack = { moreSubScreen = MoreSubScreen.CLOUD_ACCOUNT },
                        onInviteEmployee = { email, role, branchIds -> cloudViewModel.inviteEmployee(email, role, branchIds) },
                        onClearLastInviteCode = { cloudViewModel.clearLastInviteCode() },
                        onRevokeInvite = { cloudViewModel.revokeInvite(it) },
                        onUpdateMemberRole = { m, r -> cloudViewModel.updateMemberRole(m, r) },
                        onUpdateMemberBranches = { m, bIds -> cloudViewModel.updateMemberBranches(m, bIds) },
                        onSetMemberStatus = { m, s -> cloudViewModel.setMemberStatus(m, s) },
                        onNotify = { viewModel.emitMessage(it) }
                    )

                    MoreSubScreen.BRANCHES -> BranchesScreen(
                        activeRole = activeRole,
                        activeBranchId = settings.activeCloudBranchId,
                        branches = cloudBranches,
                        onBack = { moreSubScreen = MoreSubScreen.CLOUD_ACCOUNT },
                        onSwitchBranch = { cloudViewModel.switchBranch(it) },
                        onSaveBranch = { id, name, country, taxId, rate, en, inc, addr, phone, act ->
                            cloudViewModel.saveBranch(id, name, country, taxId, rate, en, inc, addr, phone, act)
                        }
                    )

                    MoreSubScreen.DEVICES -> DeviceManagementScreen(
                        activeRole = activeRole,
                        currentDeviceId = settings.cloudDeviceId,
                        devices = cloudDevices,
                        onBack = { moreSubScreen = MoreSubScreen.CLOUD_ACCOUNT },
                        onSetDeviceStatus = { dev, status -> cloudViewModel.setDeviceStatus(dev, status) }
                    )

                    MoreSubScreen.REMOTE_MONITOR -> RemoteMonitorScreen(
                        businessName = settings.activeCloudBusinessName.ifBlank { settings.businessName },
                        defaultCurrency = settings.currencyCode,
                        isOnline = isOnline,
                        snapshot = remoteMonitor,
                        onBack = { moreSubScreen = MoreSubScreen.CLOUD_ACCOUNT },
                        onSyncNow = { cloudViewModel.syncNow() }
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
