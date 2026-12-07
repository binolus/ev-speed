package com.evspeed.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AppLanguage(val code: String) {
    ID("id"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: ID
        }
    }
}

data class AppSettings(
    val isDarkTheme: Boolean = true,
    val baseOdometerKm: Double = 0.0,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val evItemsSeeded: Boolean = false,
    val language: AppLanguage = AppLanguage.ID
) {
    companion object {
        const val DEFAULT_GITHUB_REPO = "binolus/ev-speed"
    }
}

object AppPreferences {
    private const val PREFS_NAME = "ev_speed_prefs"
    private const val KEY_DARK_THEME = "is_dark_theme"
    private const val KEY_BASE_ODOMETER = "base_odometer_km"
    private const val KEY_GITHUB_REPO = "github_repo"
    private const val KEY_EV_ITEMS_SEEDED = "ev_items_seeded"
    private const val KEY_LANGUAGE = "app_language"

    private var prefs: SharedPreferences? = null

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        _settings.value = AppSettings(
            isDarkTheme = sp.getBoolean(KEY_DARK_THEME, true),
            baseOdometerKm = Double.fromBits(sp.getLong(KEY_BASE_ODOMETER, 0.0.toBits())).coerceAtLeast(0.0),
            githubRepo = sp.getString(KEY_GITHUB_REPO, AppSettings.DEFAULT_GITHUB_REPO)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: AppSettings.DEFAULT_GITHUB_REPO,
            evItemsSeeded = sp.getBoolean(KEY_EV_ITEMS_SEEDED, false),
            language = AppLanguage.fromCode(sp.getString(KEY_LANGUAGE, AppLanguage.ID.code))
        )
    }

    fun setDarkTheme(isDark: Boolean) {
        prefs?.edit()?.putBoolean(KEY_DARK_THEME, isDark)?.apply()
        _settings.update { it.copy(isDarkTheme = isDark) }
    }

    fun setBaseOdometerKm(km: Double) {
        val safe = km.coerceAtLeast(0.0)
        prefs?.edit()?.putLong(KEY_BASE_ODOMETER, safe.toRawBits())?.apply()
        _settings.update { it.copy(baseOdometerKm = safe) }
    }

    fun setGithubRepo(repo: String) {
        val clean = normalizeGithubRepo(repo)
        prefs?.edit()?.putString(KEY_GITHUB_REPO, clean)?.apply()
        _settings.update { it.copy(githubRepo = clean) }
    }

    fun setLanguage(language: AppLanguage) {
        prefs?.edit()?.putString(KEY_LANGUAGE, language.code)?.apply()
        _settings.update { it.copy(language = language) }
    }

    fun markEvItemsSeeded() {
        prefs?.edit()?.putBoolean(KEY_EV_ITEMS_SEEDED, true)?.apply()
        _settings.update { it.copy(evItemsSeeded = true) }
    }

    internal fun normalizeGithubRepo(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removeSuffix(".git")
            .trim('/')
        return trimmed.ifEmpty { AppSettings.DEFAULT_GITHUB_REPO }
    }
}
