package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
    val currencyCode: String = "MWK",
    val languageCode: String = "en", // "en" (English) or "ny" (Chichewa)
    val themeMode: String = "LIGHT", // "LIGHT", "DARK", "SYSTEM"
    val receiptHeader: String = "Official Sales Receipt",
    val receiptFooter: String = "Thank you for your business!",
    val receiptShowLogo: Boolean = true,
    val receiptShowPhone: Boolean = true,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val onboardingCompleted: Boolean = false,
    val lastBackupAt: Long = 0L
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val PHONE = stringPreferencesKey("phone")
        val ADDRESS = stringPreferencesKey("address")
        val TAGLINE = stringPreferencesKey("tagline")
        val LOGO_PATH = stringPreferencesKey("logo_path")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val RECEIPT_HEADER = stringPreferencesKey("receipt_header")
        val RECEIPT_FOOTER = stringPreferencesKey("receipt_footer")
        val RECEIPT_SHOW_LOGO = booleanPreferencesKey("receipt_show_logo")
        val RECEIPT_SHOW_PHONE = booleanPreferencesKey("receipt_show_phone")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
    }

    val settings: Flow<BusinessSettings> = context.dataStore.data.map { prefs ->
        BusinessSettings(
            businessName = prefs[Keys.BUSINESS_NAME] ?: "My Business",
            ownerName = prefs[Keys.OWNER_NAME] ?: "Business Owner",
            phone = prefs[Keys.PHONE] ?: "",
            address = prefs[Keys.ADDRESS] ?: "",
            tagline = prefs[Keys.TAGLINE] ?: "Quality Goods & Service",
            logoPath = prefs[Keys.LOGO_PATH],
            currencyCode = prefs[Keys.CURRENCY_CODE] ?: "MWK",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            themeMode = prefs[Keys.THEME_MODE] ?: "LIGHT",
            receiptHeader = prefs[Keys.RECEIPT_HEADER] ?: "Official Sales Receipt",
            receiptFooter = prefs[Keys.RECEIPT_FOOTER] ?: "Thank you for your business!",
            receiptShowLogo = prefs[Keys.RECEIPT_SHOW_LOGO] ?: true,
            receiptShowPhone = prefs[Keys.RECEIPT_SHOW_PHONE] ?: true,
            pinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            pinSalt = prefs[Keys.PIN_SALT] ?: "",
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            lastBackupAt = prefs[Keys.LAST_BACKUP_AT] ?: 0L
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
}
