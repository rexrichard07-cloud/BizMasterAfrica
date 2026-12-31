package com.example

import com.example.data.local.SaleEntity
import com.example.data.local.SaleItemEntity
import com.example.data.local.SaleWithItems
import com.example.data.preferences.BusinessSettings
import com.example.data.tax.CountryRegistry
import com.example.data.tax.TaxCalculator
import com.example.data.tax.TaxableLineInput
import com.example.ui.i18n.Strings
import com.example.util.ExportHelper
import com.example.util.ReceiptPrinterManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BizMasterUpgradeTest {

    @Test
    fun multilingualRegistryHasAll27LanguagesAndArabicIsOnlyRtl() {
        val langs = Strings.supportedLanguages
        assertEquals(27, langs.size)
        val international = langs.filter { it.region == "International" }
        val african = langs.filter { it.region == "African" }
        assertEquals(10, international.size)
        assertEquals(17, african.size)

        val expectedCodes = setOf(
            "en", "fr", "pt", "es", "ar", "de", "zh", "hi", "it", "ru",
            "ny", "yao", "tum", "sw", "ha", "yo", "ig", "zu", "xh", "af",
            "sn", "rw", "lg", "am", "so", "st", "tn"
        )
        assertEquals(expectedCodes, langs.map { it.code }.toSet())

        langs.forEach { opt ->
            val pack = Strings.forLanguage(opt.code)
            assertTrue("Missing navHome for ${opt.code}", pack.navHome.isNotBlank())
            if (opt.code == "ar") {
                assertTrue("Arabic must be RTL", Strings.isRtl(opt.code))
            } else {
                assertFalse("${opt.code} should be LTR", Strings.isRtl(opt.code))
            }
        }
    }

    @Test
    fun countryRegistryCoversAllRequiredCountries() {
        val codes = CountryRegistry.countries.map { it.code }.toSet()
        val required = setOf("MW", "ZM", "ZA", "KE", "NG", "TZ", "UG", "GH", "ZW", "RW", "MZ", "BW", "GB", "US", "OTHER")
        assertTrue(codes.containsAll(required))

        CountryRegistry.countries.forEach { profile ->
            assertTrue(profile.currencyCode.isNotBlank())
            assertTrue(profile.currencySymbol.isNotBlank())
            assertTrue(profile.dateFormatPattern.isNotBlank())
            assertTrue(profile.taxSystem.isNotBlank())
            assertTrue(profile.taxIdLabel.isNotBlank())
            assertTrue(profile.invoiceTitle.isNotBlank())
            assertTrue(profile.defaultCategories.isNotEmpty())
        }
    }

    @Test
    fun taxCalculatorHandlesExclusiveInclusiveMultiRateAndDiscount() {
        // Exclusive single rate: 1000 @ 16.5% = 165 tax, 1165 total
        val excl = TaxCalculator.calculate(
            lines = listOf(TaxableLineInput(1L, 1000.0, "Standard VAT", 16.5)),
            discountAmount = 0.0,
            taxEnabled = true,
            taxInclusive = false
        )
        assertEquals(1000.0, excl.taxableAmount, 0.01)
        assertEquals(165.0, excl.totalTax, 0.01)
        assertEquals(1165.0, excl.grandTotal, 0.01)

        // Inclusive single rate: 1165 incl. 16.5% = 1000 taxable, 165 tax, 1165 total
        val incl = TaxCalculator.calculate(
            lines = listOf(TaxableLineInput(1L, 1165.0, "Standard VAT", 16.5)),
            discountAmount = 0.0,
            taxEnabled = true,
            taxInclusive = true
        )
        assertEquals(1000.0, incl.taxableAmount, 0.01)
        assertEquals(165.0, incl.totalTax, 0.01)
        assertEquals(1165.0, incl.grandTotal, 0.01)

        // Multi-rate with 10% proportional discount (discount = 200 on 2000 subtotal)
        val multi = TaxCalculator.calculate(
            lines = listOf(
                TaxableLineInput(1L, 1000.0, "Standard", 15.0),
                TaxableLineInput(2L, 1000.0, "Zero-Rated", 0.0)
            ),
            discountAmount = 200.0,
            taxEnabled = true,
            taxInclusive = false
        )
        // After 10% discount: line 1 = 900 -> tax 135; line 2 = 900 -> tax 0
        assertEquals(900.0, multi.taxableAmount, 0.01)
        assertEquals(135.0, multi.totalTax, 0.01)
        assertEquals(1935.0, multi.grandTotal, 0.01)
        assertEquals(1, multi.breakdown.size)

        // JSON round-trip
        val json = TaxCalculator.breakdownToJson(multi.breakdown)
        val parsed = TaxCalculator.breakdownFromJson(json)
        assertEquals(1, parsed.size)
        assertEquals("Standard", parsed[0].categoryName)
        assertEquals(15.0, parsed[0].ratePercent, 0.001)
        assertEquals(135.0, parsed[0].taxAmount, 0.01)

        // Tax disabled
        val disabled = TaxCalculator.calculate(
            lines = listOf(TaxableLineInput(1L, 500.0, "Standard", 16.5)),
            discountAmount = 50.0,
            taxEnabled = false,
            taxInclusive = false
        )
        assertEquals(0.0, disabled.totalTax, 0.001)
        assertEquals(450.0, disabled.grandTotal, 0.01)
        assertTrue(disabled.breakdown.isEmpty())
    }

    @Test
    fun receiptTextPreservesNamesAndSupports58mmAnd80mmLayouts() {
        val breakdownJson = TaxCalculator.breakdownToJson(
            TaxCalculator.calculate(
                lines = listOf(TaxableLineInput(1L, 1000.0, "Standard VAT", 10.0)),
                discountAmount = 0.0,
                taxEnabled = true,
                taxInclusive = false
            ).breakdown
        )
        val sale = SaleWithItems(
            sale = SaleEntity(
                id = 1L,
                receiptNumber = "RCP-0001",
                subtotal = 1000.0,
                discountAmount = 0.0,
                totalAmount = 1100.0,
                totalCost = 600.0,
                amountPaid = 1200.0,
                changeGiven = 100.0,
                balanceDue = 0.0,
                paymentMethod = "CASH",
                customerName = "Chisomo Banda",
                cashierName = "Grace",
                countryCode = "MW",
                taxType = "VAT",
                taxInclusive = false,
                taxableAmount = 1000.0,
                taxAmount = 100.0,
                taxBreakdownJson = breakdownJson,
                reprintCount = 2
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 1L,
                    productId = 10L,
                    productName = "Maize Flour 10kg",
                    unit = "bag",
                    quantity = 1,
                    buyingPrice = 600.0,
                    sellingPrice = 1000.0,
                    lineTotal = 1000.0,
                    taxCategoryName = "Standard VAT",
                    taxRatePercent = 10.0,
                    taxAmount = 100.0
                )
            )
        )
        val settings = BusinessSettings(
            businessName = "Lakeview Mart",
            address = "Lilongwe Area 3",
            countryCode = "MW",
            countryName = "Malawi",
            taxId = "TPIN-123456",
            taxIdLabel = "TPIN",
            taxEnabled = true,
            languageCode = "fr"
        )

        val text58 = ExportHelper.buildReceiptText(sale, settings, paperWidthMm = 58)
        assertTrue(text58.contains("LAKEVIEW MART"))
        assertTrue(text58.contains("TPIN: TPIN-123456"))
        assertTrue(text58.contains("Malawi"))
        assertTrue(text58.contains("Maize Flour 10kg")) // Never auto-translated
        assertTrue(text58.contains("Chisomo Banda"))    // Never auto-translated
        assertTrue(text58.contains("REPRINT #2"))
        assertTrue(text58.contains("Standard VAT (10%)"))
        assertTrue(text58.contains("Offline Record - Not Fiscalised"))
        assertTrue(text58.contains("-".repeat(32)))

        val text80 = ExportHelper.buildReceiptText(sale, settings, paperWidthMm = 80)
        assertTrue(text80.contains("-".repeat(48)))

        val escPos = ReceiptPrinterManager.buildEscPosBytes(text58)
        assertEquals(0x1B.toByte(), escPos[0])
        assertEquals(0x40.toByte(), escPos[1])
        assertEquals(0x1D.toByte(), escPos[escPos.size - 4])
        assertEquals(0x56.toByte(), escPos[escPos.size - 3])
    }
}
