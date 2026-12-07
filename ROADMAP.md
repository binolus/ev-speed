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

## v0.3 (Planned): Battery Pack, Range Estimator, Inclinometer & Calibration
- **Battery Pack Configuration:** Configure battery voltage and capacity (e.g., `72V 48Ah`, automatically calculating `3,456 Wh`).
- **Start-Trip Battery `%` Prompt:** Prompt for current battery percentage when tapping Start Trip so each ride records battery usage.
- **Real-Time Battery & Remaining Range Estimator:** Estimate live remaining battery `%` and remaining range (`km`) from battery Wh, starting SOC `%`, and riding consumption modes (`Eco`, `Normal`, `Sport` Wh/km).
- **Inclinometer & Elevation:** Real-time road slope angle with `0°` calibration plus GPS altitude readout.
- **Charging Log:** Record start/end battery `%`, energy (`kWh`), electricity tariff/cost, and charging duration.
- **Panel Speedo vs GPS Calibration:** Compare dashboard speed (e.g., `65 km/h`) against true GPS (`50 km/h`) to display real-time percentage deviation.

## v0.4 (Planned): Multi-Motor Garage, Auto-Pause & Documents
- **Multi-Motor Garage:** Separate odometers, ride history, battery specs, and service schedules per motorcycle.
- **Traffic-Light Auto-Pause:** Automatically pause active trip duration when stationary past a configurable threshold.
- **Document Reminders:** Track annual registration tax (STNK), 5-year plate renewal, and driver's license expiry.
- **GPX Export:** Export and share standard `.gpx` route files.
