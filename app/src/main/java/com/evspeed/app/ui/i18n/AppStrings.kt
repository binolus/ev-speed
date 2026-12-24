package com.evspeed.app.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.evspeed.app.data.AppLanguage

interface AppStrings {
    // Bottom nav
    val navCockpit: String
    val navHistory: String
    val navService: String
    val navSettings: String

    // Cockpit
    val switchToLight: String
    val switchToDark: String
    val recordingBadge: String
    val autoPausedBadge: String
    val gpsPermissionNeededChip: String
    val gpsSearchingChip: String
    val speedUnit: String
    val tripLabel: String
    val topSpeedLabel: String
    val durationLabel: String
    val batteryEstLabel: String
    val rangeEstLabel: String
    val slopeLabel: String
    val elevLabel: String
    val zeroCalibratedHint: String
    val panelSpeedApproxPrefix: String
    val savingRoute: String
    val enableLocationCta: String
    val stopAndSaveCta: String
    val startRouteCta: String
    val closeAction: String
    val permissionTitle: String
    val permissionBody: String
    val grantLocationCta: String
    val backgroundBannerText: String
    val settingsAction: String
    val startSocDialogTitle: String
    val startSocDialogBody: String
    val skipSocAction: String
    val startNowAction: String
    val switchBikeTitle: String

    // History
    val historyTitle: String
    val storedGpsOdometer: String
    val totalTripsLabel: String
    val emptyHistoryTitle: String
    val emptyHistoryBody: String
    val openCockpitCta: String
    val tripCountUnit: String
    val topShortLabel: String
    val durationShortLabel: String
    val batteryLabel: String

    // Trip Detail
    val tripDetailTitle: String
    val backContentDesc: String
    val deleteRouteContentDesc: String
    val loadingTrip: String
    val distanceLabel: String
    val averageLabel: String
    val creatingCard: String
    val shareTouringCard: String
    val exportGpxCta: String
    val exportingGpx: String
    val deleteTripTitle: String
    val deleteTripBody: String
    val deleteAction: String
    val cancelAction: String
    val focusRouteContentDesc: String
    val startPointMarker: String
    val endPointMarker: String
    val shareCardFailedPrefix: String

    // Service & Charging
    val serviceTitle: String
    val addComponentShort: String
    val logChargeShort: String
    val currentMotoOdometer: String
    val setOdoAction: String
    val scheduleTabPrefix: String
    val historyTabPrefix: String
    val chargingTabPrefix: String
    val emptyServiceTitle: String
    val emptyServiceBody: String
    val addComponentAction: String
    val emptyLogsTitle: String
    val emptyLogsBody: String
    val viewScheduleAction: String
    val emptyChargingTitle: String
    val emptyChargingBody: String
    val logChargeAction: String
    val totalChargingEnergyLabel: String
    val totalChargingCostLabel: String
    val logChargeTitle: String
    val startSocField: String
    val endSocField: String
    val chargeDurationField: String
    val tariffField: String
    val saveChargeAction: String
    val deleteChargeTitle: String
    val statusOverdue: String
    val statusDueSoon: String
    val statusOk: String
    val overdueByKmPrefix: String
    val remainingKmPrefix: String
    val overdueByDaysPrefix: String
    val remainingDaysPrefix: String
    val daysUnit: String
    val noIntervalLabel: String
    val logServiceAction: String
    val editComponentAction: String
    val deleteComponentTitle: String
    val deleteComponentBodySuffix: String
    val deleteLogTitle: String
    val baseOdoTitle: String
    val baseOdoBody: String
    val baseOdoField: String
    val postTripOdoSyncTitle: String
    val postTripOdoSyncBody: String
    val saveAction: String
    val addComponentTitle: String
    val editComponentTitle: String
    val componentNameLabel: String
    val componentNameHint: String
    val intervalKmLabel: String
    val intervalDaysLabel: String
    val lastServiceOdoLabel: String
    val notesOptionalLabel: String
    val logServiceTitlePrefix: String
    val serviceOdoLabel: String
    val costOptionalLabel: String
    val workshopNotesLabel: String
    val saveServiceAction: String

    // Settings, Garage, Auto-Pause, Documents, Calibration & Updater
    val settingsTitle: String
    val appearanceTitle: String
    val appearanceBody: String
    val themeNightLabel: String
    val themeDayLabel: String
    val languageTitle: String
    val languageBody: String
    val garageTitle: String
    val addBikeCta: String
    val editBikeTitle: String
    val addBikeTitle: String
    val bikeNameLabel: String
    val bikePlateLabel: String
    val avgWhPerKmLabel: String
    val deleteBikeTitle: String
    val deleteBikeBody: String
    val activeBadge: String
    val autoPauseTitle: String
    val autoPauseBody: String
    val autoPauseThresholdLabel: String
    val documentsTitle: String
    val docStnkLabel: String
    val docPlateLabel: String
    val docSimLabel: String
    val docNotSet: String
    val docExpiredPrefix: String
    val docDueInPrefix: String
    val batteryConfigTitle: String
    val batteryVoltageLabel: String
    val batteryAhLabel: String
    val tariffShortLabel: String
    val calibrationTitle: String
    val calibrationEmptyBody: String
    val calibrationPanelField: String
    val calibrationGpsField: String
    val totalEvOdometerTitle: String
    val changeAction: String
    val backupRestoreTitle: String
    val backupRestoreBody: String
    val exportJsonCta: String
    val restoreJsonCta: String
    val preparingBackup: String
    val readingBackup: String
    val restoreDialogTitle: String
    val restoreNowAction: String
    val checkUpdatesRowTitle: String
    val checkUpdatesRowSubtitlePrefix: String
    val changelogRowTitle: String
    val changelogRowSubtitle: String
    val autoUpdateNotifyTitle: String
    val autoUpdateNotifyBody: String
    val checkingGithub: String
    val appUpToDatePrefix: String
    val noReleaseYetPrefix: String
    val newVersionAvailablePrefix: String
    val downloadingBgHint: String
    val downloadAndInstallCta: String
    val unknownSourcesHint: String
    val installedBadge: String
    val changelogTitle: String
    val badgeNew: String
    val badgeFix: String
    val badgeImprovement: String
    val settingsFooterSuffix: String

    // v1.0.0 Additions
    val gmapsHudTitle: String
    val gmapsHudBody: String
    val gmapsPermissionGranted: String
    val gmapsPermissionMissing: String
    val grantNotificationAccess: String
    val etaShortLabel: String
    val speedAlertPrefix: String
    val speedLimitLabel: String
    val alertOffLabel: String
    val lowBatteryAlertLabel: String
    val autoCalibrateTitle: String
    val autoCalibrateBody: String
    val calibrateWhKmPromptPrefix: String
    val calibrateApplyCta: String
    val actualEndSocLabel: String
    val smartScreenTitle: String
    val smartScreenBody: String
    val backupReminderTitle: String
    val backupReminderBody: String
    val riderProfileTitle: String
    val riderNameLabel: String
    val pickPhotoAction: String
    val removePhotoAction: String
    val bikePhotoHint: String
    val analyticsTabLabel: String
    val exportCsvCta: String
    val evSavingsTitle: String
    val evSavingsComparePrefix: String
    val monthlyDistanceLabel: String
    val avgWhKmStatLabel: String
    val speedProfileTitle: String
    val speedHeatmapHint: String
    val chargingLocationLabel: String
    val pinCurrentGpsCta: String
    val gpsPinnedPrefix: String
    val onboardingWelcomeTitle: String
    val onboardingStep1Title: String
    val onboardingStep2Title: String
    val onboardingStep3Title: String
    val onboardingNextCta: String
    val onboardingBackCta: String
    val onboardingFinishCta: String
    val reopenOnboardingCta: String
    val quickBatterySyncTitle: String
    val quickBatterySyncBody: String
    val rainLockAction: String
    val rainLockHint: String
    val postTripSyncTitle: String
    val postTripSyncBody: String
    val applyAutoCalibrateLabel: String
    val chargeKwhField: String
    val editChargeTitle: String
    val autoLabel: String
    val weeklyChartTitle: String
    val avgShortLabel: String
    val baselineUnchangedHint: String
    val cockpitDisplayTitle: String
    val cockpitDisplayBody: String
    val toggleBikeSpeedoLabel: String
    val toggleCockpitTripLabel: String
    val toggleCockpitDurationLabel: String
    val toggleCockpitBatteryLabel: String
    val toggleCockpitRangeLabel: String
    val toggleCockpitAvgEffLabel: String
    val restoreModeMergeLabel: String
    val restoreModeReplaceLabel: String
    val restoreMergeHint: String
    val restoreReplaceHint: String
    val githubRepoLinkLabel: String
    val websiteLinkLabel: String
    val savedBadge: String
    val grantedBadge: String
    val deviationPrefix: String
    val chargesShortUnit: String
    val periodThisMonthLabel: String
    val periodAllTimeLabel: String
    val actualEfficiencyLabel: String
    val estimatedEnergyLabel: String
    val co2SavedLabel: String
    val thisWeekShortLabel: String
    val petrolRefFootnote: String
    val loggedChargesLabel: String
    val totalServiceCostLabel: String
    val totalServicesCountLabel: String
    val lastServicedPrefix: String
    val editServiceLogTitlePrefix: String
    val evSavingsAllTimeTitle: String
    val evMoreCostlyLabel: String
    val allTimeDistanceLabel: String
    val baselinePrefix: String
    val estPrefix: String
    val tripNotFoundTitle: String
    val tripNotFoundBody: String
    val exportGpxFailedPrefix: String
    val exportCsvFailedPrefix: String
    val dueNowLabel: String
    val clearAction: String
    val resetAction: String
    val totalPrefix: String
    val panelShortLabel: String
    val invalidNumberError: String
    val settingsSectionGeneral: String
    val settingsSectionRiding: String
    val settingsSectionData: String
    val settingsSectionAbout: String
    val lastBackupPrefix: String
    val noBackupYetLabel: String
    val restoringBackupStatus: String
    val restoreConfirmReplaceAction: String
    val offlineCachedHint: String
    val englishNotesNotice: String
    val retryAction: String
    val notificationPermissionHint: String
    val periodEmptyHint: String
    val switchToAllTimeCta: String
    val alreadyCalibratedHint: String
    val calibrationEligibilityHint: String
    val updateAvailableDotDesc: String
    val backupExportFailedPrefix: String
    val backupRestoreFailedPrefix: String
    val backupInvalidFilePrefix: String
    val downloadFailedPrefix: String
    val deleteLogBody: String
    val deleteChargeBody: String
    val clearPinAction: String
    val noIntervalStatus: String

    // v1.4.5: Charging Analytics, Presets, Battery Health & Charge-Time Calculator
    val chargingSessionsLabel: String
    val avgTariffLabel: String
    val chargerEfficiencyLabel: String
    val smartPlugHint: String
    val smartPlugSessionsPrefix: String
    val chargingLossPrefix: String
    val batteryHealthTitle: String
    val efcCyclesLabel: String
    val ratedCyclesLabel: String
    val initialCyclesLabel: String
    val batteryChemistryLabel: String
    val chemCustomLabel: String
    val chargerWattageLabel: String
    val estSohLabel: String
    val sohNotePrefix: String
    val chargeTimeTitle: String
    val currentSocLabel: String
    val targetSocLabel: String
    val estDurationLabel: String
    val estWallKwhLabel: String
    val estCostLabel: String
    val chargerWattageMissingHint: String
    val efficiencyBasisPrefix: String
    val chargingPresetsLabel: String
    val managePresetsAction: String
    val addPresetTitle: String
    val editPresetTitle: String
    val presetNameLabel: String
    val presetUsesDefaultPlnLabel: String
    val deletePresetTitle: String
    val deletePresetBody: String
    val presetEmptyHint: String
    val petrolBaselineTitle: String
    val petrolKmPerLiterLabel: String
    val petrolPricePerLiterLabel: String
    val editBaselineAction: String
    val odoShortPrefix: String
    val usesDefaultPlnBadge: String
    val customTariffHint: String
}

object IndonesianStrings : AppStrings {
    override val navCockpit = "Kokpit"
    override val navHistory = "Riwayat"
    override val navService = "Servis"
    override val navSettings = "Profil"

    override val switchToLight = "Ganti ke mode siang"
    override val switchToDark = "Ganti ke mode malam"
    override val recordingBadge = "Merekam"
    override val autoPausedBadge = "Jeda"
    override val gpsPermissionNeededChip = "Izin Lokasi"
    override val gpsSearchingChip = "Mencari GPS"
    override val speedUnit = "km/j"
    override val tripLabel = "Trip"
    override val topSpeedLabel = "Top Speed"
    override val durationLabel = "Durasi"
    override val batteryEstLabel = "Est. Baterai"
    override val rangeEstLabel = "Sisa Jarak"
    override val slopeLabel = "Kemiringan"
    override val elevLabel = "Elevasi"
    override val zeroCalibratedHint = "Titik 0° kemiringan disimpan"
    override val panelSpeedApproxPrefix = "Panel motor"
    override val savingRoute = "Menyimpan Rute..."
    override val enableLocationCta = "Aktifkan Izin Lokasi"
    override val stopAndSaveCta = "Selesai & Simpan Rute"
    override val startRouteCta = "Mulai Rekam Rute"
    override val closeAction = "Tutup"
    override val permissionTitle = "Izin Lokasi GPS Diperlukan"
    override val permissionBody = "EV Speed membaca kecepatan asli motor dan merekam rute perjalanan menggunakan GPS HP."
    override val grantLocationCta = "Berikan Izin Lokasi"
    override val backgroundBannerText = "Agar rekaman stabil saat layar mati, izinkan akses lokasi sepanjang waktu."
    override val settingsAction = "Pengaturan"
    override val startSocDialogTitle = "Sisa Baterai Saat Mulai?"
    override val startSocDialogBody = "Atur persentase baterai sekarang untuk memantau estimasi sisa baterai & jarak tempuh selama perjalanan."
    override val skipSocAction = "Lewati"
    override val startNowAction = "Mulai Rekam"
    override val switchBikeTitle = "Pilih Motor Aktif"

    override val historyTitle = "Riwayat Perjalanan"
    override val storedGpsOdometer = "Odometer GPS"
    override val totalTripsLabel = "Total Trip"
    override val emptyHistoryTitle = "Belum ada rute tersimpan"
    override val emptyHistoryBody = "Tekan Mulai Rekam Rute di tab Kokpit saat berkendara. Setelah selesai, rute peta, alamat asal dan tujuan, serta kartu touring akan muncul di sini."
    override val openCockpitCta = "Buka Kokpit"
    override val tripCountUnit = "trip"
    override val topShortLabel = "Top"
    override val durationShortLabel = "Durasi"
    override val batteryLabel = "Baterai"

    override val tripDetailTitle = "Detail Rute"
    override val backContentDesc = "Kembali"
    override val deleteRouteContentDesc = "Hapus rute"
    override val loadingTrip = "Memuat data perjalanan..."
    override val distanceLabel = "Jarak Tempuh"
    override val averageLabel = "Rata-rata"
    override val creatingCard = "Membuat Kartu..."
    override val shareTouringCard = "Bagikan Kartu Touring"
    override val exportGpxCta = "Ekspor GPX"
    override val exportingGpx = "Menyiapkan GPX..."
    override val deleteTripTitle = "Hapus Rute Ini?"
    override val deleteTripBody = "Data perjalanan dan odometer GPS dari rute ini akan dihapus permanen dari HP."
    override val deleteAction = "Hapus"
    override val cancelAction = "Batal"
    override val focusRouteContentDesc = "Fokus ke rute"
    override val startPointMarker = "Titik Awal"
    override val endPointMarker = "Titik Akhir"
    override val shareCardFailedPrefix = "Gagal membuat kartu:"

    override val serviceTitle = "Perawatan EV"
    override val addComponentShort = "Komponen"
    override val logChargeShort = "Catat Cas"
    override val currentMotoOdometer = "Odometer Motor"
    override val setOdoAction = "Atur Odo"
    override val scheduleTabPrefix = "Jadwal"
    override val historyTabPrefix = "Riwayat"
    override val chargingTabPrefix = "Cas"
    override val emptyServiceTitle = "Belum ada komponen terpantau"
    override val emptyServiceBody = "Tambahkan komponen perawatan motor listrik untuk memantau jadwal servis berdasarkan kilometer GPS."
    override val addComponentAction = "Tambah Komponen"
    override val emptyLogsTitle = "Belum ada catatan servis"
    override val emptyLogsBody = "Saat kamu menekan Catat Servis pada salah satu komponen di tab Jadwal, riwayat tanggal, kilometer, dan biayanya akan tersimpan di sini."
    override val viewScheduleAction = "Lihat Jadwal"
    override val emptyChargingTitle = "Belum ada riwayat pengisian daya"
    override val emptyChargingBody = "Catat persentase baterai awal, akhir, dan tarif PLN untuk memantau total kWh dan biaya listrik motor listrik kamu."
    override val logChargeAction = "Catat Pengisian Daya"
    override val totalChargingEnergyLabel = "Total Energi"
    override val totalChargingCostLabel = "Total Biaya"
    override val logChargeTitle = "Catat Pengisian Daya"
    override val startSocField = "Baterai Awal (%)"
    override val endSocField = "Baterai Akhir (%)"
    override val chargeDurationField = "Durasi cas (menit, opsional)"
    override val tariffField = "Tarif listrik (Rp/kWh)"
    override val saveChargeAction = "Simpan Cas"
    override val deleteChargeTitle = "Hapus Catatan Cas?"
    override val statusOverdue = "Lewat Jadwal"
    override val statusDueSoon = "Segera Servis"
    override val statusOk = "Aman"
    override val overdueByKmPrefix = "Lewat"
    override val remainingKmPrefix = "Sisa"
    override val overdueByDaysPrefix = "Lewat"
    override val remainingDaysPrefix = "Sisa"
    override val daysUnit = "hari"
    override val noIntervalLabel = "Tanpa batas interval"
    override val logServiceAction = "Catat Servis"
    override val editComponentAction = "Edit"
    override val deleteComponentTitle = "Hapus Komponen?"
    override val deleteComponentBodySuffix = "akan dihapus dari daftar pemantauan servis."
    override val deleteLogTitle = "Hapus Riwayat Servis?"
    override val baseOdoTitle = "Atur Total Odometer Motor"
    override val baseOdoBody = "Masukkan angka total odometer yang tertera di panel motor saat ini (km). Aplikasi otomatis menyinkronkannya dengan jarak GPS."
    override val baseOdoField = "Total Odometer Motor (km)"
    override val postTripOdoSyncTitle = "Sinkronkan Odometer Motor"
    override val postTripOdoSyncBody = "Trip selesai. Cek panel motor lalu masukkan total odometer saat ini jika ada selisih dengan GPS, atau batal jika sudah sesuai."
    override val saveAction = "Simpan"
    override val addComponentTitle = "Tambah Komponen EV"
    override val editComponentTitle = "Edit Komponen EV"
    override val componentNameLabel = "Nama komponen"
    override val componentNameHint = "Contoh: Kampas Rem Depan"
    override val intervalKmLabel = "Interval jarak (km)"
    override val intervalDaysLabel = "Interval waktu (hari)"
    override val lastServiceOdoLabel = "Odometer servis terakhir (km)"
    override val notesOptionalLabel = "Catatan (opsional)"
    override val logServiceTitlePrefix = "Catat Servis:"
    override val serviceOdoLabel = "Odometer saat servis (km)"
    override val costOptionalLabel = "Biaya Rp (opsional)"
    override val workshopNotesLabel = "Catatan bengkel / part (opsional)"
    override val saveServiceAction = "Simpan Servis"

    override val settingsTitle = "Pengaturan"
    override val appearanceTitle = "Tampilan (Gaya Tesla)"
    override val appearanceBody = "Pilih Carbon Dark untuk berkendara malam atau Tesla White untuk visibilitas siang hari."
    override val themeNightLabel = "Malam (Carbon Dark)"
    override val themeDayLabel = "Siang (Tesla White)"
    override val languageTitle = "Bahasa / Language"
    override val languageBody = "Pilih bahasa antarmuka aplikasi."
    override val garageTitle = "Garasi Motor"
    override val addBikeCta = "Tambah Motor"
    override val editBikeTitle = "Edit Data Motor"
    override val addBikeTitle = "Tambah Motor Baru"
    override val bikeNameLabel = "Nama motor"
    override val bikePlateLabel = "Plat nomor (opsional)"
    override val avgWhPerKmLabel = "Konsumsi rata-rata (Wh/km)"
    override val deleteBikeTitle = "Hapus Motor?"
    override val deleteBikeBody = "Semua trip, jadwal servis, dan log charging milik motor ini juga akan dihapus."
    override val activeBadge = "Aktif"
    override val autoPauseTitle = "Auto-Pause Lampu Merah"
    override val autoPauseBody = "Jeda durasi trip otomatis saat motor berhenti agar kecepatan rata-rata tetap akurat."
    override val autoPauseThresholdLabel = "Jeda setelah diam:"
    override val documentsTitle = "Dokumen & Pajak"
    override val docStnkLabel = "Pajak STNK Tahunan"
    override val docPlateLabel = "Ganti Plat 5 Tahunan"
    override val docSimLabel = "Masa Berlaku SIM"
    override val docNotSet = "Belum diatur"
    override val docExpiredPrefix = "Lewat"
    override val docDueInPrefix = "Sisa"
    override val batteryConfigTitle = "Spesifikasi Baterai & Wh/km"
    override val batteryVoltageLabel = "Tegangan (Volt)"
    override val batteryAhLabel = "Kapasitas (Ah)"
    override val tariffShortLabel = "Tarif Listrik (Rp/kWh)"
    override val calibrationTitle = "Kalibrasi Speedo Panel vs GPS"
    override val calibrationEmptyBody = "Bandingkan angka speedo bawaan motor (misal 65 km/j) dengan GPS (50 km/j) untuk menghitung selisih deviasinya."
    override val calibrationPanelField = "Kecepatan di Panel Motor (km/j)"
    override val calibrationGpsField = "Kecepatan Asli GPS (km/j)"
    override val totalEvOdometerTitle = "Odometer EV Total"
    override val changeAction = "Ubah"
    override val backupRestoreTitle = "Backup & Restore Data"
    override val backupRestoreBody = "Simpan seluruh garasi motor, rute GPS, odometer, log charging, dan servis ke file .json."
    override val exportJsonCta = "Ekspor .json"
    override val restoreJsonCta = "Restore .json"
    override val preparingBackup = "Menyiapkan file backup..."
    override val readingBackup = "Membaca file backup..."
    override val restoreDialogTitle = "Restore Data Backup?"
    override val restoreNowAction = "Restore Sekarang"
    override val checkUpdatesRowTitle = "Cek Pembaruan Aplikasi"
    override val checkUpdatesRowSubtitlePrefix = "GitHub Releases"
    override val changelogRowTitle = "Catatan Rilis (Changelog)"
    override val changelogRowSubtitle = "Lihat daftar fitur baru & perbaikan tiap versi (offline)"
    override val autoUpdateNotifyTitle = "Notifikasi Pembaruan Otomatis"
    override val autoUpdateNotifyBody = "Beri tahu saat ada versi baru tanpa perlu buka aplikasi"
    override val checkingGithub = "Memeriksa pembaruan dari GitHub..."
    override val appUpToDatePrefix = "Aplikasi sudah versi terbaru"
    override val noReleaseYetPrefix = "Belum ada rilis APK yang dipublikasikan di"
    override val newVersionAvailablePrefix = "Versi Baru Tersedia:"
    override val downloadingBgHint = "Mengunduh di latar belakang lewat Android DownloadManager..."
    override val downloadAndInstallCta = "Unduh & Pasang"
    override val unknownSourcesHint = "Aktifkan izin Pasang Aplikasi Tidak Dikenal untuk EV Speed, lalu ketuk Unduh & Pasang lagi."
    override val installedBadge = "Versi Terpasang"
    override val changelogTitle = "Catatan Rilis"
    override val badgeNew = "Baru"
    override val badgeFix = "Perbaikan"
    override val badgeImprovement = "Peningkatan"
    override val settingsFooterSuffix = "GPLv3 · 100% Offline & Privat"

    override val gmapsHudTitle = "HUD Navigasi (Maps / Vela)"
    override val gmapsHudBody = "Tampilkan panah belokan & ETA langsung di Kokpit saat navigasi lewat Google Maps atau Vela Maps (AARE)."
    override val gmapsPermissionGranted = "Akses Notifikasi Aktif"
    override val gmapsPermissionMissing = "Butuh Akses Notifikasi"
    override val grantNotificationAccess = "Buka Izin Notifikasi"
    override val etaShortLabel = "Tiba"
    override val speedAlertPrefix = "ALERT"
    override val speedLimitLabel = "Batas Alert Kecepatan"
    override val alertOffLabel = "Mati"
    override val lowBatteryAlertLabel = "Alert Baterai Rendah"
    override val autoCalibrateTitle = "Auto-Kalibrasi Wh/km"
    override val autoCalibrateBody = "Hitung konsumsi aktual dari % baterai akhir dan tawarkan update baseline motor."
    override val calibrateWhKmPromptPrefix = "Konsumsi aktual trip:"
    override val calibrateApplyCta = "Update Wh/km"
    override val actualEndSocLabel = "Baterai Akhir Aktual (%)"
    override val smartScreenTitle = "Smart Keep-Screen-On & Auto-Dim"
    override val smartScreenBody = "Layar tetap nyala saat merekam dan meredup otomatis saat Auto-Pause lampu merah."
    override val backupReminderTitle = "Pengingat Backup 30 Hari"
    override val backupReminderBody = "Ingatkan secara berkala untuk ekspor cadangan .json agar data perjalanan aman."
    override val riderProfileTitle = "Profil Pengendara & Motor"
    override val riderNameLabel = "Nama pengendara"
    override val pickPhotoAction = "Pilih Foto"
    override val removePhotoAction = "Hapus Foto"
    override val bikePhotoHint = "Foto motor tampil di Kokpit & Garasi"
    override val analyticsTabLabel = "Analitik EV"
    override val exportCsvCta = "Ekspor CSV"
    override val evSavingsTitle = "Hemat vs Bensin (Bulan Ini)"
    override val evSavingsComparePrefix = "Listrik vs Bensin:"
    override val monthlyDistanceLabel = "Jarak Bulan Ini"
    override val avgWhKmStatLabel = "Efisiensi Rata-rata"
    override val speedProfileTitle = "Grafik Profil Kecepatan"
    override val speedHeatmapHint = "Warna rute: Hijau <30 | Biru 30-60 | Merah >60 km/j"
    override val chargingLocationLabel = "Lokasi ngecas (opsional)"
    override val pinCurrentGpsCta = "Pin GPS Saat Ini"
    override val gpsPinnedPrefix = "Pin GPS:"
    override val onboardingWelcomeTitle = "Selamat Datang di EV Speed"
    override val onboardingStep1Title = "1. Profil, Nama Motor & Foto"
    override val onboardingStep2Title = "2. Baterai & Odometer Awal"
    override val onboardingStep3Title = "3. Izin Lokasi & Google Maps HUD"
    override val onboardingNextCta = "Lanjut"
    override val onboardingBackCta = "Kembali"
    override val onboardingFinishCta = "Mulai Pakai"
    override val reopenOnboardingCta = "Ulangi Panduan Awal (Setup)"
    override val quickBatterySyncTitle = "Sync Baterai Saat Ini"
    override val quickBatterySyncBody = "Sesuaikan persentase baterai motor aktif sekarang."
    override val rainLockAction = "Kunci Layar (Rain Lock)"
    override val rainLockHint = "Layar Terkunci · Tahan 2d untuk buka"
    override val postTripSyncTitle = "Ringkasan & Sync Pasca-Trip"
    override val postTripSyncBody = "Cocokkan total odometer panel motor dan baterai akhir aktual untuk menjaga akurasi."
    override val applyAutoCalibrateLabel = "Terapkan kalibrasi Wh/km otomatis"
    override val chargeKwhField = "Energi aktual / smart plug (kWh)"
    override val editChargeTitle = "Edit Catatan Cas EV"
    override val autoLabel = "Auto"
    override val weeklyChartTitle = "4 Minggu Terakhir"
    override val avgShortLabel = "Avg"
    override val baselineUnchangedHint = "Baterai akhir disimpan (baseline Wh/km tetap)"
    override val cockpitDisplayTitle = "Tampilan Kokpit"
    override val cockpitDisplayBody = "Pilih informasi tambahan yang tampil di layar Kokpit selain speedometer utama."
    override val toggleBikeSpeedoLabel = "Estimasi Speedo Motor"
    override val toggleCockpitTripLabel = "Jarak Trip (km)"
    override val toggleCockpitDurationLabel = "Durasi Perjalanan"
    override val toggleCockpitBatteryLabel = "Bar & % Sisa Baterai"
    override val toggleCockpitRangeLabel = "Estimasi Jarak Tersisa"
    override val toggleCockpitAvgEffLabel = "Efisiensi Rata-rata (Wh/km)"
    override val restoreModeMergeLabel = "Gabung (Merge)"
    override val restoreModeReplaceLabel = "Timpa Semua"
    override val restoreMergeHint = "Data baru dari backup digabungkan tanpa menghapus data dan pengaturan saat ini (duplikat dilewati)."
    override val restoreReplaceHint = "Seluruh data motor, trip, servis, dan pengaturan saat ini akan dihapus dan diganti isi backup."
    override val githubRepoLinkLabel = "Repositori GitHub"
    override val websiteLinkLabel = "Website"
    override val savedBadge = "Tersimpan"
    override val grantedBadge = "Aktif"
    override val deviationPrefix = "Deviasi:"
    override val chargesShortUnit = "cas"
    override val periodThisMonthLabel = "Bulan Ini"
    override val periodAllTimeLabel = "Semua Waktu"
    override val actualEfficiencyLabel = "Efisiensi Aktual"
    override val estimatedEnergyLabel = "Energi Terpakai"
    override val co2SavedLabel = "CO₂ Dihemat"
    override val thisWeekShortLabel = "Minggu ini"
    override val petrolRefFootnote = "Ref. bensin Rp 10.000/L (45 km/L) · biaya EV berdasar jarak & tarif PLN"
    override val loggedChargesLabel = "Log Cas"
    override val totalServiceCostLabel = "Total Biaya Servis"
    override val totalServicesCountLabel = "Total Servis"
    override val lastServicedPrefix = "Terakhir:"
    override val editServiceLogTitlePrefix = "Edit Servis:"
    override val evSavingsAllTimeTitle = "Hemat vs Bensin (Semua Waktu)"
    override val evMoreCostlyLabel = "Lebih mahal dari bensin"
    override val allTimeDistanceLabel = "Total Jarak"
    override val baselinePrefix = "Acuan:"
    override val estPrefix = "Est."
    override val tripNotFoundTitle = "Rute tidak ditemukan"
    override val tripNotFoundBody = "Data perjalanan ini mungkin sudah dihapus."
    override val exportGpxFailedPrefix = "Gagal ekspor GPX:"
    override val exportCsvFailedPrefix = "Gagal ekspor CSV:"
    override val dueNowLabel = "Jatuh tempo"
    override val clearAction = "Hapus Tanggal"
    override val resetAction = "Reset"
    override val totalPrefix = "Total"
    override val panelShortLabel = "Panel"
    override val invalidNumberError = "Masukkan angka yang valid"
    override val settingsSectionGeneral = "UMUM"
    override val settingsSectionRiding = "BERKENDARA & PERINGATAN"
    override val settingsSectionData = "DATA & BACKUP"
    override val settingsSectionAbout = "PEMBARUAN & TENTANG"
    override val lastBackupPrefix = "Backup terakhir:"
    override val noBackupYetLabel = "Belum pernah backup"
    override val restoringBackupStatus = "Memulihkan data backup..."
    override val restoreConfirmReplaceAction = "Timpa & Restore"
    override val offlineCachedHint = "Mode offline (cache lokal)"
    override val englishNotesNotice = "Catatan rilis online dari GitHub (Bahasa Inggris)"
    override val retryAction = "Coba Lagi"
    override val notificationPermissionHint = "Aktifkan izin notifikasi di sistem agar pengingat tampil."
    override val periodEmptyHint = "Belum ada trip di bulan ini."
    override val switchToAllTimeCta = "Lihat Semua Waktu"
    override val alreadyCalibratedHint = "Trip ini sudah dikalibrasi ke baseline."
    override val calibrationEligibilityHint = "Butuh jarak ≥ 1 km, selisih ≥ 1%, dan hasil 8–80 Wh/km."
    override val updateAvailableDotDesc = "Ada pembaruan atau izin perlu dicek"
    override val backupExportFailedPrefix = "Gagal ekspor backup:"
    override val backupRestoreFailedPrefix = "Gagal restore backup:"
    override val backupInvalidFilePrefix = "File backup tidak valid:"
    override val downloadFailedPrefix = "Gagal mengunduh:"
    override val deleteLogBody = "Catatan riwayat servis ini akan dihapus permanen dan jadwal induk akan disinkronkan ulang."
    override val deleteChargeBody = "Catatan pengisian daya ini akan dihapus permanen."
    override val clearPinAction = "Hapus Pin"
    override val noIntervalStatus = "Tanpa Jadwal"

    override val chargingSessionsLabel = "Sesi Cas"
    override val avgTariffLabel = "Rata-rata Rp/kWh"
    override val chargerEfficiencyLabel = "Efisiensi Charger"
    override val smartPlugHint = "Isi kWh aktual (smart plug) saat catat cas untuk menghitung efisiensi charger."
    override val smartPlugSessionsPrefix = "Dari"
    override val chargingLossPrefix = "Rugi daya ≈"
    override val batteryHealthTitle = "Siklus & Estimasi Kesehatan Baterai"
    override val efcCyclesLabel = "Siklus (EFC)"
    override val ratedCyclesLabel = "Rating siklus (ke 80%)"
    override val initialCyclesLabel = "Siklus awal (opsional)"
    override val batteryChemistryLabel = "Kimia Baterai"
    override val chemCustomLabel = "Kustom"
    override val chargerWattageLabel = "Daya charger (W, opsional)"
    override val estSohLabel = "Est. SOH"
    override val sohNotePrefix = "Estimasi linear ke 80% pada"
    override val chargeTimeTitle = "Kalkulator Estimasi Waktu Cas"
    override val currentSocLabel = "Baterai Saat Ini"
    override val targetSocLabel = "Target Baterai"
    override val estDurationLabel = "Est. Durasi"
    override val estWallKwhLabel = "Est. kWh PLN"
    override val estCostLabel = "Est. Biaya"
    override val chargerWattageMissingHint = "Masukkan daya charger (mis. 420 W atau 840 W) untuk menghitung waktu cas."
    override val efficiencyBasisPrefix = "Asumsi efisiensi"
    override val chargingPresetsLabel = "Preset Tarif & Lokasi"
    override val managePresetsAction = "Kelola"
    override val addPresetTitle = "Tambah Preset Cas"
    override val editPresetTitle = "Edit Preset Cas"
    override val presetNameLabel = "Nama preset"
    override val presetUsesDefaultPlnLabel = "Ikuti tarif PLN global"
    override val deletePresetTitle = "Hapus Preset?"
    override val deletePresetBody = "Preset ini akan dihapus dari daftar pilihan cepat catat cas."
    override val presetEmptyHint = "Belum ada preset. Tambah agar catat cas lebih cepat."
    override val petrolBaselineTitle = "Acuan Perbandingan Bensin"
    override val petrolKmPerLiterLabel = "Konsumsi motor bensin (km/L)"
    override val petrolPricePerLiterLabel = "Harga bensin (Rp/L)"
    override val editBaselineAction = "Ubah Acuan"
    override val odoShortPrefix = "Odo"
    override val usesDefaultPlnBadge = "PLN Global"
    override val customTariffHint = "Tidak mengubah tarif PLN global analitik."
}

object EnglishStrings : AppStrings {
    override val navCockpit = "Cockpit"
    override val navHistory = "History"
    override val navService = "Service"
    override val navSettings = "Profile"

    override val switchToLight = "Switch to light mode"
    override val switchToDark = "Switch to dark mode"
    override val recordingBadge = "Recording"
    override val autoPausedBadge = "Paused"
    override val gpsPermissionNeededChip = "Location Off"
    override val gpsSearchingChip = "Searching GPS"
    override val speedUnit = "km/h"
    override val tripLabel = "Trip"
    override val topSpeedLabel = "Top Speed"
    override val durationLabel = "Duration"
    override val batteryEstLabel = "Est. Battery"
    override val rangeEstLabel = "Est. Range"
    override val slopeLabel = "Slope"
    override val elevLabel = "Elevation"
    override val zeroCalibratedHint = "0° slope reference saved"
    override val panelSpeedApproxPrefix = "Bike speedo"
    override val savingRoute = "Saving Route..."
    override val enableLocationCta = "Enable Location Permission"
    override val stopAndSaveCta = "Stop & Save Route"
    override val startRouteCta = "Start Recording Route"
    override val closeAction = "Close"
    override val permissionTitle = "GPS Location Permission Required"
    override val permissionBody = "EV Speed reads true motorcycle speed and records ride routes using your phone GPS."
    override val grantLocationCta = "Grant Location Access"
    override val backgroundBannerText = "Allow location access all the time for reliable recording with screen off."
    override val settingsAction = "Settings"
    override val startSocDialogTitle = "Current Battery Level?"
    override val startSocDialogBody = "Set your current battery percentage to track estimated battery usage and remaining range during the ride."
    override val skipSocAction = "Skip"
    override val startNowAction = "Start Recording"
    override val switchBikeTitle = "Select Active Bike"

    override val historyTitle = "Ride History"
    override val storedGpsOdometer = "GPS Odometer"
    override val totalTripsLabel = "Total Trips"
    override val emptyHistoryTitle = "No recorded rides yet"
    override val emptyHistoryBody = "Tap Start Recording Route on the Cockpit tab while riding. Completed maps, addresses, and touring cards will appear here."
    override val openCockpitCta = "Open Cockpit"
    override val tripCountUnit = "trips"
    override val topShortLabel = "Top"
    override val durationShortLabel = "Duration"
    override val batteryLabel = "Battery"

    override val tripDetailTitle = "Route Details"
    override val backContentDesc = "Back"
    override val deleteRouteContentDesc = "Delete route"
    override val loadingTrip = "Loading ride details..."
    override val distanceLabel = "Distance"
    override val averageLabel = "Average"
    override val creatingCard = "Rendering Card..."
    override val shareTouringCard = "Share Touring Card"
    override val exportGpxCta = "Export GPX"
    override val exportingGpx = "Preparing GPX..."
    override val deleteTripTitle = "Delete This Route?"
    override val deleteTripBody = "This ride and its GPS odometer contribution will be permanently deleted from your phone."
    override val deleteAction = "Delete"
    override val cancelAction = "Cancel"
    override val focusRouteContentDesc = "Center on route"
    override val startPointMarker = "Start"
    override val endPointMarker = "Finish"
    override val shareCardFailedPrefix = "Failed to export:"

    override val serviceTitle = "EV Maintenance"
    override val addComponentShort = "Item"
    override val logChargeShort = "Log Charge"
    override val currentMotoOdometer = "Bike Odometer"
    override val setOdoAction = "Set Odo"
    override val scheduleTabPrefix = "Schedule"
    override val historyTabPrefix = "Logs"
    override val chargingTabPrefix = "Charge"
    override val emptyServiceTitle = "No maintenance items yet"
    override val emptyServiceBody = "Add electric motorcycle components to track service intervals automatically using GPS kilometers."
    override val addComponentAction = "Add Component"
    override val emptyLogsTitle = "No service logs yet"
    override val emptyLogsBody = "Tap Log Service on any component in the Schedule tab to save service dates, odometer readings, and costs."
    override val viewScheduleAction = "View Schedule"
    override val emptyChargingTitle = "No charging logs yet"
    override val emptyChargingBody = "Record start/end battery percentage and electricity tariff to track total kWh and charging cost."
    override val logChargeAction = "Log Charge"
    override val totalChargingEnergyLabel = "Total Energy"
    override val totalChargingCostLabel = "Total Cost"
    override val logChargeTitle = "Log Charging Session"
    override val startSocField = "Start Battery (%)"
    override val endSocField = "End Battery (%)"
    override val chargeDurationField = "Duration (minutes, optional)"
    override val tariffField = "Electricity tariff (IDR/kWh)"
    override val saveChargeAction = "Save Charge"
    override val deleteChargeTitle = "Delete Charging Log?"
    override val statusOverdue = "Overdue"
    override val statusDueSoon = "Due Soon"
    override val statusOk = "OK"
    override val overdueByKmPrefix = "Overdue"
    override val remainingKmPrefix = "Left"
    override val overdueByDaysPrefix = "Overdue"
    override val remainingDaysPrefix = "Left"
    override val daysUnit = "days"
    override val noIntervalLabel = "No interval set"
    override val logServiceAction = "Log Service"
    override val editComponentAction = "Edit"
    override val deleteComponentTitle = "Delete Component?"
    override val deleteComponentBodySuffix = "will be removed from maintenance tracking."
    override val deleteLogTitle = "Delete Service Log?"
    override val baseOdoTitle = "Set Total Bike Odometer"
    override val baseOdoBody = "Enter the current total odometer shown on your motorcycle panel (km). The app automatically syncs it with recorded GPS distance."
    override val baseOdoField = "Total Bike Odometer (km)"
    override val postTripOdoSyncTitle = "Sync Motorcycle Odometer"
    override val postTripOdoSyncBody = "Trip finished. Check your motorcycle panel and enter the current total odometer if it differs from GPS, or cancel if it already matches."
    override val saveAction = "Save"
    override val addComponentTitle = "Add EV Component"
    override val editComponentTitle = "Edit EV Component"
    override val componentNameLabel = "Component name"
    override val componentNameHint = "Example: Front Brake Pads"
    override val intervalKmLabel = "Distance interval (km)"
    override val intervalDaysLabel = "Time interval (days)"
    override val lastServiceOdoLabel = "Last service odometer (km)"
    override val notesOptionalLabel = "Notes (optional)"
    override val logServiceTitlePrefix = "Log Service:"
    override val serviceOdoLabel = "Odometer at service (km)"
    override val costOptionalLabel = "Cost IDR (optional)"
    override val workshopNotesLabel = "Workshop / part notes (optional)"
    override val saveServiceAction = "Save Service"

    override val settingsTitle = "Settings"
    override val appearanceTitle = "Appearance (Tesla Style)"
    override val appearanceBody = "Choose Carbon Dark for night riding or Tesla White for bright daylight visibility."
    override val themeNightLabel = "Night (Carbon Dark)"
    override val themeDayLabel = "Day (Tesla White)"
    override val languageTitle = "Language / Bahasa"
    override val languageBody = "Choose your preferred interface language."
    override val garageTitle = "Motorcycle Garage"
    override val addBikeCta = "Add Bike"
    override val editBikeTitle = "Edit Bike"
    override val addBikeTitle = "Add Motorcycle"
    override val bikeNameLabel = "Bike name"
    override val bikePlateLabel = "Plate number (optional)"
    override val avgWhPerKmLabel = "Avg consumption (Wh/km)"
    override val deleteBikeTitle = "Delete Bike?"
    override val deleteBikeBody = "All trips, service schedules, and charging logs for this bike will also be deleted."
    override val activeBadge = "Active"
    override val autoPauseTitle = "Traffic-Light Auto-Pause"
    override val autoPauseBody = "Automatically pause trip duration when stopped so average speed stays accurate."
    override val autoPauseThresholdLabel = "Pause after stopped for:"
    override val documentsTitle = "Documents & Tax"
    override val docStnkLabel = "Annual Registration (STNK)"
    override val docPlateLabel = "5-Year Plate Renewal"
    override val docSimLabel = "Driver's License (SIM)"
    override val docNotSet = "Not set"
    override val docExpiredPrefix = "Expired"
    override val docDueInPrefix = "Due in"
    override val batteryConfigTitle = "Battery Pack & Wh/km"
    override val batteryVoltageLabel = "Voltage (V)"
    override val batteryAhLabel = "Capacity (Ah)"
    override val tariffShortLabel = "Tariff (IDR/kWh)"
    override val calibrationTitle = "Panel Speedo vs GPS Calibration"
    override val calibrationEmptyBody = "Compare your bike's dashboard speed (e.g., 65 km/h) with true GPS (50 km/h) to measure percentage deviation."
    override val calibrationPanelField = "Dashboard Speedo Reading (km/h)"
    override val calibrationGpsField = "True GPS Speed (km/h)"
    override val totalEvOdometerTitle = "Total EV Odometer"
    override val changeAction = "Edit"
    override val backupRestoreTitle = "Backup & Restore Data"
    override val backupRestoreBody = "Export your entire garage, GPS routes, odometer, charging logs, and EV service records to a single .json file."
    override val exportJsonCta = "Export .json"
    override val restoreJsonCta = "Restore .json"
    override val preparingBackup = "Preparing backup file..."
    override val readingBackup = "Reading backup file..."
    override val restoreDialogTitle = "Restore Backup Data?"
    override val restoreNowAction = "Restore Now"
    override val checkUpdatesRowTitle = "Check for App Updates"
    override val checkUpdatesRowSubtitlePrefix = "GitHub Releases"
    override val changelogRowTitle = "Release Notes (Changelog)"
    override val changelogRowSubtitle = "Browse new features & fixes per version (offline)"
    override val autoUpdateNotifyTitle = "Automatic Update Notifications"
    override val autoUpdateNotifyBody = "Notify when a new version is available without opening the app"
    override val checkingGithub = "Checking GitHub for updates..."
    override val appUpToDatePrefix = "App is up to date"
    override val noReleaseYetPrefix = "No APK releases published yet on"
    override val newVersionAvailablePrefix = "New Version Available:"
    override val downloadingBgHint = "Downloading in background via Android DownloadManager..."
    override val downloadAndInstallCta = "Download & Install"
    override val unknownSourcesHint = "Enable Install Unknown Apps permission for EV Speed, then tap Download & Install again."
    override val installedBadge = "Installed"
    override val changelogTitle = "Release Notes"
    override val badgeNew = "New"
    override val badgeFix = "Fix"
    override val badgeImprovement = "Improvement"
    override val settingsFooterSuffix = "GPLv3 · 100% Offline & Private"

    override val gmapsHudTitle = "Navigation HUD (Maps / Vela)"
    override val gmapsHudBody = "Show live turn arrows & ETA inside Cockpit while navigating with Google Maps or Vela Maps (AARE)."
    override val gmapsPermissionGranted = "Notification Access Active"
    override val gmapsPermissionMissing = "Notification Access Needed"
    override val grantNotificationAccess = "Grant Notification Access"
    override val etaShortLabel = "ETA"
    override val speedAlertPrefix = "ALERT"
    override val speedLimitLabel = "Speed Alert Threshold"
    override val alertOffLabel = "Off"
    override val lowBatteryAlertLabel = "Low Battery Alert"
    override val autoCalibrateTitle = "Auto-Calibrate Wh/km"
    override val autoCalibrateBody = "Compute actual Wh/km from ending battery % and offer a 1-tap bike baseline update."
    override val calibrateWhKmPromptPrefix = "Actual trip efficiency:"
    override val calibrateApplyCta = "Update Wh/km"
    override val actualEndSocLabel = "Actual End Battery (%)"
    override val smartScreenTitle = "Smart Keep-Screen-On & Auto-Dim"
    override val smartScreenBody = "Keep display awake while recording and dim automatically during red-light Auto-Pause."
    override val backupReminderTitle = "30-Day Backup Reminder"
    override val backupReminderBody = "Send a lightweight reminder every 30 days to export a .json backup."
    override val riderProfileTitle = "Rider & Motorcycle Profile"
    override val riderNameLabel = "Rider name"
    override val pickPhotoAction = "Choose Photo"
    override val removePhotoAction = "Remove"
    override val bikePhotoHint = "Shown on Cockpit & Garage"
    override val analyticsTabLabel = "EV Analytics"
    override val exportCsvCta = "Export CSV"
    override val evSavingsTitle = "EV Savings vs Petrol (This Month)"
    override val evSavingsComparePrefix = "Electricity vs Petrol:"
    override val monthlyDistanceLabel = "This Month Distance"
    override val avgWhKmStatLabel = "Avg Efficiency"
    override val speedProfileTitle = "Speed Profile Chart"
    override val speedHeatmapHint = "Route colors: Green <30 | Blue 30-60 | Red >60 km/h"
    override val chargingLocationLabel = "Charging location (optional)"
    override val pinCurrentGpsCta = "Pin Current GPS"
    override val gpsPinnedPrefix = "GPS Pin:"
    override val onboardingWelcomeTitle = "Welcome to EV Speed"
    override val onboardingStep1Title = "1. Rider Profile, Bike & Photos"
    override val onboardingStep2Title = "2. Battery & Initial Odometer"
    override val onboardingStep3Title = "3. Permissions & Google Maps HUD"
    override val onboardingNextCta = "Next"
    override val onboardingBackCta = "Back"
    override val onboardingFinishCta = "Finish Setup"
    override val reopenOnboardingCta = "Re-open First-Run Setup"
    override val quickBatterySyncTitle = "Sync Current Battery"
    override val quickBatterySyncBody = "Adjust the active motorcycle's current battery percentage."
    override val rainLockAction = "Rain Lock"
    override val rainLockHint = "Screen Locked · Hold 2s to unlock"
    override val postTripSyncTitle = "Post-Trip Sync"
    override val postTripSyncBody = "Confirm your panel odometer and actual ending battery to keep stats accurate."
    override val applyAutoCalibrateLabel = "Apply Wh/km auto-calibration"
    override val chargeKwhField = "Actual energy / smart plug (kWh)"
    override val editChargeTitle = "Edit EV Charge Log"
    override val autoLabel = "Auto"
    override val weeklyChartTitle = "Last 4 Weeks"
    override val avgShortLabel = "Avg"
    override val baselineUnchangedHint = "End battery saved (Wh/km baseline unchanged)"
    override val cockpitDisplayTitle = "Cockpit Display"
    override val cockpitDisplayBody = "Choose which extra metrics are shown on Cockpit alongside the main speedometer."
    override val toggleBikeSpeedoLabel = "Bike Speedo Estimate"
    override val toggleCockpitTripLabel = "Trip Distance (km)"
    override val toggleCockpitDurationLabel = "Trip Duration"
    override val toggleCockpitBatteryLabel = "Remaining Battery Bar & %"
    override val toggleCockpitRangeLabel = "Estimated Range"
    override val toggleCockpitAvgEffLabel = "Avg Efficiency (Wh/km)"
    override val restoreModeMergeLabel = "Merge"
    override val restoreModeReplaceLabel = "Replace All"
    override val restoreMergeHint = "New records from the backup are merged while keeping your current data and settings (duplicates skipped)."
    override val restoreReplaceHint = "All current bikes, trips, service logs, and settings will be wiped and replaced with the backup."
    override val githubRepoLinkLabel = "GitHub Repository"
    override val websiteLinkLabel = "Website"
    override val savedBadge = "Saved"
    override val grantedBadge = "Granted"
    override val deviationPrefix = "Deviation:"
    override val chargesShortUnit = "charges"
    override val periodThisMonthLabel = "This Month"
    override val periodAllTimeLabel = "All Time"
    override val actualEfficiencyLabel = "Actual Efficiency"
    override val estimatedEnergyLabel = "Energy Used"
    override val co2SavedLabel = "CO₂ Avoided"
    override val thisWeekShortLabel = "This wk"
    override val petrolRefFootnote = "Ref. petrol Rp 10,000/L (45 km/L) · EV cost based on distance & tariff"
    override val loggedChargesLabel = "Logged Charges"
    override val totalServiceCostLabel = "Total Service Cost"
    override val totalServicesCountLabel = "Services Logged"
    override val lastServicedPrefix = "Last:"
    override val editServiceLogTitlePrefix = "Edit Service:"
    override val evSavingsAllTimeTitle = "EV Savings vs Petrol (All Time)"
    override val evMoreCostlyLabel = "More costly than petrol"
    override val allTimeDistanceLabel = "Total Distance"
    override val baselinePrefix = "Baseline:"
    override val estPrefix = "Est."
    override val tripNotFoundTitle = "Route not found"
    override val tripNotFoundBody = "This ride record may have been deleted."
    override val exportGpxFailedPrefix = "Failed to export GPX:"
    override val exportCsvFailedPrefix = "Failed to export CSV:"
    override val dueNowLabel = "Due now"
    override val clearAction = "Clear Date"
    override val resetAction = "Reset"
    override val totalPrefix = "Total"
    override val panelShortLabel = "Panel"
    override val invalidNumberError = "Enter a valid number"
    override val settingsSectionGeneral = "GENERAL"
    override val settingsSectionRiding = "RIDING & ALERTS"
    override val settingsSectionData = "DATA & BACKUP"
    override val settingsSectionAbout = "UPDATES & ABOUT"
    override val lastBackupPrefix = "Last backup:"
    override val noBackupYetLabel = "No backup yet"
    override val restoringBackupStatus = "Restoring backup data..."
    override val restoreConfirmReplaceAction = "Replace & Restore"
    override val offlineCachedHint = "Offline mode (local cache)"
    override val englishNotesNotice = "Online release notes from GitHub"
    override val retryAction = "Retry"
    override val notificationPermissionHint = "Enable system notification permission so reminders can appear."
    override val periodEmptyHint = "No trips recorded this month."
    override val switchToAllTimeCta = "View All Time"
    override val alreadyCalibratedHint = "This trip has already been calibrated into the baseline."
    override val calibrationEligibilityHint = "Requires ≥ 1 km, ≥ 1% drop, and 8–80 Wh/km result."
    override val updateAvailableDotDesc = "Update available or permission needed"
    override val backupExportFailedPrefix = "Export failed:"
    override val backupRestoreFailedPrefix = "Restore failed:"
    override val backupInvalidFilePrefix = "Invalid backup file:"
    override val downloadFailedPrefix = "Download failed:"
    override val deleteLogBody = "This service history record will be permanently deleted and the parent schedule will be synced."
    override val deleteChargeBody = "This charging log will be permanently deleted."
    override val clearPinAction = "Clear Pin"
    override val noIntervalStatus = "No Schedule"

    override val chargingSessionsLabel = "Sessions"
    override val avgTariffLabel = "Avg Rp/kWh"
    override val chargerEfficiencyLabel = "Charger Efficiency"
    override val smartPlugHint = "Enter actual smart-plug kWh when logging charges to measure charger efficiency."
    override val smartPlugSessionsPrefix = "From"
    override val chargingLossPrefix = "Est. loss ≈"
    override val batteryHealthTitle = "Battery Cycles & Health Estimate"
    override val efcCyclesLabel = "Cycles (EFC)"
    override val ratedCyclesLabel = "Rated cycles (to 80%)"
    override val initialCyclesLabel = "Initial cycles (optional)"
    override val batteryChemistryLabel = "Battery Chemistry"
    override val chemCustomLabel = "Custom"
    override val chargerWattageLabel = "Charger wattage (W, optional)"
    override val estSohLabel = "Est. SOH"
    override val sohNotePrefix = "Linear estimate to 80% at"
    override val chargeTimeTitle = "Charge-Time Calculator"
    override val currentSocLabel = "Current Battery"
    override val targetSocLabel = "Target Battery"
    override val estDurationLabel = "Est. Time"
    override val estWallKwhLabel = "Est. Wall kWh"
    override val estCostLabel = "Est. Cost"
    override val chargerWattageMissingHint = "Enter charger wattage (e.g. 420 W or 840 W) to estimate charge time."
    override val efficiencyBasisPrefix = "Efficiency basis"
    override val chargingPresetsLabel = "Tariff & Location Presets"
    override val managePresetsAction = "Manage"
    override val addPresetTitle = "Add Charging Preset"
    override val editPresetTitle = "Edit Charging Preset"
    override val presetNameLabel = "Preset name"
    override val presetUsesDefaultPlnLabel = "Use global PLN tariff"
    override val deletePresetTitle = "Delete Preset?"
    override val deletePresetBody = "This preset will be removed from quick picks when logging charges."
    override val presetEmptyHint = "No presets yet. Add one for faster charge logging."
    override val petrolBaselineTitle = "Petrol Comparison Baseline"
    override val petrolKmPerLiterLabel = "Petrol scooter efficiency (km/L)"
    override val petrolPricePerLiterLabel = "Petrol price (IDR/L)"
    override val editBaselineAction = "Edit Baseline"
    override val odoShortPrefix = "Odo"
    override val usesDefaultPlnBadge = "Global PLN"
    override val customTariffHint = "Does not overwrite the global PLN tariff used in analytics."
}

fun stringsFor(language: AppLanguage): AppStrings {
    return when (language) {
        AppLanguage.ID -> IndonesianStrings
        AppLanguage.EN -> EnglishStrings
    }
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { IndonesianStrings }
