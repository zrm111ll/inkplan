package com.inkplan.handwriting.data

import android.content.Context
import com.inkplan.handwriting.i18n.AppLanguage

class PreferencesStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("inkplan_prefs", Context.MODE_PRIVATE)

    var darkTheme: Boolean
        get() = prefs.getBoolean(KEY_DARK_THEME, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK_THEME, value).apply()

    var ocrEngineMode: OcrEngineMode
        get() = OcrEngineMode.fromName(prefs.getString(KEY_OCR_ENGINE_MODE, null))
        set(value) = prefs.edit().putString(KEY_OCR_ENGINE_MODE, value.name).apply()

    var defaultEnhanceMode: PaperEnhanceMode
        get() = PaperEnhanceMode.fromName(prefs.getString(KEY_ENHANCE_MODE, null))
        set(value) = prefs.edit().putString(KEY_ENHANCE_MODE, value.name).apply()

    var appLanguage: AppLanguage
        get() = AppLanguage.fromName(prefs.getString(KEY_APP_LANGUAGE, null))
        set(value) = prefs.edit().putString(KEY_APP_LANGUAGE, value.name).apply()

    companion object {
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_OCR_ENGINE_MODE = "ocr_engine_mode"
        private const val KEY_ENHANCE_MODE = "default_enhance_mode"
        private const val KEY_APP_LANGUAGE = "app_language"
    }
}
