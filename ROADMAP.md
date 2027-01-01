# ROADMAP.md: EV Speed

This document tracks implemented releases and upcoming milestones for **EV Speed**.

## v0.1 (Completed: Core GPS Telemetry)
- **Real-Time GPS Speedometer:** Live speed (`km/h`) with stationary anti-drift deadband, EMA smoothing, trip meter, top speed, and keep-screen-on cockpit mode.
- **Background Route Recording (Start -> Stop):** Android `ForegroundService` (`location`) keeping GPS tracking alive when the screen is off.
- **Route Map & Reverse Geocoding:** Saves trips locally in Room, plots routes on OpenStreetMap (`osmdroid`), and resolves origin/destination place names.
- **Share Touring Card:** Generates a `1080x1350` PNG route summary card shared through the Android Share Sheet.

## v0.2 & v0.2.1 (Completed: Tesla UI, EV Maintenance, Backup & Auto-Update)
- **Smooth Map Panning & Date-Grouped History:** Fixed 1-finger OSMDroid drag inside scrollable detail view, added route Focus button, and grouped History by date (**Today**, **Yesterday**, weekday/date) with daily totals.
- **Tesla Dual-Mode UI:** Carbon Dark (`#171A20`) default with quick Tesla White (`#FFFFFF`) toggle, single Electric Blue (`#3E6AE1`) accent, sharp `4dp` controls, and matching Touring Card styling.
- **EV-Specific Maintenance Tracker (Service Tab):** 8 EV components linked to GPS odometer + initial bike odometer, **editable on tap** (name, km/day intervals, last service odometer, notes), service history & cost logging, plus local reminder notifications.
- **Bilingual UI (Indonesian & English):** In-app language switcher under Settings.
- **Backup & Restore (`.json`):** Full export/import via Android Storage Access Framework (supports local storage & Google Drive).
- **GitHub Releases Auto-Update (`binolus/ev-speed`):** In-app update check, APK download, and Package Installer launch signed with permanent release keystore (`evspeed_release.jks`).

---

## v0.3 (Completed): Battery Pack, Range Estimator, Inclinometer & Calibration
- **Battery Pack Configuration:** Configure battery voltage, Ah capacity (e.g., `72V 48Ah = 3,456 Wh`), and electricity tariff (`IDR/kWh`).
- **Start-Trip Battery `%` Prompt:** Interactive SOC slider + riding mode (`Eco`, `Normal`, `Sport`) when tapping Start Recording Route, saving `startSocPct` and estimated `endSocPct` per trip.
- **Real-Time Battery & Remaining Range Estimator:** Live estimated `%` and remaining range (`km`) directly in the Cockpit.
- **Inclinometer & Elevation:** Real-time road slope angle with 1-tap `0°` calibration plus GPS altitude readout.
- **Charging Log:** Track charging sessions (`start% -> end%`, auto-computed `kWh` and cost) under **Service -> Charging**.
- **Panel Speedo vs GPS Calibration:** Compare dashboard speed against true GPS to show real-time percentage deviation and estimated panel speed.
- **Updater & Release Notes Upgrade (`catat-sehat` Pattern):** Clean tap-to-check update row, formatted Markdown release notes renderer, dedicated offline Release Notes screen, `WorkManager` automatic update notifications toggle, and Android `DownloadManager` background downloads with startup APK cleanup.
- **Complete Bilingual Localization (Including Default EV Service Items):** All 8 default EV service component names, notes, and reminders switch dynamically between Indonesian and English while keeping custom/user-edited items untouched.

## v0.4 (Completed): Multi-Motor Garage, Auto-Pause & Documents
- **Remove Riding Mode Selector (`Eco / Normal / Sport`):** Dropped the riding mode picker from the Start-Trip battery `%` dialog because riding style changes continuously within a single trip; replaced with one configurable `Wh/km` baseline per bike.
- **Multi-Motor Garage:** Separate odometers, ride history, battery specs, charging logs, and service schedules per motorcycle.
- **Traffic-Light Auto-Pause:** Automatically pause active trip duration when stationary past a configurable threshold (`5s`, `10s`, `15s`, `30s`).
- **Document Reminders:** Track annual registration tax (STNK), 5-year plate renewal, and driver's license (SIM) expiries with local notifications.
- **GPX Export:** Export and share standard `.gpx` 1.1 route files.

---

## v1.0.0 (Completed): Production Cockpit, Profile Photos & Live Navigation HUD
- **Rider & Motorcycle Profile with Photo (`catat-sehat` Pattern):** Local gallery photo picker (compressed to `512px` JPEG in app storage with change/remove actions) for rider and per-bike avatars, shown across Profile, Garage, Cockpit, and First-Run Setup.
- **Portrait (`40:60`) & Landscape (`58:42`) Handlebar Cockpit HUD:** Focused instrument layout featuring giant speedometer numerals, 10-segment battery indicator, and trip strip; automatically centers the giant speedometer full-screen when Google Maps HUD is disabled.
- **Live Google Maps Turn-by-Turn HUD:** Optional Android `NotificationListenerService` integration (strictly scoped to `com.google.android.apps.maps`) that displays live maneuver arrow icons, distance to next turn, street name, and ETA inside the EV Speed Cockpit while Google Maps navigates in the background.
- **Auto-Calibrate `Wh/km` Baseline:** Compute real-world `Wh/km` on Trip Detail from starting/ending battery `%` and offer a 1-tap baseline update per motorcycle.
- **Audio & Haptic Alerts:** Configurable tone/vibration warnings for speed limit thresholds (`60`/`70`/`80`/`90 km/h`) and low battery `%` (`15%`/`20%`/`25%`).
- **Smart Keep-Screen-On & Auto-Dim:** Keep the display awake during trips and automatically dim screen brightness during red-light Auto-Pause.
- **Monthly Analytics & EV vs Petrol Savings:** Monthly summary of total km, average `Wh/km`, weekly distance bar chart, and cost savings vs petrol.
- **CSV Export:** Export trips, service history, and charging logs (with GPS pins) to `.csv` spreadsheets via Share Sheet.
- **Speed Heatmap & Speed Profile Chart:** Color-coded route polyline segments (`<30`, `30-60`, `>60 km/h`) plus a Canvas speed profile chart on Trip Detail.
- **Charging Location Pinning:** Capture optional GPS coordinates and location label when logging charging sessions.
- **Quick Settings Tile:** Start or stop trip recording directly from the Android Quick Settings panel.
- **First-Run Onboarding Setup:** Guided 3-step setup (rider name/photo & bike name/photo, battery `V/Ah` & initial odometer, location & Notification Access).
- **Periodic Backup Reminder:** Weekly `WorkManager` check notifying when over 30 days have elapsed since the last `.json` backup.

---

## v1.0.2 (Completed): Onboarding & Profile/Settings UX Polish
- **Profile & Settings Split:** Separated Rider Identity, Motorcycle Garage, Active Bike Specs, and Documents & Tax onto the `Profile` tab, with a top-right gear icon opening a dedicated `Settings` screen for Appearance, Language, HUD/Alerts, Backup/Restore, and Updater.
- **Circular Photo Crop & Pan/Zoom Picker:** Let users drag and zoom their chosen rider photo inside a circular frame before saving.
- **Fix Clipped "Grant Notification Access" Button Text:** Prevent text clipping on the Notification Access button in Settings and Onboarding (`maxLines = 2`, centered, full-width layout).
- **Clean Onboarding Photo Remove Control:** Replace the cramped inline `Remove` text button next to `Choose Photo` with a crisp `Icons.Default.Delete` icon button.
- **Remove Manual `Wh/km` Input from Onboarding:** Drop the technical `Avg consumption (Wh/km)` field from First-Run Setup; preserve existing or default `24.0 Wh/km` and let post-trip Auto-Calibration refine it from real trips.

---

## v1.0.3 (Completed): Odometer Sync, Cockpit Duration & Landscape Fix
- **Post-Trip Odometer Sync Confirmation:** After finishing a trip, prompt the user to confirm or enter their motorcycle's current panel odometer reading so phone and motorcycle odometers stay synchronized.
- **Direct Total Odometer Input:** Change the odometer setting input so users enter their bike's current total odometer directly instead of manually entering a base odometer before GPS additions (`baseOdometerKm = enteredTotalOdometer - recordedGpsKm`).
- **Trip Duration on Main Cockpit Screen:** Display live trip duration on the main Cockpit screen (Portrait and Landscape) alongside trip distance.
- **Fix Landscape Speedometer Calibration Text Clipping:** Resolve vertical clipping of `"Bike speedo ... (+X%)"` in `CockpitScreen.kt` landscape mode (where `fontSize = 144.sp` inside `Box(weight(1f))` exceeds available height on compact landscape screens), using responsive `fontSize` (via `BoxWithConstraints` / `screenHeightDp`, e.g. `108.sp`-`120.sp`) and `PlatformTextStyle(includeFontPadding = false)`.

---

## v1.1.0 (Completed): Cockpit Quick Controls, Unified Post-Trip Sync & Home Widget
- **Quick Battery `%` Sync on Cockpit:** Tap the battery bar (`%`) on the Cockpit screen to immediately adjust the active bike's current battery percentage without starting a trip or navigating to Service.
- **Unified Post-Trip Sync Dialog:** Combine Post-Trip Odometer Sync and Actual End Battery `%` (`Wh/km` auto-calibration) into a single streamlined dialog after stopping a trip.
- **Rain Lock (Cockpit Touch Lock):** Add a lock button on the Cockpit screen (long-press 2s to unlock) to prevent accidental touch/Stop triggers from raindrops on handlebar-mounted phones.
- **Android Home Screen Widget:** Minimal Tesla-styled home screen widget showing active bike, total odometer, last battery/range estimate, and a 1-tap shortcut to start trip recording.
- **Editable Actual `kWh` in Charging Log (Smart Plug Support):** Allow users to manually override the auto-estimated `kWh` field when logging or editing a charging session (e.g., entering real meter readings from Tuya/smart plugs), automatically recalculating charging cost from the actual `kWh` and electricity tariff.

---

## v1.1.1 (Completed): History Redesign & Smart Weighted Wh/km Calibration
- **Distance-Weighted EMA `Wh/km` Calibration:** Replace single-trip overwrite in Post-Trip Sync and Trip Detail calibration with a distance-weighted Exponential Moving Average (`newBaseline = (1 - alpha) * oldBaseline + alpha * tripWhKm`, with `alpha` scaled by trip distance) so `Wh/km` converges smoothly across trips; use plain user-friendly UI labels without technical jargon.
- **History Tab Redesign (Option 1):** Group daily trips into bordered cards, replace verbose dual-line addresses with `Trip #N · HH:mm` plus a compact 1-line destination (`Ke ...` / `To ...`), unify the `Riwayat | Analitik` segmented control, move the summary card into the scrollable list, and display duration, top speed, and battery `%` as clean metric chips.
- **Analytics Weekly Chart Label Polish:** Rename the weekly bar chart title to `"4 Minggu Terakhir"` / `"Last 4 Weeks"` so it no longer duplicates the monthly distance stat card above it, and align week labels cleanly under a subtle baseline axis.

---

## v1.2.0 (Completed): Vela Maps HUD, Trip Detail Sync Fixes & History Avg Speed
- **Vela Maps (`app.vela`) Live HUD Support:** Extended `NavigationNotificationListener` and notification parser to support Vela Maps (for AARE / de-Googled Android setups) alongside Google Maps.
- **Trip Detail Battery & Odometer Editing Fixes:** Added `-` / `+` 1% stepper controls and an always-visible save button on Trip Detail battery calibration (handling `86% -> 86%` zero-drop cases), plus direct Total EV Odometer editing from Trip Detail.
- **Average Speed in History Trip List:** Switched the History trip row metric chip from `Top` speed to `Avg` speed.

---

## v1.2.1 (Completed): Vela Maps Live HUD Parser & Sync Fix
- **Vela Maps Live Notification Parsing:** Fixed `GoogleMapsNotificationParser` to parse `"In 175 m · Turn right"` titles cleanly and ignore ETA `"Arrive HH.mm"` metadata when inferring turn direction.
- **Cockpit Notification Re-Sync:** Added `NavigationNotificationListener.syncActive` on Cockpit resume so already-active Vela Maps or Google Maps navigation notifications appear immediately.

---

## v1.2.2 (Completed): Bugfix & Stability Release
- **Critical (Android 14/15/16 Crashes):**
  - Fix `TripQuickTileService` `startActivityAndCollapse(Intent)` crash on API 34+ (use `PendingIntent`).
  - Fix `ForegroundServiceDidNotStartInTimeException` and stuck tile state when location permission is missing.
  - Guard `LocationTrackingService` `startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)` against `SecurityException` when triggered from Widget/Tile without background location permission.
- **High (GPS Accuracy, Battery, Hang, OOM & Data Integrity):**
  - Fix slow-speed distance & route point loss in `SpeedFilter.kt` (`deltaMeters < 3.0 m` discarding movement while still advancing `lastAcceptedLat/Lng`).
  - Fix background GPS drain and in-flight trip save race condition in `LocationTrackingService.kt` (stop location updates cleanly when idle; protect Room insert from `ACTION_STOP_PASSIVE` cancellation; snapshot `recordingStartMillis`).
  - Fix Android 13+ `ReverseGeocoderHelper` infinite hang on `onError()` when offline.
  - Fix `AvatarStorage` full-res bitmap OOM (`inSampleSize` downsampling) and unsafe `Bitmap.recycle()` on square 1x-zoom saves or dialog dismissal.
  - Fix multi-bike & odometer integrity: disable switching/deleting bikes while recording in `ProfileScreen`, fix non-active bike and reopened onboarding odometer double-counting, fix `TripQuickTileService` overwriting Bike 2 SOC with global `lastSocPct`, and refresh Onboarding Step 3 Notification Access on resume.
  - Fix `TripDetailScreen` historical trip calibration overwriting current live bike SOC and allowing repeated double-blending on the same trip.
  - Fix `UpdateDownloadManager` null-cursor infinite loop and read actual downloaded APK URI (`COLUMN_LOCAL_URI`).
- **Medium & Minor (Backup, HUD, Auto-Pause & UI Polish):**
  - Truncate overwritten SAF JSON backups cleanly (`openOutputStream(uri, "wt")`) and prevent Day-0 false 30-day backup reminder on fresh install.
  - Only persist `lastNotifiedVersion` in `BackgroundUpdateWorker` when notification permission is granted and notification is actually posted.
  - Fix `GoogleMapsNotificationParser` matching decimal distances (`1.25 km`) as ETA and clear stale HUD in `NavigationNotificationListener.scanActiveNotifications()` when no active navigation exists.
  - Reset/expire stale `lastReportedSpeedKmh` in `LocationTrackingService` so Auto-Pause activates when GPS drops in tunnels/garages.
  - Preserve decimal precision in battery/Wh/km/calibration dialogs, make multi-field dialogs (`BikeEditorDialog`, `ServiceItemEditorDialog`, `BikePickerDialog`) scrollable, fix widget cross-bike SOC mismatch (`EvSpeedWidgetProvider` checking `tracking.activeBikeId == bikeId`) and stuck `"Stop Trip"` on zero-fix stop, fix `ServiceScreen` default EV service item seeding timing (wait for Room to emit actual bike/GPS odometer instead of seeding at `0.0` GPS km), and respect app language in `Formatters` dates.

---

## v1.3.0 (Completed): Cockpit Customization & UX Fixes
- **Auto-Pause Touch-to-Wake Brightness Fix:** In `CockpitScreen.kt`, `attrs.screenBrightness = 0.08f` stays pinned whenever `smartKeepScreenOn && state.isRecording && state.isAutoPaused` with no touch/interaction wake-up listener. Detect pointer interaction on Cockpit to temporarily restore `BRIGHTNESS_OVERRIDE_NONE` (e.g., 10-15s) before dimming again while auto-paused.
- **First-Trip Battery SOC Display Fix:** Fix first-trip battery SOC showing `100%` -> empty/0% in the **History list trip SOC chip** (`HistoryScreen.kt` `HistoryMetricChip`) despite entering e.g. `90%` (check `BatterySocSliderDialog` missing `remember(initialSocPct)` key, `StartTripSocDialog` `onSkip` passing `startSocPct = null` even after Quick Battery Sync, and `TripEntity` `startSocPct`/`endSocPct` persistence on first trip).
- **Bike Speedo Toggle (Settings):** Add a Settings toggle (`showPanelSpeedoEstimate`) to hide/show the calibrated Bike/Panel Speedo estimate readout on Cockpit without clearing saved calibration data.
- **Modular Cockpit Metrics Toggles + Avg Efficiency:** Add Settings toggles to show/hide individual non-speedo Cockpit metrics (Trip distance, Trip duration, Remaining battery bar/%, Range estimate) and add a toggleable **Avg Efficiency (`Wh/km`)** metric on Cockpit.
- **Backup Restore Mode Choice (Merge vs Replace):** Add a choice in the restore confirmation dialog between **Replace All** (wipe-and-replace) and **Merge** (preserve current settings, match/remap bikes by name/plate, and deduplicate trips, service items/logs, and charging logs by timestamps/keys so existing records are not duplicated).
- **Settings Footer Links (Repo & Website):** Add clickable links at the bottom of `SettingsScreen.kt` opening the GitHub repository (`https://github.com/binolus/ev-speed`) and the GitHub Pages static website (`https://binolus.github.io/ev-speed/`) in the browser.

---

## v1.3.1 (Completed): Crash Hotfix & Rate-Limit-Resilient Auto-Updater
- **Fix `AppStrings` DEX 255-Parameter `VerifyError` Crash:** Converted `AppStrings` from a `data class` (260 constructor parameters in `v1.3.0`, exceeding Android ART's 255-register constructor limit) to `interface AppStrings` with `object IndonesianStrings` and `object EnglishStrings`.
- **GitHub API 403 Rate-Limit Fallback (`GitHubUpdateManager.kt`):** When unauthenticated `api.github.com/repos/<repo>/releases/latest` returns HTTP 403/429 (60 req/hr shared-IP/CGNAT limit), automatically fall back to non-API `https://github.com/<repo>/releases/latest` redirect tag resolution + `HEAD` APK verification, plus surface a clear rate-limit message if all paths fail.

---

## v1.3.2 (Completed): Online Auto-Syncing Changelog & Cockpit Footer Layout Fix
- **Online Changelog via `raw.githubusercontent.com` + Offline Cache (`ChangelogScreen.kt`):** Fetch release notes directly from `https://raw.githubusercontent.com/binolus/ev-speed/main/ROADMAP.md` (or dedicated `CHANGELOG.md`) to avoid GitHub API 403 rate limits and eliminate hardcoded changelog updates, parse completed versions into the existing Tesla changelog UI, and persist the latest fetched markdown in local cache so it remains readable offline.
- **Fix Cockpit Footer Duration Clipping (`CockpitScreen.kt` `TripAndBatteryFooter`):** Split the single crowded horizontal row (`TRIP 0.00 km · 00:00` vs `Est. Range ~102 km · 30 Wh/km`) into 2 clean rows above the battery bar (Row 1: Trip distance & duration; Row 2: Est. Range left & Avg Efficiency `Wh/km` right), collapsing any row cleanly when its metrics are toggled off so `00:00` never clips on narrow portrait screens.

---

## v1.3.3 (Completed): Bugfix & AARE Android Auto Cockpit
- **Fix History SOC Chip Text Truncation on `100%` (`HistoryScreen.kt` `HistoryMetricChip`):** When `startSocPct` is 3 digits (`100% -> 96%`), the chip wraps before the ending percentage and `maxLines = 1` drops line 2 so it displays as `100% ->`. Fix by using a compact arrow (`100%→96%`), tightening chip spacing/padding (`6.dp`/`7.dp`), and switching the chip container from `Row` to `FlowRow` with `softWrap = false` so chips never truncate mid-label even on narrow screens or long durations.
- **Android Auto / AARE Head-Unit Speedometer (`androidx.car.app`):** Add a `CarAppService` (`NAVIGATION` category with `HostValidator.ALLOW_ALL_HOSTS_VALIDATOR` for `prototux/AARE` compatibility) using `NavigationTemplate` + `SurfaceCallback` `Canvas` rendering to display live EV Speed Cockpit telemetry (speed, battery bar/%, range, trip, duration, and Vela Maps HUD) plus Start/Stop recording controls in `ActionStrip` directly on motorcycle head-unit displays.
- **Add `-` / `+` 1% SOC Stepper Buttons on Start-Trip, Quick Sync & Post-Trip Dialogs (`CockpitScreen.kt`, `PostTripSyncDialog.kt`):** Add `-` and `+` 1% precision stepper buttons flanking the battery SOC slider in `BatterySocSliderDialog` (Start Trip & Quick Battery Sync) and `PostTripSyncDialog` (Post-Trip Sync & `Wh/km` calibration), matching `TripDetailScreen.kt` so riders don't have to struggle dragging the slider.

---

## v1.3.4 (Completed): AARE / Android Auto Cockpit Polish & Crash Fix
- **Fix AARE / Android Auto `NavigationTemplate` Crash (`EvSpeedCarCockpitScreen.kt`):** Removed disallowed `setBackgroundColor` on non-primary `ActionStrip` action (`IllegalArgumentException: Background color can only be set for primary actions`), guarded passive GPS start/stop service calls with `runCatching` for Android 12+ background launch safety, and added `EvSpeedCarTemplateTest` to validate `NavigationTemplate` and `PaneTemplate` constraints in JVM unit tests.
- **AARE Cockpit UX Upgrade (`EvSpeedCarStartSocScreen.kt`, `EvSpeedCarPostTripSyncScreen.kt`, `EvSpeedCarSurfaceRenderer.kt`):** Polished Tesla Landscape Canvas layout (footer telemetry card + top-left bike & REC pill clear of `ActionStrip`), added vector maneuver turn arrows + 2-line word-wrapped & clipped Navigation HUD panel, replaced Day/Night text with Sun/Moon `CarIcon` vector buttons, hid the Start text button once recording begins (leaving only compact Stop & Day/Night icons), added native `EvSpeedCarStartSocScreen` (`-1%`/`+1%` SOC adjustment + live range preview) on Start, and added native `EvSpeedCarPostTripSyncScreen` (ending SOC `-1%`/`+1%` + `Wh/km` baseline calibration preview) automatically on Stop.

---

## v1.4.0 (Completed): Stability, Performance & APK Optimization
- **GPS & Tracking Reliability (`SpeedFilter.kt`, `LocationTrackingService.kt`, `AutoPauseTracker.kt`, `RideAlertController.kt`):**
  - Fix GPS teleport lockout trap after tunnel exits/cell jumps by re-anchoring after consecutive consistent fixes.
  - Gate route/distance accumulation on `!isAutoPaused` so GPS drift at red lights never adds phantom distance.
  - Expire stale speed in passive mode (Cockpit & AARE) on GPS loss, ref-count passive GPS callers (so backgrounding the phone does not kill AARE GPS), clear stale `lastKnownLat/Lng` on `startRecording()`, guard duplicate Stop taps against aborting in-flight DB saves, reset `isSaving = false` in `finally`, use `SystemClock.elapsedRealtime()` for monotonic deltas/cooldowns, handle `START_NOT_STICKY` / revoked permission safely, and prevent `ToneGenerator` leaks.
- **Navigation HUD, Widget & Quick Tile Reliability (`GoogleMapsNotificationParser.kt`, `NavigationNotificationListener.kt`, `TripQuickTileService.kt`, `EvSpeedWidgetProvider.kt`, `AndroidManifest.xml`):**
  - Fix false `ARRIVE` maneuver on `"Arrive at HH:MM"` / `"Tiba pukul HH.MM"`, deduplicate repeated `remainingText` tokens, filter out non-navigation Google Maps ongoing notifications (e.g., offline map downloads), and clear stale HUD on `onListenerDisconnected()`.
  - Remove `ACTION_TOGGLE_RECORDING` from exported manifest `<intent-filter>` (keep explicit `PendingIntent` delivery), sync `TripQuickTileService` via `TileService.requestListeningState()` + localized labels/subtitle, and avoid optimistic tile/widget state desyncs.
- **Data Integrity, Backup & Updater Hardening (`BackupManager.kt`, `BackupMerger.kt`, `BackupCodec.kt`, `AppPreferences.kt`, `ServiceReminderNotifier.kt`, `UpdateDownloadManager.kt`, `CsvExporter.kt`, `ReverseGeocoderHelper.kt`):**
  - Include all 6 Cockpit visibility toggles, `inclinometerZeroDeg`, and `autoUpdateNotifyEnabled` in `.json` backup/restore; fix `RestoreMode.MERGE` `serviceLogCount` & orphaned `serviceItemId` remapping; sync schedulers/widgets after replace; delete orphaned bike avatar JPEGs on delete/restore; validate numeric fields in `BackupCodec` and guard `NaN`/thread-safety in `AppPreferences`.
  - Evaluate service/document reminders across all bikes with daily throttling, add `UpdateDownloadManager` timeout/`STATUS_PAUSED` handling + null external-dir guard, fix `CsvExporter` `FLAG_ACTIVITY_NEW_TASK` & CSV escaping, and respect app language in `ReverseGeocoderHelper`.
- **APK Size, Room Performance & Cold Start (`app/build.gradle.kts`, `proguard-rules.pro`, `AppDatabase.kt`, `TripDao.kt`, `EvSpeedApp.kt`):**
  - Enable R8 minification (`isMinifyEnabled = true`, `isShrinkResources = true`) with proper keep rules for Room/osmdroid/Car App, remove unused dependencies (`lifecycle-viewmodel-compose`, `ui-tooling-preview`), and remove dead code (`GitHubUpdateManager.downloadApk`, `AvatarStorage.savePickedImage`).
  - Add Room secondary `@Index` on `bikeId` & timestamps across `trips`, `service_items`, `service_logs`, and `charging_logs` (`MIGRATION_5_6`).
  - Move `cleanupOldApks` & `shared_cards/` pruning off the main thread, cache `LocalAvatarImage` bitmaps with `inSampleSize` + `LruCache`, and throttle/dedup foreground notification updates with cached `PendingIntent`s.
- **Compose & Map Performance (`TripDetailScreen.kt`, `CockpitScreen.kt`, `ServiceScreen.kt`, `ProfileScreen.kt`, `Formatters.kt`, `Theme.kt`, `ReleaseNotesView.kt`, `ChangelogScreen.kt`):**
  - Merge consecutive same-color OSMDroid speed segments into contiguous `Polyline`s (50-100x fewer overlays), observe `LocalLifecycleOwner` for `MapView` pause/resume, and downsample `SpeedProfileChartCard` points with reused `Path`/`Stroke`.
  - Stop full-screen recompositions on 1Hz GPS ticks in `ServiceScreen` and `ProfileScreen`, guard `CockpitScreen` touch-wake `pointerInput` to `isAutoPaused`, cache `DateTimeFormatter`/`NumberFormat`/`Theme`/`ReleaseNotesView` allocations, and load cached changelog off the main thread.

---

## v1.4.1 (Completed): Visual, UX & AARE Polish
- **Tesla Dual-Mode Visual Consistency (`Theme.kt`, `CockpitScreen.kt`, `HistoryScreen.kt`, `ProfileScreen.kt`, `ServiceScreen.kt`, `SettingsScreen.kt`, `FirstRunOnboardingDialog.kt`, `TripDetailScreen.kt`, `PostTripSyncDialog.kt`):**
  - Standardize `RoundedCornerShape(4.dp)` across all `AlertDialog`s, `PermissionCard`, and map containers; complete the `EvSpeedTheme` typography scale (`titleSmall`, `labelLarge`, `bodySmall`).
  - Replace hardcoded static `fillMaxWidth(0.65f)` progress bar in `GoogleMapsHudBlock` with a clean `1.dp` divider, and render `0 km` weeks in `HistoryScreen` weekly chart with a subtle neutral tick instead of a bright accent bar.
  - Fix misused `installedBadge` labels in `TripDetailScreen` & `FirstRunOnboardingDialog` (use dedicated "Saved"/"Granted" strings and fix light-mode white-on-`#EEEEEE` contrast), fix hardcoded Indonesian strings in EN mode (`"cas"`, `"Deviasi:"`), and pass reactive `settings.language` to `Formatters` callers.
- **Responsive Layouts, State Preservation & Ergonomics:**
  - Preserve `isRainLocked`, active tabs (`HistoryScreen`, `ServiceScreen`), and onboarding step/drafts across screen rotation via `rememberSaveable`.
  - Make portrait `HeroSpeedReadout` responsive with `BoxWithConstraints`, add `ErrorBanner` to Landscape + HUD mode, prevent text/icon overflow in `CockpitHeader`, `ServiceScreen`, `ProfileScreen`, `HistoryScreen`, and `SettingsScreen` (`OptionButton`), and enlarge `-`/`+` 1% SOC stepper buttons to `44.dp` for gloved riding.
  - Fix hardcoded `bikeId == 1L` preference mirroring across multi-bike screens, add notification deep-linking to target tabs, and improve `TouringCardRenderer` aspect ratio (`cos(midLat)`) + single-point fallback.
- **AARE / Android Auto Polish (`EvSpeedCarCockpitScreen.kt`, `EvSpeedCarSurfaceRenderer.kt`, `EvSpeedCarStartSocScreen.kt`, `EvSpeedCarPostTripSyncScreen.kt`):**
  - Eliminate all per-frame `Color.parseColor`, `Typeface.create`, `Paint`, `Path`, `RectF`, and `Regex` allocations in `EvSpeedCarSurfaceRenderer`, pause surface redraws when below `STARTED`, and cache `CarIcon` instances.
  - Fix `awaitingAareStopSync` stuck flag on zero-fix stop, clip left header (`bikeName`/`REC` pill) to `speedArea`, guard battery bar height on compact `800x480` displays, collapse empty top footer row cleanly, show GPS status & missing-permission `CarToast`, and avoid clobbering stale `BikeEntity` on Post-Trip save.

---

## v1.4.2 (Completed): Idle GPS Battery Drain Fix
- **Stop Idle Background GPS (`CockpitScreen.kt`, `EvSpeedCarCockpitScreen.kt`, `LocationTrackingService.kt`):**
  - Release the `"phone"` passive GPS caller in `CockpitScreen` on `ON_STOP` and `onDispose` (switching tabs, locking screen, or backgrounding the app) via `LocationTrackingService.stopPassiveIfRunning()`, preventing `PRIORITY_HIGH_ACCURACY` GPS from running 24/7 while idle.
  - Tie the `"car"` passive GPS caller in `EvSpeedCarCockpitScreen` to `onStart`/`onStop`/`onDestroy` so GPS stays active while EV Speed is visible on AARE (even with the phone screen locked) and turns off immediately when leaving EV Speed on AARE while not recording.
  - Restrict `START_STICKY` strictly to active recording/saving (`START_NOT_STICKY` for passive mode) and release `"phone"` passive GPS in `onTaskRemoved()` when swiped from Recents. Active Foreground Service trip recording remains uninterrupted when the screen is locked or backgrounded.

---

## v1.4.3 (Completed): AARE Top Alignment, 1% Calibration, EV Analytics & Maintenance Upgrade
- **AARE Top-Alignment & HUD Spacing (`EvSpeedCarSurfaceRenderer.kt`):** Aligned the top-left header (`EV SPEED`, bike name, and status badge) horizontally with the top-right `ActionStrip` buttons instead of pushing the speedometer down below `visibleArea.top`, giving the speedometer more vertical room and eliminating double top padding on the right HUD panel.
- **1% Battery Drop `Wh/km` Calibration (`EvRangeMath.kt`):** Lowered the minimum battery drop threshold for `Wh/km` calibration from `>= 2%` to `>= 1%` (retaining `>= 1.0 km` distance and `8-80 Wh/km` sanity bounds with distance-weighted blending).
- **EV Analytics Upgrade (`HistoryScreen.kt`, `EvRangeMath.kt`):** Added `This Month` | `All Time` period filter, switched EV vs Petrol savings to distance-based electricity cost (`km * Wh/km / 1000 * PLN tariff`) so savings stay accurate even without logged charges, added a 2x2 EV KPI grid (Distance + avg/trip, distance-weighted Actual vs Baseline `Wh/km`, Energy Used `kWh` + est. cost, and CO₂ Avoided + logged charge summary), and replaced `W1..W4` labels with `-3m / -2m / -1m / Minggu ini` (`-3w..-1w / This wk`).
- **EV Maintenance Polish (`ServiceScreen.kt`):** Added a Total Services & Total Service Cost summary card in the Service History tab, added inline Edit support for Service History logs, added a `Last serviced` date + odometer line to Schedule cards, and displayed average charging power (`~W` / `~kW`) on Charging Log rows when duration and kWh are entered.

---

## v1.4.4 (Completed): Cross-Tab UI/UX Cleanup, Contrast & Bug Fixes
- **Contrast, Theme Tokens & Disabled Controls (`Theme.kt`, `SettingsScreen.kt`, `ProfileScreen.kt`, `ServiceScreen.kt`, `PostTripSyncDialog.kt`, `MainActivity.kt`):**
  - Add WCAG AA-compliant `accentText` and `dangerText` tokens for Dark/Light surfaces (keeping `#3E6AE1` for filled buttons), strengthen hairline borders and progress-bar tracks, and remove hardcoded `color` overrides from `MaterialTheme.typography`.
  - Fix disabled `TextButton`/CTA buttons across all 4 tabs that currently override `LocalContentColor` and look enabled.
  - Strengthen active tab indicator affordance on portrait `NavigationBar` and landscape `NavigationRail`.
- **Settings Restructure & Safety (`SettingsScreen.kt`, `ChangelogScreen.kt`, `MainActivity.kt`):**
  - Reorganize 7 flat Settings cards into 5 clear groups (**General**, **Riding & Alerts**, collapsible **Cockpit Display**, **Data & Backup**, **Updates & About**); display `lastBackupAtMillis`, move 30-Day Backup Reminder into **Data & Backup**, and move Re-open First-Run Setup into **Updates & About**.
  - Style `Replace All` restore confirmation with danger styling and show inline `"Restoring..."` progress feedback during import/export.
  - Allow dismissing the Update dialog while `DownloadManager` runs in the background, check `POST_NOTIFICATIONS` on Android 13+ when enabling reminders, build footer repo URL from `settings.githubRepo`, add trailing chevron on Check Updates row, and whitelist `EXTRA_NAV_ROUTE` intents in `MainActivity`.
  - Update offline `ChangelogScreen` fallback entries beyond `v1.2.1` up to the latest release, avoid silently overwriting Indonesian notes with English online notes without a clear indicator, unify TopAppBar header size (`titleLarge`), and show an offline/retry indicator on fetch failure.
- **Data Integrity, Validation & Multi-Bike Fixes (`ProfileScreen.kt`, `ServiceScreen.kt`, `HistoryScreen.kt`, `TripDetailScreen.kt`, `Formatters.kt`, `FirstRunOnboardingDialog.kt`):**
  - Add inline numeric validation and clamping across `BatteryConfigDialog`, `SpeedoCalibrationDialog`, `BikeEditorDialog`, `BaseOdometerDialog`, `ServiceItemEditorDialog`, `LogServiceDialog`, `AddChargeDialog`, and `PostTripSyncDialog` (reject inverted SOC, stop `"12.345"`/`"-50000"` mis-parsing, handle intentional `0` tariff, avoid silent blank fallback, and keep `isKwhManuallyEdited` in sync during edit).
  - Fix multi-bike preference leakage in `ServiceScreen` (do not overwrite global PLN tariff with one-off SPKLU logs, mirror odometer/SOC safely, re-read fresh `BikeEntity` from Room), fix `HistoryScreen` querying raw `settings.activeBikeId` when fallback bike is shown, and replace remaining `bike.id == 1L` checks in `MainActivity` and `FirstRunOnboardingDialog`.
  - Reconcile parent `ServiceItemEntity.lastServiceOdometerKm` / `lastServiceDateMillis` when editing a Service History log, fix `ServiceStatusCalculator` edge cases (`NONE` urgency for null intervals, `"Due now"` on `0`, cap `dueSoon` below short intervals, local calendar day math), keep open Service dialogs from resetting on live Room emits, and close stale dialogs on bike switch.
  - Fix `HistoryScreen` hero savings title staying `"(This Month)"` in `All Time` mode, stop clamping negative net savings to `Rp 0`, add `EV Analytics` empty states (0 trips & empty current month), preserve full offline coordinate pairs in `compactDestinationLabel`, hoist `selectedPeriod` with `rememberSaveable`, and refresh date/month grouping across midnight/month rollovers.
  - Fix `TripDetailScreen` hanging forever on deleted/missing `tripId`, persist a per-trip `Wh/km` calibration flag to prevent double-blending across reopen/rotation, re-read fresh `BikeEntity` before saving, add double-tap guard + widget refresh on Delete, add `isFinite()` guards against `NaN` in `Formatters` and `SpeedProfileChartCard`, keep `End SOC` editable even when `autoCalibrateWhKm` is off, and add error handling + spinner for `Export CSV`/`Export GPX`.
- **Profile, Documents & Charging UX (`ProfileScreen.kt`, `ServiceScreen.kt`):**
  - Move Rider `SIM` expiry from per-bike `BikeEntity` to rider-level `AppPreferences`, add Clear/Remove button to STNK/Plate/SIM dates, and align `DatePickerDialog` with app Dark/Light theme.
  - Separate Rider Name field from cramped photo/delete row (auto-save / `ImeAction.Done` + prevent silent draft loss), disable editing active bike battery/odometer mid-recording, and move `Reset` away from `Cancel` in `SpeedoCalibrationDialog`.
  - Show saved charging GPS pins with a Clear button even when offline (and collect live fix reactively), hide misleading `+ Item` on the Service History tab, move `Edit`/`Delete` out of the cramped Schedule row into a roomy footer or edit dialog, and add a compact Schedule urgency summary strip (`Overdue · Due Soon · OK`).
- **History / Trip Detail Polish, Ergonomics & Bilingual ID/EN Parity:**
  - Raise interactive tap targets across all 4 tabs to `>= 44–48.dp`, add spacing between Edit/Delete icons, add `fillMaxWidth()` + `ImeAction.Next/Done` on dialog fields, match bottom padding across sub-tabs, and add `TextOverflow.Ellipsis` on narrow rows/labels (`"Minggu ini"`).
  - Move `Logged Charges` out of the `CO₂ Avoided` card, arrange `Share Touring Card` + `Export GPX` side-by-side on `TripDetailScreen`, and apply subtle dark-mode dimming to OSMDroid tiles in Carbon Dark mode.
  - Localize all remaining hardcoded English strings/errors in ID mode (`"Baseline"`, `"Est."`, `"Trip #"`, `"Charging"`, `"Panel ... vs GPS"`, `"Total ="`, `"Reset"`, backup/restore/export errors), fix singular/plural (`1 trip`, `1 bike`, `1 day left`), switch ASCII `"->"` to `"→"`, use `Locale.forLanguageTag("id-ID")` with consistent decimal/thousands formatting, and localize duration unit (`mnt`/`min`).

---

## v1.4.5 (Completed): Charging Analytics, Presets, Charge-Time Calculator, Battery Health & Swarm Bug Fixes
- **Charging Analytics & Smart Plug Efficiency (`ServiceScreen.kt`, `EvRangeMath.kt`, `HistoryScreen.kt`):**
  - Add a Charging summary card in the **Service -> Charging** tab with `This Month` | `All Time` filter showing session count, total `kWh`, total cost, average `Rp/kWh`, and charger efficiency (`%` battery delta Wh vs manual smart-plug wall `kWh`, plus estimated charging loss when manual meter readings are present).
  - Add customizable petrol comparison baseline (`petrolKmPerLiter`, `petrolPriceIdrPerLiter`, defaulting to `45 km/L` and `Rp 10,000/L`) so EV vs Petrol savings reflect real fuel prices and bike equivalents.
- **Editable Charging Tariff & Location Presets (`ChargingLogEntity`, `AddChargeDialog`, `AppPreferences.kt`):**
  - Seed default quick-pick presets (**Home PLN** using the default tariff, **Office Free** at `Rp 0/kWh`, and **SPKLU**) that users can add, edit, or delete without overwriting the global home PLN tariff used in EV Analytics.
  - Display saved `odometerKm` directly on each Charging Log row.
- **Battery Cycle Count (`EFC`) & Health Estimate (`BikeEntity.kt`, `ProfileScreen.kt`, `ServiceScreen.kt`):**
  - Track battery chemistry per bike (`Li-ion / NMC` ~800–1,000 cycles vs `LFP` ~2,000–3,000 cycles, or custom rated cycles) and optional `initialBatteryCycles` inside `BatteryConfigDialog` (`ProfileScreen.kt`).
  - Compute Equivalent Full Cycles (`EFC = initialCycles + cumulativeChargedSocPct / 100` or energy-based from charging logs) and display a clean battery health/lifecycle summary card on the **Charging** tab.
- **Charge-Time Estimator Calculator (`ServiceScreen.kt`, `BikeEntity.kt`):**
  - Store optional `chargerWattage` per bike in `BatteryConfigDialog` and add an in-screen **Charge-Time Calculator** card on the **Charging** tab estimating duration (`current % -> 80% / 90% / 100%`) plus estimated `kWh` and cost, intentionally **without** background timer notifications or exact alarms to keep battery use and permissions minimal.
- **Backward-Compatible Schema & Backup (`AppDatabase.kt`, `BackupManager.kt`, `BackupCodec.kt`, `BackupMerger.kt`):**
  - Add Room migration for the new per-bike battery fields (`batteryChemistry`, `ratedCycles`, `initialBatteryCycles`, `chargerWattage`) and editable charging presets.
  - Export/import all new fields and the custom petrol baseline in `.json` backups (both `Replace` and `Merge` modes) with safe defaults when restoring older backup files.

---

## v1.4.6 (Completed): Trip Start-End Time & Per-Trip Wh/km
- **History & Trip Detail Enhancements (`HistoryScreen.kt`, `TripDetailScreen.kt`, `Formatters.kt`):**
  - Display exact start and end times (`HH:mm–HH:mm`) on each trip row in Ride History and in the Trip Detail subtitle header.
  - Display each trip's actual 1-decimal `Wh/km` efficiency (computed strictly from that trip's SOC drop and GPS distance, omitted when `< 1 km`, `0%` drop, or outside `8–80 Wh/km`) as a dedicated chip in History and in Trip Detail.

---

## v1.4.7 (Completed): Polish & UX Tweaks
- **Charge-Time Calculator Stepper (`ChargingSections.kt`):**
  - Change Current Battery `-` / `+` stepper buttons in **Charge-Time Calculator** from `5%` increments to `1%` increments (`-1%` / `+1%`) for exact SOC input.

---

## v1.4.8 (Completed): Android Auto / AARE Day-Night Auto-Sync & Charging UX
- **AARE Day/Night Host Configuration Handling (`EvSpeedCarAppService.kt`, `EvSpeedCarCockpitScreen.kt`, `EvSpeedCarSurfaceRenderer.kt`):**
  - Override `Session.onCarConfigurationChanged(newConfiguration)` so host Day/Night transitions (e.g., entering and exiting tunnels on Android Auto / AARE) immediately update `carContext.isDarkMode` and refresh both the Car surface and `ActionStrip` template (`renderSurface()` + `invalidate()`).
  - Sync AARE cockpit theme automatically with `carContext.isDarkMode` by default, while keeping the top-right Sun/Moon button as an in-session manual override that resets automatically whenever the host Day/Night mode changes again.
- **Log Charging Default Start Battery (`ServiceScreen.kt`):**
  - Seed **Start Battery (%)** and initial auto-estimated `kWh` in `AddChargeDialog` from the active bike's last known battery SOC (`activeBike.lastSocPct` fallback `settings.lastSocPct`) instead of hardcoding `25%`.
