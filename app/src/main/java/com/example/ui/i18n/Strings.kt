package com.example.ui.i18n

object Strings {
    val supportedLanguages: List<LanguageOption> = listOf(
        // International (10)
        LanguageOption("en", "English", "English", "International"),
        LanguageOption("fr", "Français", "French", "International"),
        LanguageOption("pt", "Português", "Portuguese", "International"),
        LanguageOption("es", "Español", "Spanish", "International"),
        LanguageOption("ar", "العربية", "Arabic", "International", isRtl = true),
        LanguageOption("de", "Deutsch", "German", "International"),
        LanguageOption("zh", "中文", "Chinese", "International"),
        LanguageOption("hi", "हिन्दी", "Hindi", "International"),
        LanguageOption("it", "Italiano", "Italian", "International"),
        LanguageOption("ru", "Русский", "Russian", "International"),
        // African (17)
        LanguageOption("ny", "Chichewa", "Chichewa", "African"),
        LanguageOption("yao", "Chiyao", "Chiyao", "African"),
        LanguageOption("tum", "Chitumbuka", "Tumbuka", "African"),
        LanguageOption("sw", "Kiswahili", "Swahili", "African"),
        LanguageOption("ha", "Hausa", "Hausa", "African"),
        LanguageOption("yo", "Yorùbá", "Yoruba", "African"),
        LanguageOption("ig", "Igbo", "Igbo", "African"),
        LanguageOption("zu", "isiZulu", "Zulu", "African"),
        LanguageOption("xh", "isiXhosa", "Xhosa", "African"),
        LanguageOption("af", "Afrikaans", "Afrikaans", "African"),
        LanguageOption("sn", "chiShona", "Shona", "African"),
        LanguageOption("rw", "Kinyarwanda", "Kinyarwanda", "African"),
        LanguageOption("lg", "Luganda", "Luganda", "African"),
        LanguageOption("am", "አማርኛ", "Amharic", "African"),
        LanguageOption("so", "Soomaali", "Somali", "African"),
        LanguageOption("st", "Sesotho", "Sesotho", "African"),
        LanguageOption("tn", "Setswana", "Setswana", "African")
    )

    private val packs: Map<String, AppStrings> = mapOf(
        "en" to InternationalStrings.english,
        "fr" to InternationalStrings.french,
        "pt" to InternationalStrings.portuguese,
        "es" to InternationalStrings.spanish,
        "ar" to InternationalStrings.arabic,
        "de" to InternationalStrings.german,
        "zh" to InternationalStrings.chinese,
        "hi" to InternationalStrings.hindi,
        "it" to InternationalStrings.italian,
        "ru" to InternationalStrings.russian,
        "ny" to AfricanStrings.chichewa,
        "yao" to AfricanStrings.chiyao,
        "tum" to AfricanStrings.tumbuka,
        "sw" to AfricanStrings.swahili,
        "ha" to AfricanStrings.hausa,
        "yo" to AfricanStrings.yoruba,
        "ig" to AfricanStrings.igbo,
        "zu" to AfricanStrings.zulu,
        "xh" to AfricanStrings.xhosa,
        "af" to AfricanStrings.afrikaans,
        "sn" to AfricanStrings.shona,
        "rw" to AfricanStrings.kinyarwanda,
        "lg" to AfricanStrings.luganda,
        "am" to AfricanStrings.amharic,
        "so" to AfricanStrings.somali,
        "st" to AfricanStrings.sesotho,
        "tn" to AfricanStrings.setswana
    )

    fun optionFor(code: String): LanguageOption {
        return supportedLanguages.firstOrNull { it.code == code } ?: supportedLanguages.first()
    }

    fun isRtl(code: String): Boolean {
        return optionFor(code).isRtl
    }

    fun forLanguage(code: String): AppStrings {
        return packs[code] ?: InternationalStrings.english
    }
}
