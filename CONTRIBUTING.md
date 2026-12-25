# Contributing to DEAPH-Flipper

Thank you for contributing!

## Branch Workflow

- **`main`**: Stable tagged releases only. Do not open feature PRs directly against `main`.
- **`develop`**: Default integration branch for all contributor work.
- Topic branches (branched from `develop`):
  - `feat/<scope>` — new features
  - `fix/<scope>` — bug fixes
  - `docs/<scope>` — documentation updates
  - `refactor/<scope>` — internal cleanup

Existing starter branches prepared for contributors:
- `develop`
- `feat/firmware-updater`
- `feat/ui-themes`
- `feat/hardware-bridges`

## Local Setup

1. Clone this repository and `flipperzero-firmware` **side by side**:
   ```bash
   git clone https://github.com/OmenP007/DEAPH-Flipper.git
   git clone https://github.com/flipperdevices/flipperzero-firmware.git
   git -C flipperzero-firmware submodule update --init lib/mlib
   ```
2. Install Android SDK 36, NDK `28.2.13676358`, CMake `3.22.1`, and JDK 17.
3. Run tests and build:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
   On Windows PowerShell:
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug
   ```

## Guidelines

- **No device-specific hardcoded branding** (no phone model names like `S26` or `Galaxy`, no placeholder `Demo` strings in app code/UI/native logs).
- **Honest hardware capability reporting**: never fake RF/GPIO/iButton hardware transmission when no physical radio/bridge is present.
- **Benign payloads only**: never commit malware, credential stealers, or destructive scripts.
- **Respect GPLv3**: keep attribution intact for any `flipperzero-firmware` code or assets.
- **Include tests** for pure Kotlin parsers/engines (`DuckyScriptEngine`, `FirmwarePackageManager`, `HeatshrinkDecoder`, `BmSpriteDecoder`, `SnakeGameEngine`, etc.) and attach screenshots/recordings for UI changes (both Portrait and Landscape when touching Flipper chassis UI).

## Commit Style

Use concise Conventional Commits:
- `feat(firmware): stream .tar.gz archives without loading full bytes in RAM`
- `fix(ui): prevent chip overflow on small screens`
- `docs: update hardware bridge setup guide`
