package com.evspeed.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.BuildConfig
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.update.ChangelogBadgeType
import com.evspeed.app.update.ChangelogEntry
import com.evspeed.app.update.OnlineChangelogFetcher
import com.evspeed.app.update.ReleaseChangelog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangelogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val fallbackReleases = remember(settings.language) { buildChangelogData(settings.language) }
    var releases by remember(fallbackReleases) { mutableStateOf(fallbackReleases) }
    var isRefreshing by remember { mutableStateOf(true) }
    var fetchFailed by remember { mutableStateOf(false) }
    var showingOnlineEnglish by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(settings.githubRepo, settings.language, refreshTrigger) {
        isRefreshing = true
        fetchFailed = false
        val cached = withContext(Dispatchers.IO) {
            OnlineChangelogFetcher.loadCached(context)
        }
        val fetched = OnlineChangelogFetcher.fetchAndCache(context, settings.githubRepo)
        if (fetched.isNotEmpty()) {
            releases = fetched
            showingOnlineEnglish = settings.language == AppLanguage.ID
        } else if (cached.isNotEmpty()) {
            releases = cached
            fetchFailed = true
            showingOnlineEnglish = settings.language == AppLanguage.ID
        } else {
            releases = fallbackReleases
            fetchFailed = true
            showingOnlineEnglish = false
        }
        isRefreshing = false
    }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = strings.changelogTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backContentDesc,
                            tint = palette.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.textPrimary
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
        ) {
            if (isRefreshing) {
                item(key = "loading_indicator") {
                    LinearProgressIndicator(
                        color = palette.accent,
                        trackColor = palette.surface,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            if (!isRefreshing && (fetchFailed || showingOnlineEnglish)) {
                item(key = "changelog_notice") {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = palette.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (fetchFailed) strings.offlineCachedHint else strings.englishNotesNotice,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            if (fetchFailed) {
                                TextButton(onClick = { refreshTrigger++ }) {
                                    Text(strings.retryAction, color = palette.accentText)
                                }
                            }
                        }
                    }
                }
            }
            itemsIndexed(releases, key = { index, rel -> "${index}_${rel.version}" }) { _, rel ->
                val isInstalled = rel.version == BuildConfig.VERSION_NAME
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.accent)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "v${rel.version}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.onAccent
                                )
                            }
                            if (isInstalled) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(palette.background)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = strings.installedBadge,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.success
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = palette.border, thickness = 1.dp)

                        rel.items.forEach { entry ->
                            ChangelogItemRow(entry = entry)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChangelogItemRow(entry: ChangelogEntry) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val (label, badgeColor) = when (entry.type) {
        ChangelogBadgeType.NEW -> strings.badgeNew to palette.accentText
        ChangelogBadgeType.FIX -> strings.badgeFix to palette.success
        ChangelogBadgeType.IMPROVEMENT -> strings.badgeImprovement to palette.warning
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.background)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeColor
                )
            }
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
        }
        Text(
            text = entry.description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
    }
}

private fun buildChangelogData(language: AppLanguage): List<ReleaseChangelog> {
    if (language == AppLanguage.EN) {
        return listOf(
            ReleaseChangelog(
                version = "1.4.8",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.FIX, "Android Auto / AARE Day-Night Auto-Sync", "AARE cockpit now follows the host Day/Night mode automatically across tunnels via onCarConfigurationChanged, while keeping the Sun/Moon button as an in-session manual override."),
                    ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Log Charging Default Start Battery", "Start Battery (%) and initial estimated kWh in Log Charging Session now default to the active bike's last known SOC instead of 25%.")
                )
            ),
            ReleaseChangelog(
                version = "1.4.7",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "1% Stepper in Charge-Time Calculator", "Changed Current Battery -/+ buttons in Charge-Time Calculator from 5% to 1% increments for exact SOC input.")
                )
            ),
            ReleaseChangelog(
                version = "1.4.6",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Trip Start-End Time & Per-Trip Wh/km", "History rows and Trip Detail now display exact start-to-end times (HH:mm–HH:mm) and each trip's actual 1-decimal Wh/km computed from its own SOC drop and distance.")
                )
            ),
            ReleaseChangelog(
                version = "1.4.5",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.NEW, "Charging Analytics & Smart-Plug Efficiency", "Added This Month/All Time charging summary with avg Rp/kWh, wall-to-battery efficiency, charging loss estimate, and editable petrol comparison baseline."),
                    ChangelogEntry(ChangelogBadgeType.NEW, "Editable Charging Presets & Odometer Display", "Added quick-pick tariff & location presets (Home PLN, Office Free, SPKLU) without overwriting the global PLN tariff, plus odometer on each charging log row."),
                    ChangelogEntry(ChangelogBadgeType.NEW, "Battery Cycles (EFC) & Charge-Time Calculator", "Added per-bike battery chemistry, rated cycles, initial cycles, charger wattage, EFC/SOH estimate card, and in-screen charge-time estimator (no background alarms).")
                )
            ),
            ReleaseChangelog(
                version = "1.4.4",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Cross-Tab UI/UX Cleanup & Contrast", "Added WCAG AA text contrast tokens, restructured Settings into 5 clear groups, raised tap targets, and improved dark-mode map dimming."),
                    ChangelogEntry(ChangelogBadgeType.FIX, "Validation & Data Integrity Fixes", "Hardened numeric validation, multi-bike sync, service log parent reconciliation, Wh/km double-blend guard, and rider-level SIM expiry.")
                )
            ),
            ReleaseChangelog(
                version = "1.4.3",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "AARE Top Alignment & 1% Wh/km Calibration", "Aligned AARE header horizontally with ActionStrip buttons and lowered Wh/km calibration threshold to 1%."),
                    ChangelogEntry(ChangelogBadgeType.NEW, "EV Analytics & Maintenance Upgrades", "Added This Month/All Time filter, distance-based EV cost, 2x2 KPI grid, CO₂ avoided, Service Cost summary, inline Edit, and avg charging power.")
                )
            ),
            ReleaseChangelog(
                version = "1.4.2",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.FIX, "Idle Background GPS Drain Fix", "Released phone and AARE passive GPS callers when idle or backgrounded while keeping active trip recording uninterrupted.")
                )
            ),
            ReleaseChangelog(
                version = "1.4.1",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Stability, Performance & R8 Shrinking", "Shipped v1.4.0/v1.4.1 reliability fixes, Room v6 indices, R8 shrinking (APK ~2.2 MB), Tesla 4.dp consistency, and zero-alloc AARE Canvas.")
                )
            ),
            ReleaseChangelog(
                version = "1.3.4",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.FIX, "AARE NavigationTemplate Crash & UX Upgrade", "Fixed ActionStrip crash, added vector maneuver arrows, Start SOC screen, and Post-Trip Sync screen on AARE.")
                )
            ),
            ReleaseChangelog(
                version = "1.3.3",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.NEW, "AARE Android Auto Cockpit & 1% Steppers", "Added CarAppService Cockpit for Android Auto/AARE, fixed History 100% SOC chip wrapping, and added -/+ 1% SOC stepper buttons.")
                )
            ),
            ReleaseChangelog(
                version = "1.3.2",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.NEW, "Online Auto-Syncing Changelog", "Added live Release Notes sync from GitHub with offline caching and fixed Cockpit footer clipping.")
                )
            ),
            ReleaseChangelog(
                version = "1.3.1",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.FIX, "VerifyError Hotfix & 403 Update Fallback", "Converted AppStrings to interface to avoid ART 255-parameter limit and added non-API GitHub update fallback.")
                )
            ),
            ReleaseChangelog(
                version = "1.3.0",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.NEW, "Cockpit Toggles, Merge Restore & Links", "Added modular Cockpit toggles, Auto-Pause touch-to-wake brightness, Merge/Replace restore, and Settings repo/website links.")
                )
            ),
            ReleaseChangelog(
                version = "1.2.2",
                items = listOf(
                    ChangelogEntry(ChangelogBadgeType.FIX, "Bugfix & Stability Release", "Resolved 18 bugs across Android 14+ Quick Tile crashes, GPS filtering, multi-bike integrity, backup handling, and HUD parsing.")
                )
            ),
            ReleaseChangelog(
                version = "1.2.1",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "Vela Maps Live HUD Parsing & Auto-Sync",
                        "Fixed parsing for Vela Maps drive notifications (In 175 m · Turn right and Arrive HH.mm ETA) so turn arrows and remaining distance render cleanly, and added active HUD sync when returning to Cockpit."
                    )
                )
            ),
            ReleaseChangelog(
                version = "1.2.0",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Vela Maps Navigation HUD Support",
                        "Added live Cockpit turn-by-turn HUD support for Vela Maps (app.vela) alongside Google Maps, making de-Googled / AARE setups work seamlessly."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "Trip Detail Battery Sync & -/+ Controls",
                        "Fixed battery calibration editing in Trip Detail so exact zero-drop values (e.g. 86% -> 86%) can be confirmed with -/+ 1% buttons and an always-visible Save button."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Edit Total Bike Odometer in Trip Detail",
                        "Added a quick Total EV Odometer editor card directly inside Trip Detail."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.IMPROVEMENT,
                        "Average Speed in History List",
                        "Replaced the Top Speed chip on History trip rows with Average Speed (Avg km/h)."
                    )
                )
            ),
            ReleaseChangelog(
                version = "1.1.1",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.IMPROVEMENT,
                        "Smart Distance-Weighted Wh/km Calibration",
                        "Post-trip auto-calibration now blends each trip's actual efficiency with your motorcycle's existing baseline weighted by trip distance so range estimates get steadier and more accurate over time."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.IMPROVEMENT,
                        "Cleaner History Tab Layout",
                        "Grouped daily trips inside structured cards labeled Trip #N with start time, a compact 1-line destination, unified Riwayat | Analytics tabs, and Last 4 Weeks chart title."
                    )
                )
            ),
            ReleaseChangelog(
                version = "1.1.0",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Quick Battery % Sync & Rain Lock",
                        "Tap the Cockpit battery bar to quickly update your motorcycle's current battery percentage, and enable Rain Lock (hold 2s to unlock) to prevent raindrop touches."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.IMPROVEMENT,
                        "Unified Post-Trip Sync",
                        "Combined panel odometer sync, actual end battery %, and optional Wh/km auto-calibration into one dialog right after stopping a trip."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Editable Actual kWh in Charging Log",
                        "Edit real meter kWh readings (such as smart plug / Tuya data) when logging or updating charging sessions with automatic cost recalculation."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Android Home Screen Widget",
                        "Minimal home widget showing your active motorcycle, total odometer, remaining range estimate, and a 1-tap Start/Stop trip button."
                    )
                )
            ),
            ReleaseChangelog(
                version = "1.0.3",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Post-Trip Odometer Sync Confirmation",
                        "Prompts you to confirm or update your motorcycle's current panel odometer after finishing a trip so phone and bike readings stay in sync."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.IMPROVEMENT,
                        "Direct Total Odometer Input",
                        "Odometer editing in Service and Profile now accepts your bike's current total odometer reading directly and calculates GPS offsets automatically."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Live Trip Duration in Cockpit",
                        "Displays real-time trip duration alongside trip distance on the main Cockpit screen in both Portrait and Landscape modes."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "Landscape Speedometer Calibration Clipping",
                        "Added responsive hero speed sizing and trimmed vertical font padding so the calibrated panel speed text fits cleanly in landscape orientation."
                    )
                )
            ),
            ReleaseChangelog(
                version = "1.0.2",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.IMPROVEMENT,
                        "Separated Profile & Settings",
                        "Split Rider Identity, Motorcycle Garage, Active Bike Specs, and Document Reminders into the main Profile tab, while moving Preferences, HUD/Alert toggles, JSON Backup, and App Updates into a dedicated Settings screen accessible from the top-right gear icon."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Circular Photo Crop & Pan/Zoom",
                        "Added an interactive circular frame cropper with drag and zoom controls before saving your rider profile photo."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "Notification Access Button & Onboarding Cleanup",
                        "Prevented button text clipping on Grant Notification Access, replaced the cramped inline photo Remove text with a trash icon button, and removed the technical Wh/km input from First-Run Setup."
                    )
                )
            ),
            ReleaseChangelog(
                version = "1.0.1",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "Centered Cockpit Speedometer & Clean Header",
                        "Moved km/h label below the giant speed numerals so digits sit dead-center, and restored a clean top-left EV SPEED + bike name header."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "Circular Rider Photo & Editable Active Bike",
                        "Changed rider profile photo to circular, removed unnecessary motorcycle photos, and added an Edit button on the active bike card."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "Trip Detail Top Inset Spacing",
                        "Removed duplicate status-bar top insets in Trip Detail and Changelog screens."
                    )
                )
            ),
            ReleaseChangelog(
                version = "1.0.0",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Portrait & Landscape Handlebar HUD",
                        "Clean Portrait (40:60 Nav top / Speedo bottom) and Landscape (58:42) handlebar layouts with 10-segment battery indicator, plus centered full-screen speedometer when GMaps HUD is off."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Live Google Maps Turn-by-Turn HUD",
                        "Reads ongoing Google Maps navigation notifications (opt-in Notification Access) to display live maneuver arrows, distance, street name, and ETA inside Cockpit."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Rider & Bike Photos + First-Run Setup",
                        "Local avatar photo pickers for rider and motorcycle in Profile and First-Run Setup, shown in Cockpit and Garage."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "EV Analytics, Speed Heatmap & Quick Tile",
                        "Monthly EV vs Petrol savings chart, trip speed heatmap & speed profile graph, Auto-Calibrate Wh/km, Speed & Low Battery alerts, Smart Screen Auto-Dim, Charging GPS pinning, CSV export, Quick Settings Tile, and 30-day backup reminders."
                    )
                )
            ),
            ReleaseChangelog(
                version = "0.4.0",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Multi-Motor Garage",
                        "Manage multiple electric motorcycles with separate odometers, battery specs, routes, service schedules, and charging logs."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Traffic-Light Auto-Pause",
                        "Automatically pause active trip duration when stopped past a configurable threshold (5s-30s) so average speed stays accurate."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Document & Tax Reminders + GPX Export",
                        "Track annual STNK tax, 5-year plate, and SIM license expiries per bike, plus export any route as standard .gpx."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.IMPROVEMENT,
                        "Simplified Start-Trip Battery Prompt",
                        "Removed per-trip riding mode buttons and replaced them with a single configurable Wh/km baseline per bike."
                    )
                )
            ),
            ReleaseChangelog(
                version = "0.3.0",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Battery Pack, Start SOC & Range Estimator",
                        "Configure battery voltage and Ah (e.g., 72V 48Ah), enter starting battery % when tapping Start Trip, and monitor live estimated battery % and remaining range."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Inclinometer & GPS Elevation",
                        "Live road slope angle with 1-tap 0° zero calibration plus GPS altitude readout in Cockpit."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Charging Log & Speedo Calibration",
                        "Log charging sessions (kWh & IDR cost) under Service -> Charging, and measure dashboard vs GPS speed deviation in Settings."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.IMPROVEMENT,
                        "Updater, Markdown Changelog & Background Notifications",
                        "Formatted release notes, offline Release Notes screen, Android DownloadManager with auto-cleanup, and periodic background update notifications."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "Full Bilingual Support (Including EV Service Items)",
                        "Default 8 EV service components, notes, and reminders now switch cleanly between Indonesian and English."
                    )
                )
            ),
            ReleaseChangelog(
                version = "0.2.1",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "In-App Language Switcher",
                        "Added Indonesian / English language toggle across all screens, date headers, and touring cards."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Editable EV Service Components",
                        "Tap any service item to edit its name, distance/day intervals, last service odometer, and notes."
                    )
                )
            ),
            ReleaseChangelog(
                version = "0.2.0",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Tesla Dual-Mode UI & EV Maintenance",
                        "Carbon Dark default with Tesla White toggle, 8 EV service items, .json backup/restore, and GitHub auto-updater."
                    ),
                    ChangelogEntry(
                        ChangelogBadgeType.FIX,
                        "1-Finger Map Panning & Date-Grouped History",
                        "Fixed smooth 1-finger OSMDroid map dragging and grouped trips by date."
                    )
                )
            ),
            ReleaseChangelog(
                version = "0.1.0",
                items = listOf(
                    ChangelogEntry(
                        ChangelogBadgeType.NEW,
                        "Initial Release",
                        "GPS speedometer, background route recording, OpenStreetMap viewer, reverse geocoding, and PNG touring card share."
                    )
                )
            )
        )
    }

    return listOf(
        ReleaseChangelog(
            version = "1.4.8",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.FIX, "Sinkronisasi Otomatis Siang/Malam Android Auto", "Kokpit AARE kini otomatis mengikuti mode siang/malam Android Auto saat keluar-masuk terowongan via onCarConfigurationChanged, sementara tombol Matahari/Bulan tetap bisa dipakai sebagai override manual selama sesi."),
                ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Baterai Awal Otomatis Saat Catat Cas", "Kolom Baterai Awal (%) dan estimasi awal kWh pada dialog Catat Pengisian Daya kini mengambil kondisi baterai terakhir motor aktif, bukan 25%.")
            )
        ),
        ReleaseChangelog(
            version = "1.4.7",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Stepper 1% di Kalkulator Waktu Cas", "Mengubah tombol -/+ Baterai Saat Ini di Kalkulator Estimasi Waktu Cas dari kelipatan 5% menjadi 1% agar lebih presisi.")
            )
        ),
        ReleaseChangelog(
            version = "1.4.6",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Waktu Mulai-Selesai & Wh/km Per Trip", "Daftar Riwayat dan Detail Rute kini menampilkan jam mulai hingga selesai (HH:mm–HH:mm) serta konsumsi Wh/km 1 desimal khusus trip tersebut dari penurunan baterai dan jaraknya.")
            )
        ),
        ReleaseChangelog(
            version = "1.4.5",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.NEW, "Analitik Cas & Efisiensi Smart Plug", "Menambah ringkasan cas Bulan Ini/Semua Waktu berisi rata-rata Rp/kWh, efisiensi charger dari smart plug, estimasi rugi daya, dan acuan bensin yang bisa diubah."),
                ChangelogEntry(ChangelogBadgeType.NEW, "Preset Cas & Odometer di Riwayat Cas", "Menambah preset cepat tarif & lokasi (Rumah PLN, Kantor Gratis, SPKLU) yang bisa ditambah/edit/hapus tanpa menimpa tarif PLN global, serta odometer di tiap baris log cas."),
                ChangelogEntry(ChangelogBadgeType.NEW, "Siklus Baterai (EFC) & Kalkulator Waktu Cas", "Menambah kimia baterai, rating siklus, siklus awal, daya charger per motor, kartu estimasi kesehatan baterai, dan kalkulator waktu cas di layar (tanpa alarm latar).")
            )
        ),
        ReleaseChangelog(
            version = "1.4.4",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Perapihan UI/UX 4 Tab & Kontras", "Menambah token kontras WCAG AA, merapikan menu Pengaturan menjadi 5 grup jelas, memperbesar target sentuh, dan meredupkan peta dark mode."),
                ChangelogEntry(ChangelogBadgeType.FIX, "Perbaikan Validasi & Integritas Data", "Memperketat validasi angka, sinkronisasi multi-motor, rekonsiliasi jadwal saat edit log servis, pencegahan double-blend Wh/km, dan SIM di level pengendara.")
            )
        ),
        ReleaseChangelog(
            version = "1.4.3",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Perataan Atas AARE & Kalibrasi Wh/km 1%", "Header kiri AARE disejajarkan dengan ActionStrip kanan dan ambang kalibrasi Wh/km diturunkan ke 1%."),
                ChangelogEntry(ChangelogBadgeType.NEW, "Upgrade Analitik EV & Perawatan", "Menambah filter Bulan Ini/Semua Waktu, biaya EV berdasar jarak, grid KPI 2x2, CO₂ dihemat, ringkasan biaya servis, edit inline, dan daya cas rata-rata.")
            )
        ),
        ReleaseChangelog(
            version = "1.4.2",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.FIX, "Perbaikan Drain Baterai GPS Idle", "Melepas GPS pasif di HP & AARE saat idle/background tanpa mengganggu rekaman trip aktif.")
            )
        ),
        ReleaseChangelog(
            version = "1.4.1",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.IMPROVEMENT, "Stabilitas, Performa & Optimasi APK", "Merilis perbaikan stabilitas v1.4.0/v1.4.1, index Room v6, R8 shrinking (APK ~2.2 MB), konsistensi 4.dp, dan Canvas AARE zero-alloc.")
            )
        ),
        ReleaseChangelog(
            version = "1.3.4",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.FIX, "Fix Crash AARE & Upgrade UX", "Memperbaiki crash ActionStrip, menambah panah navigasi vektor, menu Start SOC, dan Post-Trip Sync di AARE.")
            )
        ),
        ReleaseChangelog(
            version = "1.3.3",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.NEW, "Kokpit AARE & Tombol -/+ 1% SOC", "Menambah CarAppService untuk Android Auto/AARE, memperbaiki chip SOC 100% di Riwayat, dan tombol stepper 1% SOC.")
            )
        ),
        ReleaseChangelog(
            version = "1.3.2",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.NEW, "Changelog Online & Fix Footer Kokpit", "Menambah sinkronisasi catatan rilis dari GitHub dengan cache offline dan memperbaiki clipping durasi di Kokpit.")
            )
        ),
        ReleaseChangelog(
            version = "1.3.1",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.FIX, "Hotfix VerifyError & Fallback HTTP 403", "Mengubah AppStrings ke interface dan menambah fallback update GitHub tanpa batas API.")
            )
        ),
        ReleaseChangelog(
            version = "1.3.0",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.NEW, "Toggle Kokpit, Merge Restore & Tautan", "Menambah toggle metrik Kokpit, sentuh-untuk-nyala saat Auto-Pause, pilihan Gabung/Timpa saat restore, serta tautan repo & website.")
            )
        ),
        ReleaseChangelog(
            version = "1.2.2",
            items = listOf(
                ChangelogEntry(ChangelogBadgeType.FIX, "Rilis Stabilitas & Perbaikan Bug", "Memperbaiki 18 bug termasuk crash Quick Tile Android 14+, filter GPS, integritas multi-motor, backup, dan parser HUD.")
            )
        ),
        ReleaseChangelog(
            version = "1.2.1",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Perbaikan Parser & Sync HUD Vela Maps",
                    "Memperbaiki pembacaan notifikasi navigasi Vela Maps (format In 175 m · Turn right dan Arrive HH.mm) serta sinkronisasi otomatis HUD saat kembali ke Kokpit."
                )
            )
        ),
        ReleaseChangelog(
            version = "1.2.0",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Dukungan HUD Navigasi Vela Maps",
                    "Menambahkan dukungan Live Cockpit HUD untuk Vela Maps (app.vela) selain Google Maps, cocok untuk pengguna tanpa Google Play Services / AARE."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Fix Edit Baterai Akhir & Tombol -/+ di Detail Trip",
                    "Memperbaiki edit baterai akhir di Detail Trip agar bisa menyimpan persentase tetap (mis. 86% -> 86%) dengan tombol -/+ 1% dan tombol Simpan yang selalu muncul."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Edit Total Odometer dari Detail Trip",
                    "Menambahkan kartu Total Odometer Motor dengan tombol Ubah langsung di halaman Detail Trip."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.IMPROVEMENT,
                    "Kecepatan Rata-Rata (Avg) di Daftar Riwayat",
                    "Mengganti chip Top Speed di daftar Riwayat menjadi kecepatan rata-rata (Avg km/j)."
                )
            )
        ),
        ReleaseChangelog(
            version = "1.1.1",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.IMPROVEMENT,
                    "Kalibrasi Wh/km Bertahap (Semakin Akurat)",
                    "Kalibrasi pasca-trip kini menggabungkan konsumsi aktual trip dengan baseline motor secara bertahap sesuai jarak tempuh, agar estimasi jarak makin stabil dan tidak melonjak karena satu perjalanan ekstrem."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.IMPROVEMENT,
                    "Tampilan Tab Riwayat Lebih Rapi",
                    "Trip harian dibungkus kartu rapi dengan format Trip #N, jam berangkat, 1 baris tujuan ringkas, tab Riwayat | Analitik terpadu, serta judul grafik 4 Minggu Terakhir."
                )
            )
        ),
        ReleaseChangelog(
            version = "1.1.0",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Sync Cepat Baterai & Rain Lock",
                    "Ketuk bar baterai di Cockpit untuk koreksi persentase baterai secara cepat, serta aktifkan Rain Lock (tahan 2 detik untuk buka) agar layar aman dari tetesan hujan."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.IMPROVEMENT,
                    "Sync Terpadu Pasca-Trip",
                    "Menggabungkan sinkronisasi total odometer panel, baterai akhir aktual, dan kalibrasi otomatis Wh/km dalam satu dialog ringkas setelah trip selesai."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Edit kWh Aktual di Log Charging",
                    "Masukkan atau ubah angka kWh nyata dari meteran smart plug (seperti Tuya) saat mencatat atau mengedit sesi cas dengan perhitungan biaya otomatis."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Widget Home Screen Android",
                    "Widget minimalis yang menampilkan motor aktif, total odometer, estimasi range baterai, dan tombol 1-tap Mulai/Stop rekam trip."
                )
            )
        ),
        ReleaseChangelog(
            version = "1.0.3",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Konfirmasi Sync Odometer Selesai Trip",
                    "Setelah trip selesai, aplikasi menanyakan total odometer panel motor saat ini agar odometer HP dan motor tetap sinkron."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.IMPROVEMENT,
                    "Input Langsung Total Odometer",
                    "Pengaturan odometer di tab Servis dan Profil kini langsung menerima angka total odometer panel motor dan menghitung offset GPS secara otomatis."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Durasi Perjalanan di Layar Utama",
                    "Menampilkan durasi trip secara real-time di sebelah jarak TRIP pada layar Cockpit Portrait maupun Landscape."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Perbaikan Clipping Kalibrasi Landscape",
                    "Ukuran angka speedometer di mode landscape kini menyesuaikan tinggi layar tanpa font padding berlebih agar teks kalibrasi panel tidak terpotong."
                )
            )
        ),
        ReleaseChangelog(
            version = "1.0.2",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.IMPROVEMENT,
                    "Pemisahan Halaman Profil & Pengaturan",
                    "Memisahkan Profil Pengendara, Garasi Multi-Motor, Spesifikasi Motor Aktif, dan Pengingat Dokumen di tab Profil, serta memindahkan Tampilan, Bahasa, HUD, Backup JSON, dan Pembaruan ke halaman Pengaturan lewat ikon gerigi di kanan atas."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Crop Foto Lingkaran (Geser & Zoom)",
                    "Pengguna kini bisa menggeser dan memperbesar foto profil di dalam bingkai lingkaran sebelum menyimpannya."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Perapian Tombol Akses Notifikasi & Setup Awal",
                    "Memperbaiki teks tombol Buka Akses Notifikasi agar tidak terpotong, mengganti teks Hapus Foto dengan ikon tempat sampah yang rapi, dan menyederhanakan setup awal tanpa input manual Wh/km."
                )
            )
        ),
        ReleaseChangelog(
            version = "1.0.1",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Angka Speedo Kokpit Presisi di Tengah",
                    "Label km/j dipindah ke bawah angka kecepatan agar angka besar benar-benar simetris di tengah, plus pojok kiri atas Kokpit kembali rapi."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Foto Profil Bulat & Edit Motor Aktif",
                    "Avatar profil pengendara diubah menjadi bulat, foto motor dihilangkan, dan kartu motor aktif di menu Profil sekarang bisa langsung diedit."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Jarak Atas Halaman Detail Rute",
                    "Memperbaiki padding status bar ganda di halaman Detail Rute dan Catatan Rilis agar posisi peta tidak turun terlalu jauh."
                )
            )
        ),
        ReleaseChangelog(
            version = "1.0.0",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Kokpit HUD Portrait 40:60 & Landscape Stang",
                    "Layout Kokpit bersih dengan bar baterai 10 segmen, mode Landscape stang dengan rel ikon kiri, dan speedo penuh di tengah saat GMaps HUD mati."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Live Navigasi Google Maps HUD",
                    "Menampilkan panah belokan, jarak manuver, nama jalan, dan ETA langsung di Kokpit saat Google Maps aktif bernavigasi."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Profil & Foto Pengendara/Motor + Setup Awal",
                    "Pilih foto lokal pengendara dan motor di menu Profil maupun panduan awal (First-Run Setup)."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Analitik EV, Heatmap Kecepatan & Quick Tile",
                    "Ringkasan hemat vs bensin bulanan, heatmap kecepatan di peta, grafik kecepatan, Auto-Kalibrasi Wh/km, alert kecepatan & baterai rendah, Smart Auto-Dim, pin GPS charging, ekspor CSV, Quick Settings Tile, dan pengingat backup 30 hari."
                )
            )
        ),
        ReleaseChangelog(
            version = "0.4.0",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Garasi Multi-Motor",
                    "Pisahkan odometer, spesifikasi baterai, riwayat rute, jadwal servis, dan log charging untuk beberapa motor listrik."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Auto-Pause Lampu Merah",
                    "Otomatis menjeda durasi trip saat berhenti melebihi ambang detik (5s-30s) agar kecepatan rata-rata tetap akurat."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Pengingat Dokumen & Ekspor GPX",
                    "Catat jatuh tempo pajak STNK, plat 5 tahunan, dan SIM, serta ekspor rute perjalanan ke format standar .gpx."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.IMPROVEMENT,
                    "Prompt Baterai Start Trip Lebih Ringkas",
                    "Pilihan mode Eco/Normal/Sport dihapus dan diganti satu rata-rata konsumsi Wh/km per motor."
                )
            )
        ),
        ReleaseChangelog(
            version = "0.3.0",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Atur Baterai, Prompt % Mulai & Estimasi Sisa Jarak",
                    "Atur tegangan dan Ah baterai (misal 72V 48Ah), isi % baterai saat tekan Mulai Rekam Rute, dan pantau estimasi sisa baterai serta sisa jarak secara langsung."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Inclinometer & Elevasi GPS",
                    "Tampilkan sudut kemiringan jalan real-time dengan tombol kalibrasi 0° plus ketinggian GPS di Kokpit."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Log Charging & Kalibrasi Speedo Panel",
                    "Catat pengisian daya (kWh & biaya Rp) di Servis -> Charging, dan hitung deviasi kecepatan panel motor vs GPS di Pengaturan."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.IMPROVEMENT,
                    "Pembaruan Updater, Changelog & Notifikasi Otomatis",
                    "Tampilan catatan rilis Markdown rapi, layar Catatan Rilis offline, unduh background lewat DownloadManager + auto-hapus APK bekas, serta notifikasi update otomatis."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Lokalisasi Penuh Termasuk Item Servis Bawaan",
                    "8 komponen servis EV bawaan beserta catatan dan notifikasinya kini ikut berubah saat bahasa dipindah ke English."
                )
            )
        ),
        ReleaseChangelog(
            version = "0.2.1",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Pilihan Bahasa (Indonesia & English)",
                    "Ubah bahasa antarmuka langsung dari menu Atur untuk semua tab dan kartu touring."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Edit Komponen Servis EV",
                    "Ketuk kartu komponen di tab Servis untuk mengubah nama, interval KM, interval hari, dan odometer terakhir."
                )
            )
        ),
        ReleaseChangelog(
            version = "0.2.0",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Tampilan Gaya Tesla & Perawatan EV",
                    "Carbon Dark + toggle Tesla White, 8 komponen servis EV, backup/restore .json, dan auto-update GitHub."
                ),
                ChangelogEntry(
                    ChangelogBadgeType.FIX,
                    "Peta 1 Jari Halus & Riwayat Per Tanggal",
                    "Perbaikan geser peta OSMDroid 1 jari dan pengelompokan riwayat per tanggal."
                )
            )
        ),
        ReleaseChangelog(
            version = "0.1.0",
            items = listOf(
                ChangelogEntry(
                    ChangelogBadgeType.NEW,
                    "Rilis Perdana",
                    "Speedometer GPS real-time, rekam rute di background, peta OpenStreetMap, reverse geocoding, dan share kartu touring PNG."
                )
            )
        )
    )
}
