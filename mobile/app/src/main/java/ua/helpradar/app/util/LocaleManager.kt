package ua.helpradar.app.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

object LocaleManager {
    const val LANG_UK = "uk"
    const val LANG_EN = "en"

    private const val PREFS_NAME = "helpradar_locale_prefs"
    private const val KEY_LANGUAGE = "app_language"

    private val _currentLanguage = MutableStateFlow(normalizeLanguage(Locale.getDefault().language))
    val currentLanguage: StateFlow<String> = _currentLanguage.asStateFlow()

    fun setLanguage(context: Context, languageTag: String) {
        val normalized = normalizeLanguage(languageTag)
        val prefsContext = context.applicationContext ?: context
        prefsContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANGUAGE, normalized)
            .apply()
        Locale.setDefault(localeForTag(normalized))
        _currentLanguage.value = normalized
    }

    fun getSavedLanguage(context: Context): String? {
        val prefsContext = context.applicationContext ?: context
        val raw = prefsContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, null)
        return raw?.let(::normalizeLanguage)
    }

    fun wrapContext(base: Context, languageTag: String? = null): Context {
        val lang = languageTag?.let(::normalizeLanguage)
            ?: getSavedLanguage(base)
            ?: resolveSystemLanguage(base)
        _currentLanguage.value = lang
        val locale = localeForTag(lang)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLocales(LocaleList(locale))
        }
        return base.createConfigurationContext(config)
    }

    /**
     * Wraps an Activity context so Compose stringResource() and Context.getString() resolve
     * resources in [languageTag] while preserving Activity capabilities (such as startActivity).
     */
    fun createLocalizedWrapper(base: Context, languageTag: String): Context {
        val locale = localeForTag(languageTag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLocales(LocaleList(locale))
        }
        val localizedResources = base.createConfigurationContext(config).resources
        return LocalizedResourcesContextWrapper(base, localizedResources)
    }

    fun currentLocale(): Locale = localeForTag(_currentLanguage.value)

    fun localeForTag(languageTag: String): Locale = when (normalizeLanguage(languageTag)) {
        LANG_UK -> Locale.Builder().setLanguage("uk").setRegion("UA").build()
        else -> Locale.ENGLISH
    }

    fun normalizeLanguage(languageTag: String): String {
        val lower = languageTag.trim().lowercase(Locale.ROOT)
        return if (lower.startsWith("uk") || lower.startsWith("ua")) LANG_UK else LANG_EN
    }

    private fun resolveSystemLanguage(context: Context): String {
        val locale = context.resources.configuration.locales[0] ?: Locale.getDefault()
        return normalizeLanguage(locale.language)
    }

    private class LocalizedResourcesContextWrapper(
        base: Context,
        private val localizedResources: Resources
    ) : ContextWrapper(base) {
        override fun getResources(): Resources = localizedResources
    }
}
