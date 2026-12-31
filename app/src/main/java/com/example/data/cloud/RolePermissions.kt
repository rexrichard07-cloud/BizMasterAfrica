package com.example.data.cloud

enum class UserRole(
    val label: String,
    val summary: String,
    val canSell: Boolean,
    val canManageStock: Boolean,
    val canManageCustomers: Boolean,
    val canManageExpenses: Boolean,
    val canViewReports: Boolean,
    val canViewExpenses: Boolean,
    val canManageTax: Boolean,
    val canManageBranches: Boolean,
    val canInviteStaff: Boolean,
    val canManageDevices: Boolean,
    val canViewRemoteMonitor: Boolean,
    val canEditSettings: Boolean
) {
    OWNER(
        label = "Owner",
        summary = "Full access to all branches, finances, team roles, tax rules, and devices.",
        canSell = true,
        canManageStock = true,
        canManageCustomers = true,
        canManageExpenses = true,
        canViewReports = true,
        canViewExpenses = true,
        canManageTax = true,
        canManageBranches = true,
        canInviteStaff = true,
        canManageDevices = true,
        canViewRemoteMonitor = true,
        canEditSettings = true
    ),
    MANAGER(
        label = "Manager",
        summary = "Runs daily operations: sales, stock, customers, expenses, and reports.",
        canSell = true,
        canManageStock = true,
        canManageCustomers = true,
        canManageExpenses = true,
        canViewReports = true,
        canViewExpenses = true,
        canManageTax = false,
        canManageBranches = false,
        canInviteStaff = false,
        canManageDevices = false,
        canViewRemoteMonitor = true,
        canEditSettings = false
    ),
    CASHIER(
        label = "Cashier",
        summary = "Processes POS sales, prints receipts, and handles customer credit sales.",
        canSell = true,
        canManageStock = false,
        canManageCustomers = true,
        canManageExpenses = false,
        canViewReports = false,
        canViewExpenses = false,
        canManageTax = false,
        canManageBranches = false,
        canInviteStaff = false,
        canManageDevices = false,
        canViewRemoteMonitor = false,
        canEditSettings = false
    ),
    ACCOUNTANT(
        label = "Accountant",
        summary = "Manages expenses, customer debt payments, tax summaries, and reports.",
        canSell = false,
        canManageStock = false,
        canManageCustomers = true,
        canManageExpenses = true,
        canViewReports = true,
        canViewExpenses = true,
        canManageTax = false,
        canManageBranches = false,
        canInviteStaff = false,
        canManageDevices = false,
        canViewRemoteMonitor = true,
        canEditSettings = false
    ),
    STOCK_CONTROLLER(
        label = "Stock Controller",
        summary = "Adds, updates, counts, and tracks inventory items and low-stock alerts.",
        canSell = false,
        canManageStock = true,
        canManageCustomers = false,
        canManageExpenses = false,
        canViewReports = false,
        canViewExpenses = false,
        canManageTax = false,
        canManageBranches = false,
        canInviteStaff = false,
        canManageDevices = false,
        canViewRemoteMonitor = false,
        canEditSettings = false
    ),
    VIEWER(
        label = "Viewer",
        summary = "Read-only monitoring of sales, expenses, profit, stock, and customers.",
        canSell = false,
        canManageStock = false,
        canManageCustomers = false,
        canManageExpenses = false,
        canViewReports = true,
        canViewExpenses = true,
        canManageTax = false,
        canManageBranches = false,
        canInviteStaff = false,
        canManageDevices = false,
        canViewRemoteMonitor = true,
        canEditSettings = false
    );

    companion object {
        val employeeRoles: List<UserRole> = listOf(
            MANAGER, CASHIER, ACCOUNTANT, STOCK_CONTROLLER, VIEWER
        )

        fun fromCode(code: String?): UserRole {
            if (code.isNullOrBlank()) return OWNER
            return entries.firstOrNull { it.name.equals(code.trim(), ignoreCase = true) } ?: VIEWER
        }
    }
}
