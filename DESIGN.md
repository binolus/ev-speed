# DESIGN.md: EV Speed (Tesla Dual-Mode)

## Visual Identity & Dials
- **Product:** EV Speed, an Android native GPS speedometer, background route recorder, EV maintenance logbook, backup manager, and GitHub auto-updater built for electric motorcycle riders.
- **Reference System:** Tesla Design System (`Carbon Dark` default for handlebar mounts + `Tesla White` toggle for daylight visibility).
- **Liveliness Dials:** `ENERGY 2 / RHYTHM 2 / MOTION 1`
  - **ENERGY 2:** High contrast and generous whitespace (*radical subtraction*) without decorative clutter.
  - **RHYTHM 2:** Large central speed telemetry on Cockpit; flat hairline-separated lists on History, Service, and Settings.
  - **MOTION 1:** No endless pulses, loops, or glows; purposeful state transitions only.

## Color Palette
A single accent color (`Electric Blue #3E6AE1`) is reserved for primary CTAs, speed bar fill, route polylines, and active navigation tabs:

| Token | Carbon Dark (Default) | Tesla White (Day) | Role |
|---|---|---|---|
| `Background` | `#171A20` | `#FFFFFF` | Primary screen canvas |
| `Surface` | `#22262E` | `#F4F4F4` | Summary blocks, metric cards, telemetry bar |
| `Border` | `#2C313A` | `#EEEEEE` | `1dp` structural dividers |
| `Text Primary` | `#FFFFFF` | `#171A20` | Speed digits, route titles, primary labels |
| `Text Secondary` | `#9BA1AB` | `#5C5E62` | Metric labels, timestamps, secondary text |
| `Accent` | `#3E6AE1` | `#3E6AE1` | Primary CTAs, map route, active tab (`#FFFFFF` foreground) |
| `Danger` | `#D93025` | `#D93025` | Stop recording CTA, overdue service items, delete actions |
| `Warning` | `#F5A623` | `#B45309` | GPS searching/weak, due-soon service items |

## Typography & Geometry
- **Typeface:** System Sans-Serif with restrained weights (`FontWeight.Medium` / `FontWeight.Normal`) and `fontFeatureSettings = "tnum"` on all numeric telemetry so digits never jitter horizontally.
- **Corner Radius:** `4.dp` for buttons and telemetry surfaces, `8.dp` for map containers. Zero drop shadows, zero gradients.
- **Touch Targets:** Cockpit Start/Stop CTA `60.dp`, primary buttons >= `48.dp`, map Focus button `44.dp`.
- **Launcher Icon:** Aero-E Monogram (`#171A20` + `#3E6AE1`) on `#FFFFFF` (Tesla White).
