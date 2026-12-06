package com.inkplan.handwriting.i18n

import java.util.Locale

enum class AppLanguage(val nativeLabel: String) {
    SYSTEM("跟随系统 / System"),
    ZH_CN("简体中文"),
    ZH_TW("繁體中文"),
    EN("English"),
    JA("日本語");

    fun resolve(locale: Locale = Locale.getDefault()): AppLanguage {
        if (this != SYSTEM) return this
        val lang = locale.language.lowercase(Locale.ROOT)
        val country = locale.country.uppercase(Locale.ROOT)
        val script = locale.script
        return when {
            lang == "ja" -> JA
            lang == "zh" && (script.equals("Hant", ignoreCase = true) || country in setOf("TW", "HK", "MO")) -> ZH_TW
            lang == "zh" -> ZH_CN
            else -> EN
        }
    }

    companion object {
        fun fromName(name: String?): AppLanguage =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}
