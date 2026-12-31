package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.tax.CountryProfile
import com.example.util.Formatters
import com.example.util.PinSecurity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bizmaster_settings")

data class BusinessSettings(
    val businessName: String = "My Business",
    val ownerName: String = "Business Owner",
    val phone: String = "",
    val address: String = "",
    val tagline: String = "Quality Goods & Service",
    val logoPath: String? = null,
    val countryCode: String = "MW",
    val countryName: String = "Malawi",
    val dateFormatPattern: String = "dd MMM yyyy",
    val numberFormatStyle: String = "COMMA_DOT",
    val currencyCode: String = "MWK",
    val languageCode: String = "en",
    val themeMode: String = "LIGHT", // "LIGHT", "DARK", "SYSTEM"
    val taxEnabled: Boolean = false,
    val taxInclusive: Boolean = true,
    val taxSystem: String = "VAT", // VAT, GST, SALES_TAX, IVA, CUSTOM
    val taxId: String = "",
    val taxIdLabel: String = "TPIN",
    val taxInvoiceTitle: String = "TAX INVOICE",
    val receiptHeader: String = "Official Sales Receipt",
    val receiptFooter: String = "Thank you for your business!",
    val receiptShowLogo: Boolean = true,
    val receiptShowPhone: Boolean = true,
    val defaultPaperWidthMm: Int = 58, // 58 or 80
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val onboardingCompleted: Boolean = false,
    val lastBackupAt: Long = 0L,
    val activeCloudBusinessId: String = "",
    val activeCloudBusinessName: String = "",
    val activeCloudBranchId: String = "hq",
    val activeCloudBranchName: String = "Head Office",
    val activeCloudRole: String = "OWNER",
    val cloudDeviceId: String = "",
    val lastCloudSyncAt: Long = 0L
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val PHONE = stringPreferencesKey("phone")
        val ADDRESS = stringPreferencesKey("address")
        val TAGLINE = stringPreferencesKey("tagline")
        val LOGO_PATH = stringPreferencesKey("logo_path")
        val COUNTRY_CODE = stringPreferencesKey("country_code")
        val COUNTRY_NAME = stringPreferencesKey("country_name")
        val DATE_FORMAT = stringPreferencesKey("date_format_pattern")
        val NUMBER_FORMAT = stringPreferencesKey("number_format_style")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val TAX_ENABLED = booleanPreferencesKey("tax_enabled")
        val TAX_INCLUSIVE = booleanPreferencesKey("tax_inclusive")
        val TAX_SYSTEM = stringPreferencesKey("tax_system")
        val TAX_ID = stringPreferencesKey("tax_id")
        val TAX_ID_LABEL = stringPreferencesKey("tax_id_label")
        val TAX_INVOICE_TITLE = stringPreferencesKey("tax_invoice_title")
        val RECEIPT_HEADER = stringPreferencesKey("receipt_header")
        val RECEIPT_FOOTER = stringPreferencesKey("receipt_footer")
        val RECEIPT_SHOW_LOGO = booleanPreferencesKey("receipt_show_logo")
        val RECEIPT_SHOW_PHONE = booleanPreferencesKey("receipt_show_phone")
        val PAPER_WIDTH_MM = intPreferencesKey("default_paper_width_mm")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val CLOUD_BUSINESS_ID = stringPreferencesKey("cloud_business_id")
        val CLOUD_BUSINESS_NAME = stringPreferencesKey("cloud_business_name")
        val CLOUD_BRANCH_ID = stringPreferencesKey("cloud_branch_id")
        val CLOUD_BRANCH_NAME = stringPreferencesKey("cloud_branch_name")
        val CLOUD_ROLE = stringPreferencesKey("cloud_role")
        val CLOUD_DEVICE_ID = stringPreferencesKey("cloud_device_id")
        val LAST_CLOUD_SYNC_AT = longPreferencesKey("last_cloud_sync_at")
    }

    val settings: Flow<BusinessSettings> = context.dataStore.data.map { prefs ->
        val dateFmt = prefs[Keys.DATE_FORMAT] ?: "dd MMM yyyy"
        val numFmt = prefs[Keys.NUMBER_FORMAT] ?: "COMMA_DOT"
        Formatters.activeDatePattern = dateFmt
        Formatters.activeNumberStyle = numFmt
        BusinessSettings(
            businessName = prefs[Keys.BUSINESS_NAME] ?: "My Business",
            ownerName = prefs[Keys.OWNER_NAME] ?: "Business Owner",
            phone = prefs[Keys.PHONE] ?: "",
            address = prefs[Keys.ADDRESS] ?: "",
            tagline = prefs[Keys.TAGLINE] ?: "Quality Goods & Service",
            logoPath = prefs[Keys.LOGO_PATH],
            countryCode = prefs[Keys.COUNTRY_CODE] ?: "MW",
            countryName = prefs[Keys.COUNTRY_NAME] ?: "Malawi",
            dateFormatPattern = dateFmt,
            numberFormatStyle = numFmt,
            currencyCode = prefs[Keys.CURRENCY_CODE] ?: "MWK",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            themeMode = prefs[Keys.THEME_MODE] ?: "LIGHT",
            taxEnabled = prefs[Keys.TAX_ENABLED] ?: false,
            taxInclusive = prefs[Keys.TAX_INCLUSIVE] ?: true,
            taxSystem = prefs[Keys.TAX_SYSTEM] ?: "VAT",
            taxId = prefs[Keys.TAX_ID] ?: "",
            taxIdLabel = prefs[Keys.TAX_ID_LABEL] ?: "TPIN",
            taxInvoiceTitle = prefs[Keys.TAX_INVOICE_TITLE] ?: "TAX INVOICE",
            receiptHeader = prefs[Keys.RECEIPT_HEADER] ?: "Official Sales Receipt",
            receiptFooter = prefs[Keys.RECEIPT_FOOTER] ?: "Thank you for your business!",
            receiptShowLogo = prefs[Keys.RECEIPT_SHOW_LOGO] ?: true,
            receiptShowPhone = prefs[Keys.RECEIPT_SHOW_PHONE] ?: true,
            defaultPaperWidthMm = prefs[Keys.PAPER_WIDTH_MM] ?: 58,
            pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
            activeCloudBusinessId = prefs[Keys.CLOUD_BUSINESS_ID] ?: "",
            activeCloudBusinessName = prefs[Keys.CLOUD_BUSINESS_NAME] ?: "",
            activeCloudBranchId = prefs[Keys.CLOUD_BRANCH_ID] ?: "hq",
            activeCloudBranchName = prefs[Keys.CLOUD_BRANCH_NAME] ?: "Head Office",
            activeCloudRole = prefs[Keys.CLOUD_ROLE] ?: "OWNER",
            cloudDeviceId = prefs[Keys.CLOUD_DEVICE_ID] ?: "",
            lastCloudSyncAt = prefs[Keys.LAST_CLOUD_SYNC_AT] ?: 0L
        )
    }

    suspend fun updateBusinessProfile(
        businessName: String,
        ownerName: String,
        phone: String,
        address: String,
        tagline: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BUSINESS_NAME] = businessName.trim().ifBlank { "My Business" }
            prefs[Keys.OWNER_NAME] = ownerName.trim().ifBlank { "Business Owner" }
            prefs[Keys.PHONE] = phone.trim()
            prefs[Keys.ADDRESS] = address.trim()
            prefs[Keys.TAGLINE] = tagline.trim()
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun applyCountryProfile(profile: CountryProfile) {
        Formatters.activeDatePattern = profile.dateFormatPattern
        Formatters.activeNumberStyle = profile.numberFormatStyle
        context.dataStore.edit { prefs ->
            prefs[Keys.COUNTRY_CODE] = profile.code
            prefs[Keys.COUNTRY_NAME] = profile.name
            prefs[Keys.CURRENCY_CODE] = profile.currencyCode
            prefs[Keys.DATE_FORMAT] = profile.dateFormatPattern
            prefs[Keys.NUMBER_FORMAT] = profile.numberFormatStyle
            prefs[Keys.TAX_SYSTEM] = profile.taxSystem
            prefs[Keys.TAX_ID_LABEL] = profile.taxIdLabel
            prefs[Keys.TAX_INVOICE_TITLE] = profile.invoiceTitle
        }
    }

    suspend fun updateTaxSettings(
        taxEnabled: Boolean,
        taxInclusive: Boolean,
        taxSystem: String,
        taxId: String,
        taxIdLabel: String,
        invoiceTitle: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TAX_ENABLED] = taxEnabled
            prefs[Keys.TAX_INCLUSIVE] = taxInclusive
            prefs[Keys.TAX_SYSTEM] = taxSystem.trim().ifBlank { "VAT" }
            prefs[Keys.TAX_ID] = taxId.trim()
            prefs[Keys.TAX_ID_LABEL] = taxIdLabel.trim().ifBlank { "Tax ID" }
            prefs[Keys.TAX_INVOICE_TITLE] = invoiceTitle.trim().ifBlank { "TAX INVOICE" }
        }
    }

    suspend fun updateNumberAndDateFormat(datePattern: String, numberStyle: String) {
        Formatters.activeDatePattern = datePattern
        Formatters.activeNumberStyle = numberStyle
        context.dataStore.edit { prefs ->
            prefs[Keys.DATE_FORMAT] = datePattern
            prefs[Keys.NUMBER_FORMAT] = numberStyle
        }
    }

    suspend fun updateLogoPath(path: String?) {
        context.dataStore.edit { prefs ->
            if (path == null) prefs.remove(Keys.LOGO_PATH) else prefs[Keys.LOGO_PATH] = path
        }
    }

    suspend fun updateCurrency(code: String) {
        context.dataStore.edit { prefs -> prefs[Keys.CURRENCY_CODE] = code }
    }

    suspend fun updateLanguage(code: String) {
        context.dataStore.edit { prefs -> prefs[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun updateTheme(mode: String) {
        context.dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode }
    }

    suspend fun updateReceiptSettings(
        header: String,
        footer: String,
        showLogo: Boolean,
        showPhone: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.RECEIPT_HEADER] = header.trim()
            prefs[Keys.RECEIPT_FOOTER] = footer.trim()
            prefs[Keys.RECEIPT_SHOW_LOGO] = showLogo
            prefs[Keys.RECEIPT_SHOW_PHONE] = showPhone
        }
    }

    suspend fun updatePaperWidth(mm: Int) {
        context.dataStore.edit { prefs -> prefs[Keys.PAPER_WIDTH_MM] = if (mm == 80) 80 else 58 }
    }

    suspend fun setPin(pin: String) {
        val salt = PinSecurity.generateSalt()
        val hash = PinSecurity.hashPin(pin, salt)
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
            prefs[Keys.PIN_ENABLED] = true
        }
    }

    suspend fun disablePin() {
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_ENABLED] = false
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
        }
    }

    suspend fun markBackupCompleted(timestamp: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_AT] = timestamp
        }
    }

    suspend fun dismissOnboarding() {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun getOrCreateDeviceId(): String {
        var resolved = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.CLOUD_DEVICE_ID]
            if (!existing.isNullOrBlank()) {
                resolved = existing
            } else {
                resolved = "dev-${java.util.UUID.randomUUID().toString().take(12)}"
                prefs[Keys.CLOUD_DEVICE_ID] = resolved
            }
        }
        return resolved
    }

    suspend fun setActiveCloudBusiness(businessId: String, businessName: String, role: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CLOUD_BUSINESS_ID] = businessId
            prefs[Keys.CLOUD_BUSINESS_NAME] = businessName
            prefs[Keys.CLOUD_ROLE] = role
        }
    }

    suspend fun setActiveCloudBranch(branchId: String, branchName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CLOUD_BRANCH_ID] = branchId
            prefs[Keys.CLOUD_BRANCH_NAME] = branchName
        }
    }

    suspend fun setActiveCloudRole(role: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CLOUD_ROLE] = role
        }
    }

    suspend fun markCloudSyncCompleted(timestamp: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_CLOUD_SYNC_AT] = timestamp
        }
    }

    suspend fun clearCloudContext() {
        context.dataStore.edit { prefs ->
            prefs[Keys.CLOUD_BUSINESS_ID] = ""
            prefs[Keys.CLOUD_BUSINESS_NAME] = ""
            prefs[Keys.CLOUD_BRANCH_ID] = "hq"
            prefs[Keys.CLOUD_BRANCH_NAME] = "Head Office"
            prefs[Keys.CLOUD_ROLE] = "OWNER"
        }
    }
}
