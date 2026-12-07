<p align="center">
  <img src="docs/logo.svg" alt="EV Speed" width="112" />
</p>

<h1 align="center">EV Speed</h1>

<p align="center">
  <strong>A lightweight, private, offline-first Android GPS speedometer, route recorder, and maintenance logbook built for electric motorcycles.</strong><br/>
  No account, no server, no ads. All ride routes and EV service logs stay on your device.
</p>

<p align="center">
  <a href="https://binolus.github.io/ev-speed/">
    <img src="https://img.shields.io/badge/Website-binolus.github.io%2Fev--speed-3E6AE1?style=for-the-badge" alt="Official Landing Page" />
  </a>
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

- **Yadea GT80-Style Portrait & Landscape HUD + Live Google Maps Turn-by-Turn**: clean Portrait (`40:60`) and Landscape (`58:42`) handlebar layouts with a 10-segment battery indicator, optional Android `NotificationListenerService` Google Maps maneuver arrows + distance + ETA, or a centered full-screen speedometer when navigation HUD is disabled.
- **Audio/Haptic Speed & Low-Battery Alerts + Smart Auto-Dim**: configurable tone/vibration alerts for speed limits and low battery `%`, plus automatic screen dimming while paused at traffic lights.
- **Tesla-Inspired Dual Theme**: defaults to **Carbon Dark** (`#171A20`) for night riding with an instant switch to **Tesla White** (`#FFFFFF`) for bright daylight, paired with a single Electric Blue (`#3E6AE1`) accent.
- **Multi-Motor Garage with Rider & Bike Profile Photos**: manage multiple electric motorcycles with local rider/bike avatar photos, first-run onboarding setup, separate odometers, battery specs (`V`, `Ah`, `Wh/km`), ride histories, charging logs (with GPS pins), service schedules, and speedo calibrations.
- **Background Route Recording, Traffic-Light Auto-Pause & Quick Settings Tile**: start/stop from Cockpit or Android Quick Settings Tile, with configurable red-light Auto-Pause (`5s`, `10s`, `15s`, `30s`).
- **Speed Heatmap, Route Map, Charts, GPX & CSV Export**: color-coded OSMDroid route segments (`<30`, `30-60`, `>60 km/h`), Canvas speed profile charts, auto-calibrate `Wh/km` baseline, `.gpx` 1.1 & `.csv` exports, and `1080x1350` PNG touring cards.
- **Monthly EV Analytics & Savings vs Petrol (History Tab)**: track monthly km, average `Wh/km`, weekly distance chart, charging spend (`IDR/km`), and estimated savings vs petrol motorcycles.
- **EV Maintenance, Charging Log & Document Reminders (Service Tab)**: tracks 8 customizable EV components linked to GPS + initial bike odometer, records service logs and charging sessions (`kWh`, cost, & GPS location pin), and tracks annual STNK tax, 5-year plate renewal, and SIM expiries.
- **Full Bilingual UI (Indonesian & English)**: switch languages anytime inside **Profile**, including default EV service items and reminders.
- **Local `.json` Backup & Restore + 30-Day Reminder**: export/restore everything via Android SAF and receive periodic 30-day backup reminders via `WorkManager`.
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
- Feature roadmap (`v0.1` through `v1.0.0` Yadea GT80 HUD, Google Maps live turn-by-turn, rider/bike photos, EV analytics & alerts): [ROADMAP.md](ROADMAP.md)

## License

Released under the **GNU General Public License v3.0 (GPLv3)**, see [LICENSE](LICENSE).
