<p align="center">
  <img src="docs/logo.svg" alt="EV Speed" width="112" />
</p>

<h1 align="center">EV Speed</h1>

<p align="center">
  <strong>A lightweight, private, offline-first Android GPS speedometer, route recorder, and maintenance logbook built for electric motorcycles.</strong><br/>
  No account, no server, no ads. All ride routes and EV service logs stay on your device.
</p>

<p align="center">
  <a href="https://github.com/binolus/ev-speed/releases/latest">
    <img src="https://img.shields.io/github/v/release/binolus/ev-speed?label=Download%20APK&color=3E6AE1&style=for-the-badge" alt="Download Latest APK" />
  </a>
  <a href="https://github.com/binolus/ev-speed/actions/workflows/ci.yml">
    <img src="https://img.shields.io/github/actions/workflow/status/binolus/ev-speed/ci.yml?branch=main&label=CI&style=for-the-badge" alt="CI Status" />
  </a>
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-171A20?style=for-the-badge&logo=android&logoColor=white" alt="Android 8.0+" />
  <a href="LICENSE">
    <img src="https://img.shields.io/github/license/binolus/ev-speed?color=22C55E&style=for-the-badge" alt="GPLv3 License" />
  </a>
</p>

---

## Key Features

- **Real-Time GPS Speedometer, Range & Inclinometer (Cockpit)**: measures true GPS speed with stationary anti-drift deadband, EMA smoothing, tabular numerals (`tnum`), live estimated battery `%` and remaining range (`km`) from a per-bike `Wh/km` baseline, road slope angle with 1-tap `0°` calibration, GPS elevation, and panel-vs-GPS speed deviation readout.
- **Tesla-Inspired Dual Theme**: defaults to **Carbon Dark** (`#171A20`) for night riding with an instant switch to **Tesla White** (`#FFFFFF`) for bright daylight, paired with a single Electric Blue (`#3E6AE1`) accent.
- **Multi-Motor Garage**: manage multiple electric motorcycles with separate odometers, battery specs (`V`, `Ah`, `Wh/km`), ride histories, charging logs, service schedules, and speedo calibrations.
- **Background Route Recording & Traffic-Light Auto-Pause**: prompts for starting battery `%`, records GPS coordinates via Android `ForegroundService` (`location`) with screen off, and automatically pauses active trip duration at red lights (`5s`, `10s`, `15s`, `30s` configurable).
- **Route Map, Reverse Geocoding & GPX Export**: displays recorded routes on OpenStreetMap (`osmdroid`) with zero API keys required, smooth 1-finger panning, a route Focus button, automatic start/end place-name lookup, and standard `.gpx` 1.1 route export via Share Sheet.
- **Date-Grouped History & Touring Cards**: groups trips by date (**Today**, **Yesterday**, or weekday/date) filtered by the active bike, with battery usage and `1080x1350` PNG summary cards.
- **EV Maintenance, Charging Log & Document Reminders (Service Tab)**: tracks 8 customizable EV components linked to GPS + initial bike odometer, records service logs and charging sessions (`kWh` & cost), and tracks annual STNK tax, 5-year plate renewal, and driver's license (SIM) expiry reminders.
- **Full Bilingual UI (Indonesian & English)**: switch languages anytime inside **Settings**, including default EV service items and reminders.
- **Local `.json` Backup & Restore (Android SAF)**: export all garages, GPS routes, odometers, battery specs, charging logs, document dates, and service history into a single `.json` file and restore anytime.
- **Background GitHub Updater & Offline Release Notes**: checks `binolus/ev-speed` Releases with formatted Markdown changelogs, downloads APKs in the background via Android `DownloadManager` with auto-cleanup, and notifies periodically via `WorkManager`.

---

## Default EV Service Components

Electric motorcycles do not use engine oil, spark plugs, or air filters. EV Speed tracks EV-relevant components automatically against true GPS kilometers (all editable on tap):

| Component | Distance Interval | Time Interval | Notes |
| :--- | :--- | :--- | :--- |
| **Front Brake Pads** | 6,000 km | 180 days | Inspect pad thickness and rotor |
| **Rear Brake Pads** | 6,000 km | 180 days | Inspect pad or drum shoe wear |
| **Brake Fluid** | 12,000 km | 365 days | Flush DOT 3 / DOT 4 periodically |
| **Tires & Pressure** | 1,000 km | 30 days | Check PSI and tread wear |
| **Wheel & Steering Bearings** | 10,000 km | 365 days | Check wheel play or noise |
| **Suspension & Chassis** | 12,000 km | 365 days | Inspect fork seals and damping |
| **V-Belt / Chain (Mid-Drive)** | 8,000 km | 240 days | Remove if using a hub motor |
| **Electrical & Controller Check** | 10,000 km | 180 days | Inspect battery connectors, MCB, and firmware |

---

## Installation (Android)

1. Open [**Latest Releases**](https://github.com/binolus/ev-speed/releases/latest) and download `EVSpeed-v*.apk`.
2. Open the APK on your Android device (allow *Install unknown apps* if prompted).
3. Grant **Precise Location** permission when prompted (choose *Allow all the time* for reliable background recording with the screen locked).
4. For future updates, open **Settings -> Update via GitHub Releases -> Check for Updates**; your trips and maintenance logs remain intact.

---

## Build from Source

Requirements: **JDK 21** and **Android SDK** (`compileSdk 35`, `minSdk 26` / Android 8.0+).

```bash
git clone https://github.com/binolus/ev-speed.git
cd ev-speed
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Debug APK output path: `app/build/outputs/apk/debug/app-debug.apk`.

> To sign production releases with your own keystore, create `keystore.properties` in the project root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword` (excluded via `.gitignore`), then run `./gradlew assembleRelease`.

---

## Development Notes

Built natively with **Kotlin + Jetpack Compose**, Room Database, Google Play Services Location (`FusedLocationProviderClient`), and OpenStreetMap (`osmdroid`), and field-tested on a personal Android device before release.

## Design & Roadmap

- Visual design specification (Tesla Dual-Mode): [DESIGN.md](DESIGN.md)
- Feature roadmap (`v0.3` battery pack, range estimator & inclinometer, `v0.4` multi-motor garage & GPX export): [ROADMAP.md](ROADMAP.md)

## License

Released under the **GNU General Public License v3.0 (GPLv3)**, see [LICENSE](LICENSE).
