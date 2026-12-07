<p align="center">
  <img src="docs/logo.svg" alt="EV Speed" width="112" />
</p>

<h1 align="center">EV Speed</h1>

<p align="center">
  <strong>Aplikasi speedometer GPS, perekam rute, dan perawatan motor listrik Android yang ringan, privat, dan offline-first.</strong><br/>
  Tanpa akun, tanpa server, tanpa iklan. Seluruh rute dan catatan servis tersimpan langsung di perangkat Anda.
</p>

<p align="center">
  <a href="https://github.com/binolus/ev-speed/releases/latest">
    <img src="https://img.shields.io/github/v/release/binolus/ev-speed?label=Unduh%20APK&color=3E6AE1&style=for-the-badge" alt="Unduh APK Terbaru" />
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

## Fitur Utama

- **Speedometer GPS Real-Time (Kokpit)**: baca kecepatan asli berbasis GPS dengan filter anti-drift saat berhenti, *EMA smoothing*, angka tabular stabil untuk holder stang, layar tetap menyala (*keep screen on*), serta indikator akurasi GPS.
- **Tampilan Gaya Tesla (Siang & Malam)**: mode bawaan **Carbon Dark** (`#171A20`) untuk berkendara malam dan toggle cepat ke **Tesla White** (`#FFFFFF`) untuk visibilitas siang hari, dengan aksen tunggal Electric Blue (`#3E6AE1`).
- **Perekaman Rute Background (Start -> Stop)**: berjalan melalui Android `ForegroundService` (`location`) sehingga koordinat tetap terekam walau layar mati atau HP disimpan di kantong.
- **Peta Rute & Reverse Geocoding**: tampilkan garis rute di atas OpenStreetMap (OSMDroid) tanpa perlu API key, lengkap dengan geser 1 jari yang mulus, tombol Fokus rute, serta konversi otomatis titik awal dan tujuan menjadi nama wilayah.
- **Riwayat Per Tanggal & Kartu Touring PNG**: daftar perjalanan dikelompokkan per tanggal (**Hari Ini**, **Kemarin**, dan **Hari, Tanggal**) beserta ekspor kartu ringkasan `1080x1350` PNG ke Android Share Sheet.
- **Perawatan Khusus Motor Listrik (Tab Servis)**: pantau komponen EV yang terhubung langsung ke akumulasi odometer GPS + odometer awal motor, catat riwayat servis dan biaya, serta terima notifikasi pengingat lokal saat komponen mendekati jatuh tempo.
- **Backup & Restore `.json` (Android SAF)**: ekspor seluruh riwayat perjalanan, odometer awal, pengaturan, dan catatan servis ke satu file `.json` (bisa disimpan ke memori HP atau Google Drive) lalu pulihkan kapan saja.
- **Cek Pembaruan Otomatis (GitHub Releases)**: cek rilis APK terbaru langsung dari menu **Atur -> Cek Update Terbaru**, unduh dari aplikasi, dan pasang langsung tanpa kehilangan data (ditandatangani dengan keystore rilis yang konsisten).

---

## Komponen Perawatan EV Bawaan

Motor listrik tidak memerlukan ganti oli mesin, busi, atau filter udara. EV Speed memantau komponen berikut secara otomatis berdasarkan kilometer GPS:

| Komponen | Interval Jarak | Interval Waktu | Catatan |
| :--- | :--- | :--- | :--- |
| **Kampas Rem Depan** | 6.000 km | 180 hari | Cek ketebalan kampas dan cakram |
| **Kampas Rem Belakang** | 6.000 km | 180 hari | Cek ketebalan kampas atau tromol |
| **Minyak Rem** | 12.000 km | 365 hari | Kuras DOT 3 / DOT 4 berkala |
| **Ban & Tekanan Angin** | 1.000 km | 30 hari | Cek tekanan PSI dan keausan tapak |
| **Bearing Roda & Komstir** | 10.000 km | 365 hari | Periksa getaran atau bunyi di roda |
| **Sokbreker & Kaki-kaki** | 12.000 km | 365 hari | Cek kebocoran seal dan redaman |
| **V-Belt / Rantai (Mid-Drive)** | 8.000 km | 240 hari | Dapat dihapus jika memakai hub motor |
| **Cek Kelistrikan & Controller** | 10.000 km | 180 hari | Cek konektor baterai, MCB, dan firmware |

Anda juga dapat menambah komponen kustom atau mengubah odometer awal motor kapan saja dari menu **Servis** maupun **Atur**.

---

## Cara Pasang (Android)

1. Buka halaman [**Releases Terbaru**](https://github.com/binolus/ev-speed/releases/latest) dan unduh file `EVSpeed-v*.apk`.
2. Buka file APK di perangkat Android Anda (izinkan *Pasang aplikasi tidak dikenal* jika diminta).
3. Saat pertama kali dibuka, berikan izin **Lokasi Presisi** (disarankan memilih *Izinkan sepanjang waktu* agar rekaman rute tetap stabil saat layar mati).
4. Untuk pembaruan berikutnya, buka tab **Atur -> Update via GitHub Releases -> Cek Update Terbaru**; data trip dan riwayat servis tetap aman saat diperbarui.

---

## Build dari Source

Prasyarat: **JDK 21** dan **Android SDK** (compileSdk 35, minSdk 26 / Android 8.0+).

```bash
git clone https://github.com/binolus/ev-speed.git
cd ev-speed
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Output APK debug akan tersimpan di `app/build/outputs/apk/debug/app-debug.apk`.

> Untuk menandatangani rilis produksi dengan keystore sendiri, buat `keystore.properties` di root proyek berisi `storeFile`, `storePassword`, `keyAlias`, dan `keyPassword` (file ini sudah dikecualikan di `.gitignore`), lalu jalankan `./gradlew assembleRelease`.

---

## Catatan Pengembangan

Aplikasi ini dibangun menggunakan **Kotlin + Jetpack Compose** dengan Room Database, Google Play Services Location (`FusedLocationProviderClient`), dan OpenStreetMap (`osmdroid`), serta diuji di perangkat Android pribadi sebelum dirilis.

## Desain & Roadmap

- Panduan visual (sistem desain Tesla Dual-Mode): [DESIGN.md](DESIGN.md)
- Rencana pengembangan fitur (`v0.3` log charging & kalibrasi speedo, `v0.4` multi-motor & ekspor GPX): [ROADMAP.md](ROADMAP.md)

## Lisensi

Dirilis di bawah lisensi **GNU General Public License v3.0 (GPLv3)**, lihat file [LICENSE](LICENSE).
