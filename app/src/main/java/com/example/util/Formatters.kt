package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object CurrencyConfig {
    val supportedCurrencies = listOf(
        CurrencyOption("MWK", "MK", "Malawi Kwacha", 0),
        CurrencyOption("ZMW", "ZK", "Zambian Kwacha", 2),
        CurrencyOption("ZAR", "R", "South African Rand", 2),
        CurrencyOption("KES", "KSh", "Kenyan Shilling", 0),
        CurrencyOption("NGN", "₦", "Nigerian Naira", 2),
        CurrencyOption("TZS", "TSh", "Tanzanian Shilling", 0),
        CurrencyOption("UGX", "USh", "Ugandan Shilling", 0),
        CurrencyOption("GHS", "GH₵", "Ghanaian Cedi", 2),
        CurrencyOption("RWF", "RF", "Rwandan Franc", 0),
        CurrencyOption("MZN", "MT", "Mozambican Metical", 2),
        CurrencyOption("BWP", "P", "Botswana Pula", 2),
        CurrencyOption("USD", "$", "US Dollar", 2),
        CurrencyOption("GBP", "£", "British Pound", 2),
        CurrencyOption("EUR", "€", "Euro", 2)
    )

    fun get(code: String): CurrencyOption {
        return supportedCurrencies.firstOrNull { it.code == code } ?: supportedCurrencies.first()
    }
}

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val name: String,
    val decimals: Int
)

object Formatters {
    @Volatile
    var activeDatePattern: String = "dd MMM yyyy"

    @Volatile
    var activeNumberStyle: String = "COMMA_DOT" // COMMA_DOT, SPACE_COMMA, DOT_COMMA

    fun formatMoney(
        amount: Double,
        currencyCode: String = "MWK",
        numberStyle: String = activeNumberStyle
    ): String {
        val option = CurrencyConfig.get(currencyCode)
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            when (numberStyle) {
                "SPACE_COMMA" -> {
                    groupingSeparator = ' '
                    decimalSeparator = ','
                }
                "DOT_COMMA" -> {
                    groupingSeparator = '.'
                    decimalSeparator = ','
                }
                else -> {
                    groupingSeparator = ','
                    decimalSeparator = '.'
                }
            }
        }
        val pattern = if (option.decimals == 0 || (amount % 1.0 == 0.0 && option.code == "MWK")) {
            "#,##0"
        } else {
            "#,##0.00"
        }
        val df = DecimalFormat(pattern, symbols)
        val absVal = kotlin.math.abs(amount)
        val prefix = if (amount < -0.004) "-" else ""
        return "$prefix${option.symbol} ${df.format(absVal)}"
    }

    fun formatCompactMoney(amount: Double, currencyCode: String = "MWK"): String {
        val option = CurrencyConfig.get(currencyCode)
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            abs >= 1_000_000 -> "${sign}${option.symbol} ${String.format(Locale.US, "%.1fM", abs / 1_000_000.0)}"
            abs >= 10_000 -> "${sign}${option.symbol} ${String.format(Locale.US, "%.0fK", abs / 1_000.0)}"
            else -> formatMoney(amount, currencyCode)
        }
    }

    fun formatRate(rate: Double): String {
        return if (rate % 1.0 == 0.0) "${rate.toInt()}%" else String.format(Locale.US, "%.2f%%", rate)
    }

    fun formatDate(timestamp: Long, pattern: String = activeDatePattern): String {
        return runCatching {
            SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
        }.getOrElse {
            SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun formatShortDate(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatDayLabel(timestamp: Long): String {
        val sdf = SimpleDateFormat("EEE", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatMonthLabel(timestamp: Long): String {
        val sdf = SimpleDateFormat("MMM", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    fun formatDateTime(timestamp: Long, pattern: String = activeDatePattern): String {
        return runCatching {
            SimpleDateFormat("$pattern, HH:mm", Locale.getDefault()).format(Date(timestamp))
        }.getOrElse {
            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(timestamp))
        }
    }

    fun formatFileTimestamp(timestamp: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
        return sdf.format(Date(timestamp))
    }

    fun startOfDay(timestamp: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun endOfDay(timestamp: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = timestamp
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis
    }

    fun daysAgoStart(daysAgo: Int): Long {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfMonth(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun parseDoubleSafe(raw: String): Double? {
        val cleaned = raw.trim().replace(",", ".")
            .let { s ->
                // Preserve multi-dot thousand separators safely
                if (s.count { it == '.' } > 1) s.replace(".", "") else s
            }
            .replace(" ", "")
        return raw.trim().replace(",", "").replace(" ", "").toDoubleOrNull() ?: cleaned.toDoubleOrNull()
    }

    fun parseIntSafe(raw: String): Int? {
        val cleaned = raw.trim().replace(",", "").replace(" ", "")
        return cleaned.toIntOrNull()
    }
}

object PinSecurity {
    private val random = SecureRandom()
    private const val PBKDF2_PREFIX = "pbkdf2_v1:"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val PBKDF2_KEY_BITS = 256

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        return runCatching {
            val saltBytes = salt.toByteArray(Charsets.UTF_8)
            val spec = PBEKeySpec(pin.toCharArray(), saltBytes, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val hash = factory.generateSecret(spec).encoded
            PBKDF2_PREFIX + hash.joinToString("") { "%02x".format(it) }
        }.getOrElse {
            val digest = MessageDigest.getInstance("SHA-256")
            val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
            digest.digest(input).joinToString("") { "%02x".format(it) }
        }
    }

    private fun legacySha256(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, salt: String, expectedHash: String): Boolean {
        if (salt.isBlank() || expectedHash.isBlank()) return false
        val actualHash = if (expectedHash.startsWith(PBKDF2_PREFIX)) {
            hashPin(pin, salt)
        } else {
            legacySha256(pin, salt)
        }
        return MessageDigest.isEqual(
            actualHash.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }
}
