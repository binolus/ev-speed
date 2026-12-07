(function () {
  const THEME_KEY = "evspeed_site_theme";
  const GITHUB_API = "https://api.github.com/repos/binolus/ev-speed/releases/latest";

  const root = document.documentElement;
  const themeToggle = document.getElementById("theme-toggle");
  const menuToggle = document.getElementById("menu-toggle");
  const mobileNav = document.getElementById("mobile-nav");

  const portraitBtn = document.getElementById("hud-portrait-btn");
  const landscapeBtn = document.getElementById("hud-landscape-btn");
  const gmapsOnBtn = document.getElementById("hud-gmaps-on-btn");
  const gmapsOffBtn = document.getElementById("hud-gmaps-off-btn");
  const hudFrame = document.getElementById("hud-frame");
  const hudBody = document.getElementById("hud-body");
  const hudNavBlock = document.getElementById("hud-nav-block");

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
    const saved = localStorage.getItem(THEME_KEY);
    if (saved === "light" || saved === "dark") {
      initialTheme = saved;
    }
  } catch (_) {
    // ignore storage failure
  }
  applyTheme(initialTheme);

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

      const versionLabel = data.tag_name || "";
      if (versionLabel) {
        document.querySelectorAll(".js-apk-label").forEach(function (el) {
          el.textContent = "Download APK (" + versionLabel + ")";
        });
      }

      const meta = document.getElementById("release-meta");
      if (meta && typeof apk.size === "number") {
        const mb = (apk.size / (1024 * 1024)).toFixed(1);
        meta.textContent = "Latest " + versionLabel + " | " + mb + " MB signed APK | GPLv3";
      }
    })
    .catch(function () {
      // keep fallback GitHub Releases link
    });
})();
