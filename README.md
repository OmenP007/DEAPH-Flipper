<p align="center">
  <img src="docs/media/social-preview.png" alt="DEAPH-Flipper 1:1 Landscape Chassis" width="100%" />
</p>

<h1 align="center">DEAPH-Flipper</h1>

<p align="center">
  <strong>Flipper Zero-style Android interface with a 1:1 landscape chassis, native <code>flipperzero-firmware</code> C/C++ NDK codecs, <code>mJS</code>, 27 LFRFID protocols, Bluetooth HID BadKB, NFC, and a hybrid <code>.tgz/.zip</code> firmware resource installer.</strong>
</p>

<p align="center">
  <a href="https://github.com/OmenP007/DEAPH-Flipper/releases/download/v2.2.0/DEAPH-Flipper-v2.2.0-arm64-v8a.apk">
    <img src="https://img.shields.io/badge/Download-v2.2.0%20APK%20(3.94%20MB)-FF7A00?style=for-the-badge&logo=android&logoColor=white" alt="Download APK v2.2.0" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-GPLv3-blue?style=for-the-badge" alt="GPLv3 License" />
  </a>
  <img src="https://img.shields.io/badge/Android-12%2B%20(arm64%20%7C%20x86__64)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 12+" />
</p>

> *Un port Android inspiré du Flipper Zero (interface physique 1:1 en mode paysage, noyau C/C++ NDK compilé depuis `flipperzero-firmware`, moteur JS `mJS`, encodeur/décodeur 27 protocoles LFRFID, analyseur `.sub` avec forme d'onde RAW, écrivain NFC NDEF URL/Texte/Wi-Fi, créateur `.ir`, BadKB Bluetooth HID et importateur firmware `.tgz`/`.zip` en streaming).*

## Download (`v2.2.0` — R8 Shrunk)

- **[DEAPH-Flipper-v2.2.0-arm64-v8a.apk](https://github.com/OmenP007/DEAPH-Flipper/releases/download/v2.2.0/DEAPH-Flipper-v2.2.0-arm64-v8a.apk)** (**`3.94 MB`**, recommended for modern phones, Android 12+ / `minSdk 31`)
  - SHA-256: `7432C99FC92C261DE5631DD8F7D8D18EABF06492357EE8EE48D57787A7836AE7`
- **[DEAPH-Flipper-v2.2.0-x86_64.apk](https://github.com/OmenP007/DEAPH-Flipper/releases/download/v2.2.0/DEAPH-Flipper-v2.2.0-x86_64.apk)** (**`3.92 MB`**, emulators / x86_64 devices)
  - SHA-256: `44F8EADD624DC5EE8F9C19013960825642C244031A1F43C24BE7832CA2A4FD86`
- **[DEAPH-Flipper-v2.2.0-universal.apk](https://github.com/OmenP007/DEAPH-Flipper/releases/download/v2.2.0/DEAPH-Flipper-v2.2.0-universal.apk)** (**`5.19 MB`**, both ABIs)
  - SHA-256: `D239D2F8157B64D4305053676C9520BA5B5D511C4FA6641B7DE8020600E2E790`
- **Auto-updates via [Obtainium](https://github.com/ImranR98/Obtainium):** add `https://github.com/OmenP007/DEAPH-Flipper` as a GitHub source in Obtainium (APK regex filter: `arm64-v8a.*\.apk`).
- *(Signed with the default debug keystore when no `keystore.properties` / `DEAPH_KEYSTORE_*` env vars are provided.)*
- All release assets: [Releases / v2.2.0](https://github.com/OmenP007/DEAPH-Flipper/releases/tag/v2.2.0)

## Screenshots & Live Demo

<p align="center">
  <img src="docs/media/deaph-flipper-demo.gif" alt="DEAPH-Flipper Live Demo" width="280" />
</p>

<p align="center">
  <img src="docs/media/screen-landscape.png" alt="1:1 Horizontal Flipper Zero Chassis" width="90%" />
</p>

| Portrait Chassis | Flipper Menu | Simple Mode (`1.5.1.tar` imported) | Virtual SD `/ext` |
|:---:|:---:|:---:|:---:|
| <img src="docs/media/screen-portrait.png" alt="Portrait Flipper Chassis" width="200" /> | <img src="docs/media/screen-menu.png" alt="Flipper Menu" width="200" /> | <img src="docs/media/screen-simple.png" alt="Simple Mode Home" width="200" /> | <img src="docs/media/screen-sd-ext.png" alt="Virtual SD /ext" width="200" /> |

Full MP4 capture (`1.58 MB`): [docs/media/deaph-flipper-demo.mp4](docs/media/deaph-flipper-demo.mp4) · [GitHub Release stream/download](https://github.com/OmenP007/DEAPH-Flipper/releases/download/v2.0.0/deaph-flipper-demo.mp4)

## Features

- **Physical Flipper Zero Mode (Portrait & 1:1 Landscape)**
  - Immersive full-screen horizontal chassis in landscape with molded shell (`White`, `Black`, `Transparent`, `Amber`, `Slate`), top GPIO pin header, status LED, amber pixel-grid LCD, D-Pad, and Return button.
  - Classic **List** and **Grid** menus, Dolphin XP/level system, official `.png`/`.bm` animations, and playable **Snake**.
- **Simple Mode (4 tabs: Accueil, Payloads, Outils, SD /ext)**
  - **BadKB (Bluetooth HID)**: `BluetoothHidDevice` keyboard/mouse/consumer reports with 30 official `.kl` layouts (`en-US`, `fr-FR`, etc.), DuckyScript engine, touchpad, media remote, and Mouse Jiggler.
  - **Infrared**: Official universal `.ir` databases + codec engine (`NEC`, `Samsung`, `RC5`, `RC6`, `SIRC`, `Kaseikyo`, `RCA`, `Pioneer`) + custom **`.ir` file builder** saved to `/ext/infrared/`. Uses `ConsumerIrManager` when an IR blaster is present (or USB-C OTG).
  - **NFC (13.56 MHz)**: NDEF/UID/NTAG page reader (up to 16 pages), EMV PPSE `IsoDep` AID lookup (`aid.nfc`), real **physical NDEF Writer** (URL, Text, Wi-Fi WPA2 WSC TLV tags, auto-disarming after one write), and HCE service stub.
  - **mJS JavaScript Engine**: Native Flipper `mJS` compiled into `libflipper_core.so` (`print`, `console.*`, `delay`, `math`, mocked `notification`).
  - **LF RFID (125 kHz) Builder & Native C Decoder**: All **27 `lib/lfrfid` C protocols** compiled natively to generate `.rfid` files AND decode Facility Code / Card ID / Country Code via `protocol_dict_render_data()`.
  - **Sub-GHz `.sub` Analyzer & RAW Waveform Viewer**: Parses Flipper `.sub` Key/RAW files (frequency, preset, protocol, duration, min/max pulse) and renders the digital `RAW_Data` square-wave on screen + creates `Princeton` `.sub` templates (physical TX/RX still requires external CC1101 hardware).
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

Looking to jump in? Check open **[`good first issue`](https://github.com/OmenP007/DEAPH-Flipper/issues?q=is%3Aissue+is%3Aopen+label%3A%22good+first+issue%22)** and **[`help wanted`](https://github.com/OmenP007/DEAPH-Flipper/issues?q=is%3Aissue+is%3Aopen+label%3A%22help+wanted%22)** issues.

## License & Attribution

Licensed under **GNU GPLv3** ([LICENSE](LICENSE)) because this project compiles C sources and bundles official assets (`icons`, `dolphin`, `badusb`, `infrared`, `nfc`, `scripts`) from [flipperdevices/flipperzero-firmware](https://github.com/flipperdevices/flipperzero-firmware) (GPLv3).

Only benign diagnostic and official sample scripts are included. This project is for authorized testing, learning, and hardware companion use.
