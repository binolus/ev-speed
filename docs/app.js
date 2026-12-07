(function () {
  const THEME_KEY = "evspeed_site_theme";
  const LANG_KEY = "evspeed_site_lang";
  const GITHUB_API = "https://api.github.com/repos/binolus/ev-speed/releases/latest";

  const I18N = {
    id: {
      skip: "Langsung ke isi utama",
      nav_shots: "Tampilan",
      nav_features: "Fitur",
      nav_service: "Jadwal Servis",
      nav_install: "Cara Pasang",
      nav_faq: "Tanya Jawab",
      cta_short: "Unduh APK",
      cta_main: "Unduh APK Android",
      cta_install: "Lihat Cara Pasang",
      eyebrow: "Android 8.0+ | Jalan Offline | Gratis & Tanpa Iklan",
      hero_title: "Spedometer GPS akurat dan buku catatan harian khusus motor listrik.",
      hero_lead: "Jadikan HP Anda sebagai spedometer besar di stang dengan angka yang jelas dibaca, lengkap dengan panah belokan Google Maps, perkiraan sisa baterai dan jarak tempuh, serta pengingat servis otomatis.",
      release_fallback: "File APK resmi dari GitHub Releases | Tanpa login & gratis selamanya",
      trust_1: "Enak dilihat HP tegak maupun miring",
      trust_2: "Tampil panah arah Google Maps",
      trust_3: "Bisa simpan lebih dari 1 motor EV",
      trust_4: "Aman offline, data tersimpan di HP",
      btn_portrait: "HP Tegak",
      btn_landscape: "HP Miring",
      btn_nav_on: "Dengan Maps",
      btn_nav_off: "Speedo Saja",
      hud_chip: "MEREKAM | GPS 4m",
      hud_street: "Belok kanan ke Jl. Dago",
      hud_eta: "4,8 km | Tiba 15:18",
      hud_unit: "km/j",
      hud_range: "Sisa Jarak ~108 km",
      shots_title: "Tampilan asli di HP Android",
      shots_sub: "Diambil langsung dari perangkat Android yang terpasang EV Speed v1.0.1 dengan data perjalanan asli.",
      shot1_cap: "Kokpit: Speedo Besar & Baterai",
      shot2_cap: "Riwayat Rute & Analitik EV",
      shot3_cap: "Jadwal Servis & Catatan Cas",
      shot4_cap: "Profil Pengendara & Garasi",
      feat_title: "Dibuat khusus agar nyaman dibaca saat di jalan",
      feat_sub: "Tampilan dibuat simpel dan kontras tinggi tanpa gangguan animasi aneh, jadi Anda bisa cek kecepatan dan arah jalan dalam sekejap.",
      f1_title: "Kokpit Tegak & Miring di Stang",
      f1_body: "Mau pasang HP berdiri atau menyamping di holder stang, ukurannya otomatis pas. Jika sedang tidak pakai navigasi, angka kecepatan langsung tampil besar tepat di tengah layar.",
      f2_title: "Arah Belokan Google Maps",
      f2_body: "Panah belokan, jarak menuju simpangan, nama jalan, dan perkiraan jam tiba dari Google Maps bisa muncul langsung di layar kokpit tanpa perlu ganti-ganti aplikasi.",
      f3_title: "Jeda Lampu Merah & Peringatan",
      f3_body: "Timer perjalanan berhenti otomatis saat macet atau lampu merah, layar meredup agar baterai HP awet, plus bunyi/getar ringan jika kecepatan atau sisa baterai melewati batas.",
      f4_title: "Garasi Motor & Pajak Dokumen",
      f4_body: "Simpan data beberapa motor sekaligus dengan odometer terpisah, kapasitas baterai, pengingat pajak STNK tahunan, ganti plat 5 tahunan, hingga masa berlaku SIM.",
      f5_title: "Peta Rute & Hitung Hemat vs Bensin",
      f5_body: "Lihat jalur perjalanan di peta dengan garis warna kecepatan, catatan biaya cas listrik, dan ringkasan berapa rupiah yang berhasil Anda hemat dibanding memakai motor bensin.",
      f6_title: "Cadangan Data, Ekspor & Update",
      f6_body: "Semua data bisa dicadangkan ke 1 file agar aman saat ganti HP, diekspor ke peta GPX atau tabel Excel (CSV), dan pembaruan aplikasi tinggal klik langsung dari Pengaturan.",
      srv_title: "Jadwal perawatan khusus motor listrik",
      srv_sub: "Motor listrik tidak butuh ganti oli mesin atau busi. Aplikasi langsung menyiapkan 8 komponen penting EV yang terhubung ke kilometer GPS asli (semua bisa diubah atau dihapus).",
      th_comp: "Komponen",
      th_km: "Interval Jarak",
      th_days: "Interval Waktu",
      th_note: "Saran Pengecekan",
      c1_n: "Kampas Rem Depan",
      c1_d: "Cek ketebalan kampas dan piringan cakram",
      c2_n: "Kampas Rem Belakang",
      c2_d: "Cek keausan kampas rem atau tromol",
      c3_n: "Minyak Rem",
      c3_d: "Kuras dan ganti minyak rem DOT 3 / DOT 4 berkala",
      c4_n: "Ban & Tekanan Angin",
      c4_d: "Cek tekanan angin PSI dan ketebalan alur ban",
      c5_n: "Bearing Roda & Komstir",
      c5_d: "Cek bunyi atau rasa oblak di roda dan stang",
      c6_n: "Suspensi & Kaki-kaki",
      c6_d: "Cek sil shock depan dan bantingan belakang",
      c7_n: "V-Belt / Rantai (Mid-Drive)",
      c7_d: "Hapus jika motor Anda menggunakan hub motor",
      c8_n: "Kelistrikan & Controller",
      c8_d: "Periksa soket baterai, MCB, dan koneksi controller",
      d30: "30 hari",
      d180: "180 hari",
      d180_2: "180 hari",
      d180_3: "180 hari",
      d240: "240 hari",
      d365: "365 hari",
      d365_2: "365 hari",
      d365_3: "365 hari",
      inst_title: "Cara pasang cepat di HP Android",
      inst_sub: "Cukup Android 8.0 ke atas. Catatan perjalanan dan riwayat servis Anda tetap aman tiap kali update ke versi baru.",
      s1_t: "Unduh file APK resmi",
      s1_b: "Tekan tombol Unduh APK di atas untuk mengambil versi terbaru langsung dari halaman rilis GitHub.",
      s2_t: "Pasang & isi profil awal",
      s2_b: "Buka file APK (izinkan pemasangan dari browser jika diminta), lalu isi nama Anda, nama motor, dan kapasitas baterai.",
      s3_t: "Berikan izin lokasi GPS",
      s3_b: "Izinkan akses Lokasi Akurat agar spedometer dan perekam rute bekerja stabil meski layar HP dimatikan di saku.",
      faq_title: "Pertanyaan yang sering ditanyakan",
      q1: "Apakah aplikasi ini perlu bikin akun atau bayar?",
      a1: "Tidak perlu sama sekali. Aplikasi ini gratis tanpa iklan, tidak butuh login email atau nomor HP, dan semua riwayat rute serta foto profil tersimpan lokal di memori HP Anda sendiri.",
      q2: "Apakah fitur Google Maps di kokpit membaca pesan pribadi saya?",
      a2: "Tidak. Izin akses notifikasi dibuat ketat hanya menyaring notifikasi navigasi aktif dari aplikasi Google Maps saja. Pesan WhatsApp, OTP, atau chat lain diabaikan sepenuhnya.",
      q3: "Kalau ada update versi baru, apakah data rute saya hilang?",
      a3: "Tidak hilang. Anda bisa langsung klik Cek Pembaruan di menu Profil untuk pasang versi baru di atas versi lama, semua rute dan jadwal servis tetap utuh.",
      q4: "Bagaimana supaya perkiraan sisa jarak baterai makin akurat?",
      a4: "Setiap selesai merekam perjalanan di atas 1 km, buka halaman Detail Rute lalu geser persen baterai akhir sesuai angka di spedometer motor Anda, lalu tekan Update Wh/km.",
      footer_copy: "EV Speed | Sumber Terbuka GPLv3 | Dibuat untuk pengendara motor listrik",
      foot_src: "Kode Sumber",
      foot_rel: "Rilis APK",
      foot_des: "Panduan Desain"
    },
    en: {
      skip: "Skip to main content",
      nav_shots: "Screenshots",
      nav_features: "Features",
      nav_service: "EV Service",
      nav_install: "Install",
      nav_faq: "FAQ",
      cta_short: "Download APK",
      cta_main: "Download Android APK",
      cta_install: "Installation Guide",
      eyebrow: "Android 8.0+ | Works Offline | Free & No Ads",
      hero_title: "Accurate GPS speedometer and daily logbook made for electric motorcycles.",
      hero_lead: "Turn your phone into a clean, glare-ready handlebar speedometer complete with live Google Maps turn arrows, remaining battery range estimates, and automatic maintenance reminders.",
      release_fallback: "Official signed APK on GitHub Releases | Zero login & always free",
      trust_1: "Clear layout in Portrait & Landscape",
      trust_2: "Shows Google Maps turn arrows",
      trust_3: "Manage multiple EV motorcycles",
      trust_4: "100% offline on your phone",
      btn_portrait: "Portrait",
      btn_landscape: "Landscape",
      btn_nav_on: "With Maps",
      btn_nav_off: "Speedo Only",
      hud_chip: "REC | GPS 4m",
      hud_street: "Turn right onto Jl. Dago",
      hud_eta: "4.8 km | ETA 15:18",
      hud_unit: "km/h",
      hud_range: "Est. Range ~108 km",
      shots_title: "Real screenshots on Android",
      shots_sub: "Captured directly on an Android phone running EV Speed v1.0.1 with live trip and bike telemetry.",
      shot1_cap: "Cockpit: Large Speedo & Battery",
      shot2_cap: "Ride History & EV Analytics",
      shot3_cap: "EV Service & Charging Logs",
      shot4_cap: "Rider Profile & Bike Garage",
      feat_title: "Designed to be readable at a glance on the road",
      feat_sub: "High-contrast surfaces without distracting clutter so you can check speed, turns, and bike status in a split second.",
      f1_title: "Portrait & Landscape Handlebar HUD",
      f1_body: "Mount your phone upright or sideways and the screen adapts cleanly. When navigation is off, giant speed numerals sit centered across the display.",
      f2_title: "Google Maps Turn-by-Turn Overlay",
      f2_body: "Turn arrows, distance to the next turn, street names, and arrival time appear directly inside EV Speed while Google Maps runs in the background.",
      f3_title: "Traffic-Light Auto-Pause & Alerts",
      f3_body: "Pauses trip timing at red lights, dims the display while waiting to save phone battery, and gives gentle sound or vibration alerts for speed limits and low battery.",
      f4_title: "Multi-Bike Garage & Document Reminders",
      f4_body: "Track separate bikes with their own odometers, battery specs, annual registration tax, 5-year plate renewals, and license expiry alerts.",
      f5_title: "Route Map & EV Savings vs Petrol",
      f5_body: "View speed-colored route lines on the map, log home or public charging costs, and see how much money you save every month compared to a petrol motorcycle.",
      f6_title: "Backups, GPX/CSV Export & Easy Updates",
      f6_body: "Save everything to one backup file when changing phones, export routes to GPX or spreadsheets (CSV), and install updates directly from Settings.",
      srv_title: "Maintenance intervals tailored for EVs",
      srv_sub: "Electric motorcycles skip engine oil and spark plugs. EV Speed starts with 8 EV components tied to real GPS kilometers (every item is editable).",
      th_comp: "Component",
      th_km: "Distance",
      th_days: "Time",
      th_note: "Inspection Note",
      c1_n: "Front Brake Pads",
      c1_d: "Inspect pad thickness and rotor wear",
      c2_n: "Rear Brake Pads",
      c2_d: "Inspect rear pad or drum shoe wear",
      c3_n: "Brake Fluid",
      c3_d: "Flush DOT 3 / DOT 4 brake fluid periodically",
      c4_n: "Tires & Pressure",
      c4_d: "Check tire PSI pressure and tread depth",
      c5_n: "Wheel & Steering Bearings",
      c5_d: "Check for wheel play or steering noise",
      c6_n: "Suspension & Chassis",
      c6_d: "Inspect fork seals and rear shock damping",
      c7_n: "V-Belt / Chain (Mid-Drive)",
      c7_d: "Remove if your bike uses a hub motor",
      c8_n: "Electrical & Controller",
      c8_d: "Inspect battery connectors, MCB, and controller",
      d30: "30 days",
      d180: "180 days",
      d180_2: "180 days",
      d180_3: "180 days",
      d240: "240 days",
      d365: "365 days",
      d365_2: "365 days",
      d365_3: "365 days",
      inst_title: "Quick install on Android",
      inst_sub: "Works on Android 8.0 and up. Your rides and service history stay safe whenever you update to a newer version.",
      s1_t: "Download the signed APK",
      s1_b: "Tap Download APK above to get the latest release directly from GitHub.",
      s2_t: "Install & complete quick setup",
      s2_b: "Open the APK (allow installs from your browser if asked), then enter your name, bike name, and battery V/Ah.",
      s3_t: "Allow GPS location access",
      s3_b: "Grant Precise Location so the speedometer and route recorder stay reliable even with the screen off.",
      faq_title: "Frequently asked questions",
      q1: "Do I need an account or subscription?",
      a1: "Never. EV Speed is free, ad-free, requires zero login, and stores all routes, logs, and profile photos locally on your phone.",
      q2: "Does the Google Maps HUD read my private chats?",
      a2: "No. Notification access strictly filters active navigation alerts from Google Maps only. Chats, emails, and OTPs are ignored.",
      q3: "Will updating erase my recorded trips?",
      a3: "No. Installing an update keeps all existing rides, bikes, and service schedules intact.",
      q4: "How do I make remaining range estimates more accurate?",
      a4: "After finishing a ride longer than 1 km, open Trip Detail, set your actual ending battery % from the bike dash, and tap Update Wh/km.",
      footer_copy: "EV Speed | GPLv3 Open Source | Built for electric motorcycle riders",
      foot_src: "Source Code",
      foot_rel: "Releases",
      foot_des: "Design Spec"
    }
  };

  const root = document.documentElement;
  const themeToggle = document.getElementById("theme-toggle");
  const langIdBtn = document.getElementById("lang-id-btn");
  const langEnBtn = document.getElementById("lang-en-btn");
  const menuToggle = document.getElementById("menu-toggle");
  const mobileNav = document.getElementById("mobile-nav");

  const portraitBtn = document.getElementById("hud-portrait-btn");
  const landscapeBtn = document.getElementById("hud-landscape-btn");
  const gmapsOnBtn = document.getElementById("hud-gmaps-on-btn");
  const gmapsOffBtn = document.getElementById("hud-gmaps-off-btn");
  const hudFrame = document.getElementById("hud-frame");
  const hudBody = document.getElementById("hud-body");
  const hudNavBlock = document.getElementById("hud-nav-block");

  let currentLang = "id";
  let latestReleaseInfo = null;

  function applyTheme(theme) {
    root.setAttribute("data-theme", theme);
    try {
      localStorage.setItem(THEME_KEY, theme);
    } catch (_) {
      // ignore storage failure
    }
  }

  let initialTheme = "dark";
  try {
    const savedTheme = localStorage.getItem(THEME_KEY);
    if (savedTheme === "light" || savedTheme === "dark") {
      initialTheme = savedTheme;
    }
  } catch (_) {
    // ignore storage failure
  }
  applyTheme(initialTheme);

  function renderReleaseText() {
    if (!latestReleaseInfo) return;
    const { tag, sizeMb } = latestReleaseInfo;
    document.querySelectorAll(".js-apk-label").forEach(function (el) {
      el.textContent = currentLang === "en"
        ? "Download APK (" + tag + ")"
        : "Unduh APK (" + tag + ")";
    });
    const meta = document.getElementById("release-meta");
    if (meta && sizeMb) {
      meta.textContent = currentLang === "en"
        ? "Latest " + tag + " | " + sizeMb + " MB signed APK | GPLv3"
        : "Versi terbaru " + tag + " | " + sizeMb + " MB APK resmi | GPLv3";
    }
  }

  function applyLanguage(lang) {
    currentLang = lang === "en" ? "en" : "id";
    root.setAttribute("lang", currentLang);
    const dict = I18N[currentLang];
    document.querySelectorAll("[data-i18n]").forEach(function (el) {
      const key = el.getAttribute("data-i18n");
      if (dict[key]) {
        el.textContent = dict[key];
      }
    });
    document.title = currentLang === "en"
      ? "EV Speed: Offline GPS Speedometer & Logbook for Electric Motorcycles"
      : "EV Speed: Spedometer GPS & Catatan Harian Motor Listrik";
    if (langIdBtn) langIdBtn.setAttribute("aria-pressed", String(currentLang === "id"));
    if (langEnBtn) langEnBtn.setAttribute("aria-pressed", String(currentLang === "en"));
    try {
      localStorage.setItem(LANG_KEY, currentLang);
    } catch (_) {
      // ignore storage failure
    }
    renderReleaseText();
  }

  let initialLang = "id";
  try {
    const savedLang = localStorage.getItem(LANG_KEY);
    if (savedLang === "en" || savedLang === "id") {
      initialLang = savedLang;
    }
  } catch (_) {
    // ignore storage failure
  }
  applyLanguage(initialLang);

  if (langIdBtn) {
    langIdBtn.addEventListener("click", function () {
      applyLanguage("id");
    });
  }
  if (langEnBtn) {
    langEnBtn.addEventListener("click", function () {
      applyLanguage("en");
    });
  }

  if (themeToggle) {
    themeToggle.addEventListener("click", function () {
      const current = root.getAttribute("data-theme") === "light" ? "light" : "dark";
      applyTheme(current === "dark" ? "light" : "dark");
    });
  }

  if (menuToggle && mobileNav) {
    menuToggle.addEventListener("click", function () {
      const isOpen = menuToggle.getAttribute("aria-expanded") === "true";
      menuToggle.setAttribute("aria-expanded", String(!isOpen));
      mobileNav.hidden = isOpen;
    });

    mobileNav.querySelectorAll("a").forEach(function (link) {
      link.addEventListener("click", function () {
        menuToggle.setAttribute("aria-expanded", "false");
        mobileNav.hidden = true;
      });
    });
  }

  let isLandscape = false;
  let showGmaps = true;

  function renderHudPreview() {
    if (!hudFrame || !hudBody || !hudNavBlock) return;
    hudFrame.classList.toggle("is-landscape", isLandscape);
    hudBody.classList.toggle("has-nav", showGmaps);
    hudNavBlock.hidden = !showGmaps;

    portraitBtn.setAttribute("aria-pressed", String(!isLandscape));
    landscapeBtn.setAttribute("aria-pressed", String(isLandscape));
    gmapsOnBtn.setAttribute("aria-pressed", String(showGmaps));
    gmapsOffBtn.setAttribute("aria-pressed", String(!showGmaps));
  }

  if (portraitBtn && landscapeBtn && gmapsOnBtn && gmapsOffBtn) {
    portraitBtn.addEventListener("click", function () {
      isLandscape = false;
      renderHudPreview();
    });
    landscapeBtn.addEventListener("click", function () {
      isLandscape = true;
      renderHudPreview();
    });
    gmapsOnBtn.addEventListener("click", function () {
      showGmaps = true;
      renderHudPreview();
    });
    gmapsOffBtn.addEventListener("click", function () {
      showGmaps = false;
      renderHudPreview();
    });
    renderHudPreview();
  }

  fetch(GITHUB_API, {
    headers: { Accept: "application/vnd.github+json" }
  })
    .then(function (res) {
      if (!res.ok) throw new Error("Release fetch failed");
      return res.json();
    })
    .then(function (data) {
      const assets = Array.isArray(data.assets) ? data.assets : [];
      const apk = assets.find(function (a) {
        return typeof a.name === "string" && a.name.toLowerCase().endsWith(".apk");
      });
      if (!apk || !apk.browser_download_url) return;

      document.querySelectorAll(".js-apk-link").forEach(function (el) {
        el.setAttribute("href", apk.browser_download_url);
      });

      const tag = data.tag_name || "";
      const sizeMb = typeof apk.size === "number"
        ? (apk.size / (1024 * 1024)).toFixed(1)
        : null;

      if (tag) {
        latestReleaseInfo = { tag: tag, sizeMb: sizeMb };
        renderReleaseText();
      }
    })
    .catch(function () {
      // keep fallback GitHub Releases link
    });
})();
