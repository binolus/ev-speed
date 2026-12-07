# DESIGN.md: EV Speed (v0.2, Gaya Tesla)

## Visual Identity & Dials
- **Product:** EV Speed, Android native GPS speedometer, background route recorder, EV service tracker, backup/restore, and GitHub auto-updater tailored for electric motorcycle riders.
- **Reference System:** Tesla Design System (`Carbon Dark` sebagai default stang malam/siang + `Tesla White` sebagai toggle mode siang).
- **Liveliness Dials:** `ENERGY 2 / RHYTHM 2 / MOTION 1`
  - **ENERGY 2:** Kontras tinggi dan ruang lega (*radical subtraction*) tanpa dekorasi berlebih.
  - **RHYTHM 2:** Angka kecepatan besar di tengah layar Kokpit; daftar datar dengan garis pemisah tipis pada Riwayat, Servis, dan Pengaturan.
  - **MOTION 1:** Tanpa animasi loop/pulse/glow; hanya transisi fungsional.

## Color Palette (Tesla Dual-Mode)
Satu warna aksen tunggal (`Electric Blue #3E6AE1`) dipakai hanya untuk aksi utama, bar kecepatan, garis rute, dan tab aktif:

| Token | Carbon Dark (Default) | Tesla White (Siang) | Role |
|---|---|---|---|
| `Background` | `#171A20` | `#FFFFFF` | Kanvas utama setiap layar |
| `Surface` | `#22262E` | `#F4F4F4` | Panel ringkasan, kartu metrik, bar telemetri |
| `Border` | `#2C313A` | `#EEEEEE` | Garis pemisah tipis `1dp` |
| `Text Primary` | `#FFFFFF` | `#171A20` | Angka kecepatan, judul rute, teks utama |
| `Text Secondary` | `#9BA1AB` | `#5C5E62` | Label metrik, waktu, subjudul |
| `Accent` | `#3E6AE1` | `#3E6AE1` | Tombol aksi utama, rute peta, tab aktif (`#FFFFFF` di atasnya) |
| `Danger` | `#D93025` | `#D93025` | Tombol Stop rekaman, komponen lewat jadwal servis, hapus data |
| `Warning` | `#F5A623` | `#B45309` | GPS mencari/lemah, komponen mendekati jadwal servis |

## Typography & Geometry
- **Typeface:** System Sans-Serif dengan bobot tenang (`FontWeight.Medium` / `FontWeight.Normal`) dan `fontFeatureSettings = "tnum"` untuk semua angka telemetri agar tidak bergeser saat berubah.
- **Corner Radius:** `4.dp` untuk tombol dan panel telemetri (tajam presisi ala Tesla), `8.dp` untuk kontainer peta. Zero drop shadows, zero gradients.
- **Touch Targets:** Tombol Start/Stop Kokpit `60.dp`, tombol utama lain minimal `48.dp`, tombol Fokus peta `44.dp`.
- **Launcher Icon:** Aero-E Monogram (`#171A20` + `#3E6AE1`) di atas latar `#FFFFFF` (Tesla White).
