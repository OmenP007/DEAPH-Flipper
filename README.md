# DEAPH-Flipper

**DEAPH-Flipper** is an open-source Android app (Kotlin + Jetpack Compose + C/C++ NDK) that brings an authentic Flipper Zero-style interface and native firmware codecs to Android, with a **1:1 horizontal physical chassis in landscape mode**, a simplified tool mode, and a **hybrid firmware/resource package installer** (`.tgz`, `.tar.gz`, `.tar`, `.zip`).

> *Un port Android inspiré du Flipper Zero (interface physique 1:1 en mode paysage, noyau C/C++ NDK compilé depuis `flipperzero-firmware`, moteur JS `mJS`, 27 protocoles LFRFID, BadKB Bluetooth HID, NFC 13.56 MHz et importateur de paquets firmware `.tgz`/`.zip`).*

## Demo Video

Watch the live Android hardware capture (`SM_S942B`, Portrait + Menu + Simple Mode + 1:1 Landscape):

- [docs/media/deaph-flipper-demo.mp4](docs/media/deaph-flipper-demo.mp4)

*(Also attached to the GitHub Release assets for easy streaming/download.)*

## Features

- **Physical Flipper Zero Mode (Portrait & 1:1 Landscape)**
  - Immersive full-screen horizontal chassis in landscape with molded shell (`White`, `Black`, `Transparent`), top GPIO pin header, status LED, amber pixel-grid LCD, D-Pad, and Return button.
  - Classic **List** and **Grid** menus, Dolphin XP/level system, official `.png`/`.bm` animations, and playable **Snake**.
- **Simple Mode (4 tabs: Accueil, Payloads, Outils, SD /ext)**
  - **BadKB (Bluetooth HID)**: `BluetoothHidDevice` keyboard/mouse/consumer reports with 30 official `.kl` layouts (`en-US`, `fr-FR`, etc.), DuckyScript engine, touchpad, media remote, and Mouse Jiggler.
  - **Infrared**: Official universal `.ir` databases + codec engine (`NEC`, `Samsung`, `RC5`, `RC6`, `SIRC`, `Kaseikyo`, `RCA`, `Pioneer`). Uses `ConsumerIrManager` when an IR blaster is present (or USB-C OTG).
  - **NFC (13.56 MHz)**: NDEF/UID/NTAG page reader (up to 16 pages), EMV PPSE `IsoDep` AID lookup (`aid.nfc`), and HCE service stub.
  - **mJS JavaScript Engine**: Native Flipper `mJS` compiled into `libflipper_core.so` (`print`, `console.*`, `delay`, `math`, mocked `notification`).
  - **LF RFID (125 kHz) File Builder**: All **27 `lib/lfrfid` C protocols** compiled natively to generate valid `.rfid` FlipperFormat files.
  - **BLE Radar / GATT Inspector**, **USB-C OTG UART Monitor** (`9600..921600` baud), and **Network / Diagnostic Console** (`KaliEngine`).
- **Hybrid Firmware Package Installer**
  - Imports official or community update archives (`.tgz`, `.tar.gz`, `.tar`, `.zip`) via Android's document picker.
  - Parses `update.fuf`, decompresses `resources.ths` (Heatshrink `SDSH`) / `resources.tar`, extracts `.bm` Dolphin animations, `.kl` layouts, BadUSB scripts, `.js` scripts, `.ir` DBs, `.nfc`/`.sub`/`.rfid`/`.ibtn` files into `/ext/`, and auto-switches menu style (`Grid` for Momentum/Xtreme/Unleashed, `List` otherwise).

## Hardware Limits (Honest Matrix)

A smartphone alone does **not** contain Flipper Zero's custom RF/pin hardware:

| Capability | Phone Alone | With USB-C OTG External Hardware |
|---|---|---|
| Bluetooth HID BadKB / Remote | Yes (`BluetoothHidDevice`) | Yes |
| NFC 13.56 MHz read / EMV lookup | Yes (Android NFC) | Yes |
| Infrared TX | Only if phone has IR blaster (`ConsumerIrManager`) | Yes (USB-C IR module) |
| mJS engine & 27 LFRFID / IR C codecs | Yes (`libflipper_core.so`) | Yes |
| Firmware resources (`.tgz`/`.tar`/`.zip`, `.ths`, `.bm`) | Yes | Yes |
| Sub-GHz (`CC1101`) TX/RX | No (file storage only) | Possible via external serial module |
| 125 kHz RFID physical radio | No (`.rfid` file builder only) | Possible via external reader |
| GPIO 3.3V/5V & 1-Wire iButton | No | Possible via UART/USB-C bridge |
| Bare-metal STM32 `.dfu` / `.fap` binaries | No (archived only, ARM64 cannot run Cortex-M4 code) | Flashable to a real Flipper Zero |

## Build Prerequisites

`app/src/main/cpp/CMakeLists.txt` compiles C sources directly from a sibling checkout of `flipperzero-firmware` (including its `lib/mlib` submodule):

```text
parent-dir/
├── DEAPH-Flipper/
└── flipperzero-firmware/   (with lib/mlib initialized)
```

### Build & Unit Tests

```bash
git clone https://github.com/OmenP007/DEAPH-Flipper.git
git clone https://github.com/flipperdevices/flipperzero-firmware.git
git -C flipperzero-firmware submodule update --init lib/mlib

cd DEAPH-Flipper
./gradlew testDebugUnitTest assembleDebug
```

Requirements:
- JDK 17
- Android SDK 36
- Android NDK `28.2.13676358`
- CMake `3.22.1`
- `minSdk = 31` (Android 12+), ABIs: `arm64-v8a`, `x86_64`

## Branch Strategy & Contributing

We use a structured contributor workflow:
- `main` — stable releases (`v2.0.0`, etc.). PRs only from `develop` or `hotfix/*`.
- `develop` — active integration branch for contributors. Base your feature PRs here.
- `feat/firmware-updater` — firmware installer improvements (streaming TAR/ZIP, `.fmf`/custom themes, remote update check).
- `feat/ui-themes` — Flipper chassis skins, landscape polish, grid menu & animation tweaks.
- `feat/hardware-bridges` — USB-C OTG UART, external Sub-GHz/IR/ESP32 companion protocols, NFC/BLE improvements.

See [CONTRIBUTING.md](CONTRIBUTING.md) for setup, coding rules, and PR guidelines.

## License & Attribution

Licensed under **GNU GPLv3** ([LICENSE](LICENSE)) because this project compiles C sources and bundles official assets (`icons`, `dolphin`, `badusb`, `infrared`, `nfc`, `scripts`) from [flipperdevices/flipperzero-firmware](https://github.com/flipperdevices/flipperzero-firmware) (GPLv3).

Only benign diagnostic and official sample scripts are included. This project is for authorized testing, learning, and hardware companion use.
