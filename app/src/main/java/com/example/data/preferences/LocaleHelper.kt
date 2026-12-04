package com.example.data.preferences

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.example.data.model.AppLanguage
import java.util.Locale

object LocaleHelper {
    private const val PREFS_NAME = "app_locale_prefs"
    private const val KEY_LANGUAGE = "app_language"

    fun getSavedLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val code = prefs.getString(KEY_LANGUAGE, AppLanguage.ARABIC.code)
        return AppLanguage.entries.firstOrNull { it.code == code } ?: AppLanguage.ARABIC
    }

    fun saveLanguageSync(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, language.code)
            .commit()
    }

    fun wrapContext(base: Context): Context {
        val language = getSavedLanguage(base)
        val locale = Locale.forLanguageTag(language.code)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    fun applyLanguage(context: Context, language: AppLanguage) {
        saveLanguageSync(context, language)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val targetLocales = LocaleList.forLanguageTags(language.code)
            if (localeManager != null) {
                if (localeManager.applicationLocales != targetLocales) {
                    localeManager.applicationLocales = targetLocales
                }
            } else {
                (context as? Activity)?.recreate()
            }
        } else {
            (context as? Activity)?.recreate()
        }
    }
}
