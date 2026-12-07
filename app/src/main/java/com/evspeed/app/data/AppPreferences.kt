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

enum class RideMode(val code: String, val whPerKm: Double) {
    ECO("eco", 21.6),
    NORMAL("normal", 24.0),
    SPORT("sport", 30.0);

    companion object {
        fun fromCode(code: String?): RideMode {
            return entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: NORMAL
        }
    }
}

data class AppSettings(
    val isDarkTheme: Boolean = true,
    val baseOdometerKm: Double = 0.0,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val evItemsSeeded: Boolean = false,
    val language: AppLanguage = AppLanguage.ID,
    val batteryVoltage: Double = 72.0,
    val batteryAh: Double = 48.0,
    val rideMode: RideMode = RideMode.NORMAL,
    val lastSocPct: Int = 100,
    val electricityTariffIdr: Int = 1699,
    val speedoRefPanelKmh: Float = 0f,
    val speedoRefGpsKmh: Float = 0f,
    val inclinometerZeroDeg: Float = 0f,
    val autoUpdateNotifyEnabled: Boolean = true,
    val lastNotifiedVersion: String = ""
) {
    val batteryCapacityWh: Double
        get() = (batteryVoltage * batteryAh).coerceAtLeast(0.0)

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
    private const val KEY_BATTERY_VOLTAGE = "battery_voltage"
    private const val KEY_BATTERY_AH = "battery_ah"
    private const val KEY_RIDE_MODE = "ride_mode"
    private const val KEY_LAST_SOC_PCT = "last_soc_pct"
    private const val KEY_TARIFF_IDR = "electricity_tariff_idr"
    private const val KEY_SPEEDO_PANEL_KMH = "speedo_ref_panel_kmh"
    private const val KEY_SPEEDO_GPS_KMH = "speedo_ref_gps_kmh"
    private const val KEY_INCLINOMETER_ZERO = "inclinometer_zero_deg"
    private const val KEY_AUTO_UPDATE_NOTIFY = "auto_update_notify_enabled"
    private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version"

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
            language = AppLanguage.fromCode(sp.getString(KEY_LANGUAGE, AppLanguage.ID.code)),
            batteryVoltage = Double.fromBits(sp.getLong(KEY_BATTERY_VOLTAGE, 72.0.toBits()))
                .let { if (it.isFinite() && it > 0.0) it else 72.0 },
            batteryAh = Double.fromBits(sp.getLong(KEY_BATTERY_AH, 48.0.toBits()))
                .let { if (it.isFinite() && it > 0.0) it else 48.0 },
            rideMode = RideMode.fromCode(sp.getString(KEY_RIDE_MODE, RideMode.NORMAL.code)),
            lastSocPct = sp.getInt(KEY_LAST_SOC_PCT, 100).coerceIn(0, 100),
            electricityTariffIdr = sp.getInt(KEY_TARIFF_IDR, 1699).coerceAtLeast(0),
            speedoRefPanelKmh = sp.getFloat(KEY_SPEEDO_PANEL_KMH, 0f).coerceAtLeast(0f),
            speedoRefGpsKmh = sp.getFloat(KEY_SPEEDO_GPS_KMH, 0f).coerceAtLeast(0f),
            inclinometerZeroDeg = sp.getFloat(KEY_INCLINOMETER_ZERO, 0f),
            autoUpdateNotifyEnabled = sp.getBoolean(KEY_AUTO_UPDATE_NOTIFY, true),
            lastNotifiedVersion = sp.getString(KEY_LAST_NOTIFIED_VERSION, "").orEmpty()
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

    fun setBatterySpec(voltage: Double, ah: Double) {
        val safeV = voltage.coerceIn(12.0, 200.0)
        val safeAh = ah.coerceIn(1.0, 500.0)
        prefs?.edit()
            ?.putLong(KEY_BATTERY_VOLTAGE, safeV.toRawBits())
            ?.putLong(KEY_BATTERY_AH, safeAh.toRawBits())
            ?.apply()
        _settings.update { it.copy(batteryVoltage = safeV, batteryAh = safeAh) }
    }

    fun setRideMode(mode: RideMode) {
        prefs?.edit()?.putString(KEY_RIDE_MODE, mode.code)?.apply()
        _settings.update { it.copy(rideMode = mode) }
    }

    fun setLastSocPct(socPct: Int) {
        val safe = socPct.coerceIn(0, 100)
        prefs?.edit()?.putInt(KEY_LAST_SOC_PCT, safe)?.apply()
        _settings.update { it.copy(lastSocPct = safe) }
    }

    fun setElectricityTariffIdr(tariff: Int) {
        val safe = tariff.coerceAtLeast(0)
        prefs?.edit()?.putInt(KEY_TARIFF_IDR, safe)?.apply()
        _settings.update { it.copy(electricityTariffIdr = safe) }
    }

    fun setSpeedoCalibration(panelKmh: Float, gpsKmh: Float) {
        val safePanel = panelKmh.coerceAtLeast(0f)
        val safeGps = gpsKmh.coerceAtLeast(0f)
        prefs?.edit()
            ?.putFloat(KEY_SPEEDO_PANEL_KMH, safePanel)
            ?.putFloat(KEY_SPEEDO_GPS_KMH, safeGps)
            ?.apply()
        _settings.update {
            it.copy(speedoRefPanelKmh = safePanel, speedoRefGpsKmh = safeGps)
        }
    }

    fun setInclinometerZeroDeg(zeroDeg: Float) {
        prefs?.edit()?.putFloat(KEY_INCLINOMETER_ZERO, zeroDeg)?.apply()
        _settings.update { it.copy(inclinometerZeroDeg = zeroDeg) }
    }

    fun setAutoUpdateNotifyEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_AUTO_UPDATE_NOTIFY, enabled)?.apply()
        _settings.update { it.copy(autoUpdateNotifyEnabled = enabled) }
    }

    fun setLastNotifiedVersion(tag: String) {
        prefs?.edit()?.putString(KEY_LAST_NOTIFIED_VERSION, tag)?.apply()
        _settings.update { it.copy(lastNotifiedVersion = tag) }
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
