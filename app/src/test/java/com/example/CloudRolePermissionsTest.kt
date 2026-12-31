package com.example

import com.example.data.cloud.UserRole
import com.example.util.PinSecurity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class CloudRolePermissionsTest {

    @Test
    fun ownerHasAllPermissions() {
        val owner = UserRole.OWNER
        assertTrue(owner.canSell)
        assertTrue(owner.canManageStock)
        assertTrue(owner.canManageCustomers)
        assertTrue(owner.canManageExpenses)
        assertTrue(owner.canViewReports)
        assertTrue(owner.canViewExpenses)
        assertTrue(owner.canManageTax)
        assertTrue(owner.canManageBranches)
        assertTrue(owner.canInviteStaff)
        assertTrue(owner.canManageDevices)
        assertTrue(owner.canViewRemoteMonitor)
        assertTrue(owner.canEditSettings)
    }

    @Test
    fun employeeRoleRestrictionsMatchSecurityRules() {
        // Manager runs daily operations but cannot manage devices, branches, invites, or tax
        val manager = UserRole.MANAGER
        assertTrue(manager.canSell && manager.canManageStock && manager.canManageExpenses)
        assertFalse(manager.canManageDevices || manager.canInviteStaff || manager.canManageBranches || manager.canManageTax)

        // Cashier can sell & handle customer credit, but cannot edit stock or see expenses/reports
        val cashier = UserRole.CASHIER
        assertTrue(cashier.canSell && cashier.canManageCustomers)
        assertFalse(cashier.canManageStock || cashier.canManageExpenses || cashier.canViewExpenses || cashier.canViewReports)

        // Accountant handles expenses, debts & reports, not POS or stock edits
        val accountant = UserRole.ACCOUNTANT
        assertTrue(accountant.canManageExpenses && accountant.canManageCustomers && accountant.canViewReports)
        assertFalse(accountant.canSell || accountant.canManageStock || accountant.canManageDevices)

        // Stock controller manages inventory only
        val stock = UserRole.STOCK_CONTROLLER
        assertTrue(stock.canManageStock)
        assertFalse(stock.canSell || stock.canManageExpenses || stock.canManageCustomers || stock.canViewExpenses)

        // Viewer is strictly read-only
        val viewer = UserRole.VIEWER
        assertTrue(viewer.canViewReports && viewer.canViewExpenses && viewer.canViewRemoteMonitor)
        assertFalse(viewer.canSell || viewer.canManageStock || viewer.canManageCustomers || viewer.canManageExpenses)
    }

    @Test
    fun unknownRoleDefaultsToLeastPrivilegeViewer() {
        assertEquals(UserRole.VIEWER, UserRole.fromCode("UNKNOWN_ROLE"))
        assertEquals(UserRole.OWNER, UserRole.fromCode(null))
        assertEquals(5, UserRole.employeeRoles.size)
        assertFalse(UserRole.employeeRoles.contains(UserRole.OWNER))
    }

    @Test
    fun pinSecurityUsesPbkdf2AndSupportsLegacySha256() {
        val saltA = PinSecurity.generateSalt()
        val saltB = PinSecurity.generateSalt()
        assertNotEquals(saltA, saltB)

        val pbkdf2Hash = PinSecurity.hashPin("4829", saltA)
        assertTrue(pbkdf2Hash.startsWith("pbkdf2_v1:"))
        assertTrue(PinSecurity.verifyPin("4829", saltA, pbkdf2Hash))
        assertFalse(PinSecurity.verifyPin("0000", saltA, pbkdf2Hash))
        assertFalse(PinSecurity.verifyPin("4829", saltB, pbkdf2Hash))
        assertFalse(PinSecurity.verifyPin("4829", "", pbkdf2Hash))

        val legacyHash = MessageDigest.getInstance("SHA-256")
            .digest("$saltA:1234".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        assertTrue(PinSecurity.verifyPin("1234", saltA, legacyHash))
        assertFalse(PinSecurity.verifyPin("9999", saltA, legacyHash))
    }
}
