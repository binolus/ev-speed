# ROADMAP.md: EV Speed

Dokumen ini mencatat cakupan **v0.1** yang dibangun sekarang serta fitur lanjutan khusus pengguna motor listrik untuk versi berikutnya.

## v0.1 (Rilis Awal / Uji Lapangan)
Fokus pada akurasi GPS, perekaman rute di latar belakang, dan pembuktian selisih kecepatan asli vs speedometer bawaan motor:
- **Speedometer Real-Time (GPS):** Kecepatan (km/jam) dengan *deadband* anti-drift saat berhenti dan *EMA smoothing*, trip meter (km), *top speed* (km/jam), serta *keep screen on* saat di layar Kokpit.
- **Catat Rute Background (Start -> Stop):** `ForegroundService` khusus lokasi dengan notifikasi aktif sehingga perekaman tetap berjalan walau layar mati atau HP di saku.
- **Peta Rute & Reverse Geocoding:** Setelah Stop, rute langsung tersimpan di Room, menampilkan garis rute pada peta OpenStreetMap (OSMDroid), mengubah titik awal dan tujuan menjadi nama lokasi (misalnya "Cimahi -> Lembang"), serta mencatat jarak, durasi, rata-rata kecepatan, dan top speed.
- **Share Kartu Touring:** Ekspor gambar ringkasan (1080x1350 PNG) berisi garis rute mini, asal -> tujuan, tanggal, dan metrik perjalanan lewat Android Share Sheet.

---

## v0.2: Tampilan Gaya Tesla, Auto-Update GitHub, Backup & Perawatan EV (Selesai)
- **Perbaikan Uji Lapangan v0.1:** Peta rute OSMDroid mendukung geser 1 jari yang mulus tanpa tercuri scroll halaman, kamera tidak reset saat alamat selesai dimuat, tombol **Fokus** rute, serta pengelompokan riwayat perjalanan per tanggal (**Hari Ini**, **Kemarin**, dan **Hari, Tanggal**).
- **Penyegaran UI Gaya Tesla (Siang & Malam):** Mode default **Carbon Dark** (`#171A20`) dengan toggle **Tesla White** (`#FFFFFF`), aksen tunggal Electric Blue (`#3E6AE1`), tombol `4dp` tanpa bayangan/gradasi, serta Kartu Touring PNG bergaya Tesla.
- **Perawatan Khusus Motor Listrik (Tab Servis):** 8 komponen bawaan EV (Kampas Rem Depan/Belakang, Minyak Rem, Ban & Tekanan Angin, Bearing Roda, Sokbreker, V-Belt/Rantai, Kelistrikan/Controller) + komponen kustom, terhubung otomatis ke odometer GPS + odometer awal motor, catatan riwayat servis & biaya, serta notifikasi pengingat lokal.
- **Backup & Restore Data (`.json`):** Ekspor seluruh trip, odometer awal, pengaturan, dan catatan servis EV ke satu file `.json` serta restore kapan saja lewat Android file picker.
- **Auto-Update via GitHub Releases (`binolus/ev-speed`):** Cek rilis terbaru lewat GitHub Releases API, unduh APK rilis dari dalam aplikasi, dan pasang lewat Android Package Installer dengan keystore permanen (`evspeed_release.jks`).

## v0.3: Log Charging, Real-World Range & Kalibrasi Speedo
- **Catatan Pengisian Daya (Charging Log):** Catat persentase awal -> akhir baterai, energi (kWh), tarif/biaya listrik (PLN rumah atau SPKLU), dan waktu cas.
- **Real-World Range Tracker:** Menghitung jarak tempuh asli (km GPS) per 100% baterai atau per siklus cas berdasarkan gaya berkendara.
- **Kalibrasi Selisih Speedo Panel vs GPS:** Input pembacaan speedometer motor (misal 65 km/jam) vs GPS (50 km/jam) untuk menampilkan persentase deviasi motor secara real-time.

## v0.4: Garasi Multi-Motor, Auto-Pause & Dokumen
- **Garasi Multi-Motor:** Pisahkan odometer, riwayat rute, dan jadwal servis untuk lebih dari satu motor.
- **Auto-Pause Lampu Merah:** Jeda perhitungan durasi aktif otomatis saat motor berhenti lebih dari ambang detik tertentu agar kecepatan rata-rata lebih akurat.
- **Pengingat Dokumen:** Jatuh tempo pajak STNK tahunan, ganti plat 5 tahunan, dan masa berlaku SIM.
- **Ekspor GPX:** Simpan atau bagikan file rute standar `.gpx`.
