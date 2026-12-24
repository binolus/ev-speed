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
    val language: AppLanguage = AppLanguage.ID,
    val batteryVoltage: Double = 72.0,
    val batteryAh: Double = 48.0,
    val avgWhPerKm: Double = 24.0,
    val lastSocPct: Int = 100,
    val electricityTariffIdr: Int = 1699,
    val speedoRefPanelKmh: Float = 0f,
    val speedoRefGpsKmh: Float = 0f,
    val inclinometerZeroDeg: Float = 0f,
    val autoUpdateNotifyEnabled: Boolean = true,
    val lastNotifiedVersion: String = "",
    val activeBikeId: Long = 1L,
    val autoPauseEnabled: Boolean = true,
    val autoPauseThresholdSec: Int = 10,
    val bikeSettingsMigrated: Boolean = false,
    val riderName: String = "Rider EV",
    val riderPhotoPath: String? = null,
    val gmapsHudEnabled: Boolean = true,
    val autoCalibrateWhKm: Boolean = true,
    val speedLimitKmh: Int = 0,
    val lowBatteryAlertPct: Int = 20,
    val smartKeepScreenOn: Boolean = true,
    val backupReminderEnabled: Boolean = true,
    val lastBackupAtMillis: Long = 0L,
    val firstInstallAtMillis: Long = 0L,
    val onboardingCompleted: Boolean = false,
    val showPanelSpeedoEstimate: Boolean = true,
    val showCockpitTrip: Boolean = true,
    val showCockpitDuration: Boolean = true,
    val showCockpitBattery: Boolean = true,
    val showCockpitRange: Boolean = true,
    val showCockpitAvgEfficiency: Boolean = true,
    val riderSimExpiryMillis: Long? = null,
    val petrolKmPerLiter: Double = DEFAULT_PETROL_KM_PER_LITER,
    val petrolPriceIdrPerLiter: Long = DEFAULT_PETROL_PRICE_IDR_PER_LITER,
    val chargingPresetsSeeded: Boolean = false
) {
    val batteryCapacityWh: Double
        get() = (batteryVoltage * batteryAh).coerceAtLeast(0.0)

    companion object {
        const val DEFAULT_GITHUB_REPO = "binolus/ev-speed"
        const val DEFAULT_PETROL_KM_PER_LITER = 45.0
        const val DEFAULT_PETROL_PRICE_IDR_PER_LITER = 10_000L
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
    private const val KEY_AVG_WH_PER_KM = "avg_wh_per_km"
    private const val KEY_LAST_SOC_PCT = "last_soc_pct"
    private const val KEY_TARIFF_IDR = "electricity_tariff_idr"
    private const val KEY_SPEEDO_PANEL_KMH = "speedo_ref_panel_kmh"
    private const val KEY_SPEEDO_GPS_KMH = "speedo_ref_gps_kmh"
    private const val KEY_INCLINOMETER_ZERO = "inclinometer_zero_deg"
    private const val KEY_AUTO_UPDATE_NOTIFY = "auto_update_notify_enabled"
    private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version"
    private const val KEY_ACTIVE_BIKE_ID = "active_bike_id"
    private const val KEY_AUTO_PAUSE_ENABLED = "auto_pause_enabled"
    private const val KEY_AUTO_PAUSE_THRESHOLD_SEC = "auto_pause_threshold_sec"
    private const val KEY_BIKE_SETTINGS_MIGRATED = "bike_settings_migrated"
    private const val KEY_RIDER_NAME = "rider_name"
    private const val KEY_RIDER_PHOTO_PATH = "rider_photo_path"
    private const val KEY_GMAPS_HUD_ENABLED = "gmaps_hud_enabled"
    private const val KEY_AUTO_CALIBRATE_WH_KM = "auto_calibrate_wh_km"
    private const val KEY_SPEED_LIMIT_KMH = "speed_limit_kmh"
    private const val KEY_LOW_BATTERY_ALERT_PCT = "low_battery_alert_pct"
    private const val KEY_SMART_KEEP_SCREEN_ON = "smart_keep_screen_on"
    private const val KEY_BACKUP_REMINDER_ENABLED = "backup_reminder_enabled"
    private const val KEY_LAST_BACKUP_AT_MILLIS = "last_backup_at_millis"
    private const val KEY_FIRST_INSTALL_AT_MILLIS = "first_install_at_millis"
    private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    private const val KEY_SHOW_PANEL_SPEEDO_ESTIMATE = "show_panel_speedo_estimate"
    private const val KEY_SHOW_COCKPIT_TRIP = "show_cockpit_trip"
    private const val KEY_SHOW_COCKPIT_DURATION = "show_cockpit_duration"
    private const val KEY_SHOW_COCKPIT_BATTERY = "show_cockpit_battery"
    private const val KEY_SHOW_COCKPIT_RANGE = "show_cockpit_range"
    private const val KEY_SHOW_COCKPIT_AVG_EFFICIENCY = "show_cockpit_avg_efficiency"
    private const val KEY_LAST_SERVICE_NOTIFY_MILLIS = "last_service_notify_millis"
    private const val KEY_RIDER_SIM_EXPIRY_MILLIS = "rider_sim_expiry_millis"
    private const val KEY_PETROL_KM_PER_LITER = "petrol_km_per_liter"
    private const val KEY_PETROL_PRICE_IDR_PER_LITER = "petrol_price_idr_per_liter"
    private const val KEY_CHARGING_PRESETS_SEEDED = "charging_presets_seeded"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    @Synchronized
    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp
        val storedFirstInstall = sp.getLong(KEY_FIRST_INSTALL_AT_MILLIS, 0L)
        val firstInstallAt = if (storedFirstInstall > 0L) {
            storedFirstInstall
        } else {
            val now = System.currentTimeMillis()
            sp.edit().putLong(KEY_FIRST_INSTALL_AT_MILLIS, now).apply()
            now
        }
        _settings.value = AppSettings(
            isDarkTheme = sp.getBoolean(KEY_DARK_THEME, true),
            baseOdometerKm = Double.fromBits(sp.getLong(KEY_BASE_ODOMETER, 0.0.toBits()))
                .let { if (it.isFinite() && it >= 0.0) it else 0.0 },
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
            avgWhPerKm = Double.fromBits(sp.getLong(KEY_AVG_WH_PER_KM, 24.0.toBits()))
                .let { if (it.isFinite() && it > 0.0) it else 24.0 },
            lastSocPct = sp.getInt(KEY_LAST_SOC_PCT, 100).coerceIn(0, 100),
            electricityTariffIdr = sp.getInt(KEY_TARIFF_IDR, 1699).coerceAtLeast(0),
            speedoRefPanelKmh = sp.getFloat(KEY_SPEEDO_PANEL_KMH, 0f)
                .let { if (it.isFinite() && it >= 0f) it else 0f },
            speedoRefGpsKmh = sp.getFloat(KEY_SPEEDO_GPS_KMH, 0f)
                .let { if (it.isFinite() && it >= 0f) it else 0f },
            inclinometerZeroDeg = sp.getFloat(KEY_INCLINOMETER_ZERO, 0f)
                .let { if (it.isFinite()) it else 0f },
            autoUpdateNotifyEnabled = sp.getBoolean(KEY_AUTO_UPDATE_NOTIFY, true),
            lastNotifiedVersion = sp.getString(KEY_LAST_NOTIFIED_VERSION, "").orEmpty(),
            activeBikeId = sp.getLong(KEY_ACTIVE_BIKE_ID, 1L).coerceAtLeast(1L),
            autoPauseEnabled = sp.getBoolean(KEY_AUTO_PAUSE_ENABLED, true),
            autoPauseThresholdSec = sp.getInt(KEY_AUTO_PAUSE_THRESHOLD_SEC, 10).coerceIn(3, 120),
            bikeSettingsMigrated = sp.getBoolean(KEY_BIKE_SETTINGS_MIGRATED, false),
            riderName = sp.getString(KEY_RIDER_NAME, "Rider EV")?.trim().takeIf { !it.isNullOrEmpty() } ?: "Rider EV",
            riderPhotoPath = sp.getString(KEY_RIDER_PHOTO_PATH, null)?.takeIf { it.isNotBlank() },
            gmapsHudEnabled = sp.getBoolean(KEY_GMAPS_HUD_ENABLED, true),
            autoCalibrateWhKm = sp.getBoolean(KEY_AUTO_CALIBRATE_WH_KM, true),
            speedLimitKmh = sp.getInt(KEY_SPEED_LIMIT_KMH, 0).coerceIn(0, 150),
            lowBatteryAlertPct = sp.getInt(KEY_LOW_BATTERY_ALERT_PCT, 20).coerceIn(0, 50),
            smartKeepScreenOn = sp.getBoolean(KEY_SMART_KEEP_SCREEN_ON, true),
            backupReminderEnabled = sp.getBoolean(KEY_BACKUP_REMINDER_ENABLED, true),
            lastBackupAtMillis = sp.getLong(KEY_LAST_BACKUP_AT_MILLIS, 0L).coerceAtLeast(0L),
            firstInstallAtMillis = firstInstallAt,
            onboardingCompleted = sp.getBoolean(
                KEY_ONBOARDING_COMPLETED,
                sp.getBoolean(KEY_EV_ITEMS_SEEDED, false) || sp.getBoolean(KEY_BIKE_SETTINGS_MIGRATED, false)
            ),
            showPanelSpeedoEstimate = sp.getBoolean(KEY_SHOW_PANEL_SPEEDO_ESTIMATE, true),
            showCockpitTrip = sp.getBoolean(KEY_SHOW_COCKPIT_TRIP, true),
            showCockpitDuration = sp.getBoolean(KEY_SHOW_COCKPIT_DURATION, true),
            showCockpitBattery = sp.getBoolean(KEY_SHOW_COCKPIT_BATTERY, true),
            showCockpitRange = sp.getBoolean(KEY_SHOW_COCKPIT_RANGE, true),
            showCockpitAvgEfficiency = sp.getBoolean(KEY_SHOW_COCKPIT_AVG_EFFICIENCY, true),
            riderSimExpiryMillis = sp.getLong(KEY_RIDER_SIM_EXPIRY_MILLIS, 0L).takeIf { it > 0L },
            petrolKmPerLiter = Double.fromBits(
                sp.getLong(KEY_PETROL_KM_PER_LITER, AppSettings.DEFAULT_PETROL_KM_PER_LITER.toBits())
            ).let { if (it.isFinite() && it in 5.0..200.0) it else AppSettings.DEFAULT_PETROL_KM_PER_LITER },
            petrolPriceIdrPerLiter = sp.getLong(
                KEY_PETROL_PRICE_IDR_PER_LITER,
                AppSettings.DEFAULT_PETROL_PRICE_IDR_PER_LITER
            ).let { if (it in 1_000L..100_000L) it else AppSettings.DEFAULT_PETROL_PRICE_IDR_PER_LITER },
            chargingPresetsSeeded = sp.getBoolean(KEY_CHARGING_PRESETS_SEEDED, false)
        )
    }

    fun setDarkTheme(isDark: Boolean) {
        prefs?.edit()?.putBoolean(KEY_DARK_THEME, isDark)?.apply()
        _settings.update { it.copy(isDarkTheme = isDark) }
    }

    fun setBaseOdometerKm(km: Double) {
        val safe = if (km.isFinite()) km.coerceAtLeast(0.0) else 0.0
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
        val safeV = if (voltage.isFinite()) voltage.coerceIn(12.0, 200.0) else 72.0
        val safeAh = if (ah.isFinite()) ah.coerceIn(1.0, 500.0) else 48.0
        prefs?.edit()
            ?.putLong(KEY_BATTERY_VOLTAGE, safeV.toRawBits())
            ?.putLong(KEY_BATTERY_AH, safeAh.toRawBits())
            ?.apply()
        _settings.update { it.copy(batteryVoltage = safeV, batteryAh = safeAh) }
    }

    fun setAvgWhPerKm(whPerKm: Double) {
        val safe = if (whPerKm.isFinite()) whPerKm.coerceIn(5.0, 120.0) else 24.0
        prefs?.edit()?.putLong(KEY_AVG_WH_PER_KM, safe.toRawBits())?.apply()
        _settings.update { it.copy(avgWhPerKm = safe) }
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
        val safePanel = if (panelKmh.isFinite()) panelKmh.coerceAtLeast(0f) else 0f
        val safeGps = if (gpsKmh.isFinite()) gpsKmh.coerceAtLeast(0f) else 0f
        prefs?.edit()
            ?.putFloat(KEY_SPEEDO_PANEL_KMH, safePanel)
            ?.putFloat(KEY_SPEEDO_GPS_KMH, safeGps)
            ?.apply()
        _settings.update {
            it.copy(speedoRefPanelKmh = safePanel, speedoRefGpsKmh = safeGps)
        }
    }

    fun setInclinometerZeroDeg(zeroDeg: Float) {
        val safe = if (zeroDeg.isFinite()) zeroDeg else 0f
        prefs?.edit()?.putFloat(KEY_INCLINOMETER_ZERO, safe)?.apply()
        _settings.update { it.copy(inclinometerZeroDeg = safe) }
    }

    fun setAutoUpdateNotifyEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_AUTO_UPDATE_NOTIFY, enabled)?.apply()
        _settings.update { it.copy(autoUpdateNotifyEnabled = enabled) }
    }

    fun setLastNotifiedVersion(tag: String) {
        prefs?.edit()?.putString(KEY_LAST_NOTIFIED_VERSION, tag)?.apply()
        _settings.update { it.copy(lastNotifiedVersion = tag) }
    }

    fun setActiveBikeId(bikeId: Long) {
        val safe = bikeId.coerceAtLeast(1L)
        prefs?.edit()?.putLong(KEY_ACTIVE_BIKE_ID, safe)?.apply()
        _settings.update { it.copy(activeBikeId = safe) }
    }

    fun setAutoPause(enabled: Boolean, thresholdSec: Int) {
        val safeThreshold = thresholdSec.coerceIn(3, 120)
        prefs?.edit()
            ?.putBoolean(KEY_AUTO_PAUSE_ENABLED, enabled)
            ?.putInt(KEY_AUTO_PAUSE_THRESHOLD_SEC, safeThreshold)
            ?.apply()
        _settings.update {
            it.copy(autoPauseEnabled = enabled, autoPauseThresholdSec = safeThreshold)
        }
    }

    fun markBikeSettingsMigrated() {
        prefs?.edit()?.putBoolean(KEY_BIKE_SETTINGS_MIGRATED, true)?.apply()
        _settings.update { it.copy(bikeSettingsMigrated = true) }
    }

    fun markEvItemsSeeded() {
        prefs?.edit()?.putBoolean(KEY_EV_ITEMS_SEEDED, true)?.apply()
        _settings.update { it.copy(evItemsSeeded = true) }
    }

    fun setRiderName(name: String) {
        val clean = name.trim().ifEmpty { "Rider EV" }
        prefs?.edit()?.putString(KEY_RIDER_NAME, clean)?.apply()
        _settings.update { it.copy(riderName = clean) }
    }

    fun setRiderPhotoPath(path: String?) {
        val clean = path?.takeIf { it.isNotBlank() }
        prefs?.edit()?.putString(KEY_RIDER_PHOTO_PATH, clean)?.apply()
        _settings.update { it.copy(riderPhotoPath = clean) }
    }

    fun setGmapsHudEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_GMAPS_HUD_ENABLED, enabled)?.apply()
        _settings.update { it.copy(gmapsHudEnabled = enabled) }
    }

    fun setAutoCalibrateWhKm(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_AUTO_CALIBRATE_WH_KM, enabled)?.apply()
        _settings.update { it.copy(autoCalibrateWhKm = enabled) }
    }

    fun setSpeedLimitKmh(limitKmh: Int) {
        val safe = limitKmh.coerceIn(0, 150)
        prefs?.edit()?.putInt(KEY_SPEED_LIMIT_KMH, safe)?.apply()
        _settings.update { it.copy(speedLimitKmh = safe) }
    }

    fun setLowBatteryAlertPct(pct: Int) {
        val safe = pct.coerceIn(0, 50)
        prefs?.edit()?.putInt(KEY_LOW_BATTERY_ALERT_PCT, safe)?.apply()
        _settings.update { it.copy(lowBatteryAlertPct = safe) }
    }

    fun setSmartKeepScreenOn(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_SMART_KEEP_SCREEN_ON, enabled)?.apply()
        _settings.update { it.copy(smartKeepScreenOn = enabled) }
    }

    fun setBackupReminderEnabled(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_BACKUP_REMINDER_ENABLED, enabled)?.apply()
        _settings.update { it.copy(backupReminderEnabled = enabled) }
    }

    fun setLastBackupAtMillis(millis: Long) {
        val safe = millis.coerceAtLeast(0L)
        prefs?.edit()?.putLong(KEY_LAST_BACKUP_AT_MILLIS, safe)?.apply()
        _settings.update { it.copy(lastBackupAtMillis = safe) }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        prefs?.edit()?.putBoolean(KEY_ONBOARDING_COMPLETED, completed)?.apply()
        _settings.update { it.copy(onboardingCompleted = completed) }
    }

    fun setShowPanelSpeedoEstimate(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_SHOW_PANEL_SPEEDO_ESTIMATE, enabled)?.apply()
        _settings.update { it.copy(showPanelSpeedoEstimate = enabled) }
    }

    fun setShowCockpitTrip(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_SHOW_COCKPIT_TRIP, enabled)?.apply()
        _settings.update { it.copy(showCockpitTrip = enabled) }
    }

    fun setShowCockpitDuration(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_SHOW_COCKPIT_DURATION, enabled)?.apply()
        _settings.update { it.copy(showCockpitDuration = enabled) }
    }

    fun setShowCockpitBattery(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_SHOW_COCKPIT_BATTERY, enabled)?.apply()
        _settings.update { it.copy(showCockpitBattery = enabled) }
    }

    fun setShowCockpitRange(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_SHOW_COCKPIT_RANGE, enabled)?.apply()
        _settings.update { it.copy(showCockpitRange = enabled) }
    }

    fun setShowCockpitAvgEfficiency(enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_SHOW_COCKPIT_AVG_EFFICIENCY, enabled)?.apply()
        _settings.update { it.copy(showCockpitAvgEfficiency = enabled) }
    }

    fun setRiderSimExpiryMillis(millis: Long?) {
        val safe = millis?.takeIf { it > 0L }
        if (safe != null) {
            prefs?.edit()?.putLong(KEY_RIDER_SIM_EXPIRY_MILLIS, safe)?.apply()
        } else {
            prefs?.edit()?.remove(KEY_RIDER_SIM_EXPIRY_MILLIS)?.apply()
        }
        _settings.update { it.copy(riderSimExpiryMillis = safe) }
    }

    fun setPetrolBaseline(kmPerLiter: Double, priceIdrPerLiter: Long) {
        val safeKmL = if (kmPerLiter.isFinite()) kmPerLiter.coerceIn(5.0, 200.0) else AppSettings.DEFAULT_PETROL_KM_PER_LITER
        val safePrice = priceIdrPerLiter.coerceIn(1_000L, 100_000L)
        prefs?.edit()
            ?.putLong(KEY_PETROL_KM_PER_LITER, safeKmL.toRawBits())
            ?.putLong(KEY_PETROL_PRICE_IDR_PER_LITER, safePrice)
            ?.apply()
        _settings.update {
            it.copy(
                petrolKmPerLiter = safeKmL,
                petrolPriceIdrPerLiter = safePrice
            )
        }
    }

    fun markChargingPresetsSeeded() {
        prefs?.edit()?.putBoolean(KEY_CHARGING_PRESETS_SEEDED, true)?.apply()
        _settings.update { it.copy(chargingPresetsSeeded = true) }
    }

    fun getLastServiceNotifyMillis(): Long {
        return prefs?.getLong(KEY_LAST_SERVICE_NOTIFY_MILLIS, 0L)?.coerceAtLeast(0L) ?: 0L
    }

    fun setLastServiceNotifyMillis(millis: Long) {
        prefs?.edit()?.putLong(KEY_LAST_SERVICE_NOTIFY_MILLIS, millis.coerceAtLeast(0L))?.apply()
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
