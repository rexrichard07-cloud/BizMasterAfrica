package com.example.data.tax

data class CountryProfile(
    val code: String,
    val name: String,
    val currencyCode: String,
    val currencySymbol: String,
    val dateFormatPattern: String,
    val numberFormatStyle: String, // "COMMA_DOT" (1,234.56), "SPACE_COMMA" (1 234,56), "DOT_COMMA" (1.234,56)
    val taxSystem: String, // "VAT", "GST", "SALES_TAX", "IVA", "CUSTOM"
    val taxIdLabel: String, // e.g., TPIN, TIN, VAT No, KRA PIN, EIN, NUIT
    val invoiceTitle: String,
    val defaultCategories: List<String>, // Created with 0.0% until admin enters verified statutory rate
    val authorityReference: String // Informational label only — never claims live connection
)

object CountryRegistry {
    val countries: List<CountryProfile> = listOf(
        CountryProfile(
            code = "MW",
            name = "Malawi",
            currencyCode = "MWK",
            currencySymbol = "MK",
            dateFormatPattern = "dd MMM yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TPIN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "MRA EIS / EFD (optional API)"
        ),
        CountryProfile(
            code = "ZM",
            name = "Zambia",
            currencyCode = "ZMW",
            currencySymbol = "ZK",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TPIN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "ZRA Smart Invoice (optional API)"
        ),
        CountryProfile(
            code = "ZA",
            name = "South Africa",
            currencyCode = "ZAR",
            currencySymbol = "R",
            dateFormatPattern = "yyyy-MM-dd",
            numberFormatStyle = "SPACE_COMMA",
            taxSystem = "VAT",
            taxIdLabel = "VAT Reg No",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "SARS (not connected)"
        ),
        CountryProfile(
            code = "KE",
            name = "Kenya",
            currencyCode = "KES",
            currencySymbol = "KSh",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "KRA PIN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "KRA eTIMS (optional API)"
        ),
        CountryProfile(
            code = "NG",
            name = "Nigeria",
            currencyCode = "NGN",
            currencySymbol = "₦",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TIN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Exempt"),
            authorityReference = "FIRS (optional API)"
        ),
        CountryProfile(
            code = "TZ",
            name = "Tanzania",
            currencyCode = "TZS",
            currencySymbol = "TSh",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TIN / VRN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "TRA VFD (optional API)"
        ),
        CountryProfile(
            code = "UG",
            name = "Uganda",
            currencyCode = "UGX",
            currencySymbol = "USh",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TIN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "URA EFRIS (optional API)"
        ),
        CountryProfile(
            code = "GH",
            name = "Ghana",
            currencyCode = "GHS",
            currencySymbol = "GH₵",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TIN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Exempt"),
            authorityReference = "GRA E-VAT (optional API)"
        ),
        CountryProfile(
            code = "ZW",
            name = "Zimbabwe",
            currencyCode = "USD",
            currencySymbol = "$",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TIN / BP No",
            invoiceTitle = "FISCAL TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "ZIMRA FDMS (optional API)"
        ),
        CountryProfile(
            code = "RW",
            name = "Rwanda",
            currencyCode = "RWF",
            currencySymbol = "RF",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TIN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "RRA VSDC (optional API)"
        ),
        CountryProfile(
            code = "MZ",
            name = "Mozambique",
            currencyCode = "MZN",
            currencySymbol = "MT",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "SPACE_COMMA",
            taxSystem = "IVA",
            taxIdLabel = "NUIT",
            invoiceTitle = "FATURA",
            defaultCategories = listOf("IVA Padrão", "Isento"),
            authorityReference = "AT Moçambique (not connected)"
        ),
        CountryProfile(
            code = "BW",
            name = "Botswana",
            currencyCode = "BWP",
            currencySymbol = "P",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "TIN",
            invoiceTitle = "TAX INVOICE",
            defaultCategories = listOf("Standard VAT", "Zero-Rated", "Exempt"),
            authorityReference = "BURS (not connected)"
        ),
        CountryProfile(
            code = "GB",
            name = "United Kingdom",
            currencyCode = "GBP",
            currencySymbol = "£",
            dateFormatPattern = "dd/MM/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "VAT",
            taxIdLabel = "VAT Number",
            invoiceTitle = "VAT INVOICE",
            defaultCategories = listOf("Standard Rate", "Reduced Rate", "Zero-Rated", "Exempt"),
            authorityReference = "HMRC MTD (not connected)"
        ),
        CountryProfile(
            code = "US",
            name = "United States",
            currencyCode = "USD",
            currencySymbol = "$",
            dateFormatPattern = "MM/dd/yyyy",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "SALES_TAX",
            taxIdLabel = "EIN / Tax Permit",
            invoiceTitle = "SALES RECEIPT",
            defaultCategories = listOf("Taxable Goods", "Tax-Exempt"),
            authorityReference = "State Sales Tax (not connected)"
        ),
        CountryProfile(
            code = "OTHER",
            name = "Other Country",
            currencyCode = "USD",
            currencySymbol = "$",
            dateFormatPattern = "yyyy-MM-dd",
            numberFormatStyle = "COMMA_DOT",
            taxSystem = "CUSTOM",
            taxIdLabel = "Tax ID",
            invoiceTitle = "INVOICE",
            defaultCategories = listOf("Standard Tax", "Exempt"),
            authorityReference = "Custom / Manual"
        )
    )

    fun get(code: String): CountryProfile {
        return countries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: countries.first()
    }
}
