<p align="center">
  <img src="docs/andronage.png" width="224" alt="Andronage">
</p>

<h1 align="center">Offline storage analyzer for Android</h1>

<p align="center">
  Find large files, explore folder sizes, and export a storage report from your phone.
</p>

<p align="center">
  <a href="https://github.com/AlSayyidAhmadSyaamil/Andronage/actions/workflows/android.yml"><img alt="Android build and tests" src="https://github.com/AlSayyidAhmadSyaamil/Andronage/actions/workflows/android.yml/badge.svg?branch=main"></a>
  <img alt="Android 11 or newer" src="https://img.shields.io/badge/Android-11%2B-006562">
  <a href="https://github.com/AlSayyidAhmadSyaamil/Andronage/releases/tag/v0.2.0-beta.1"><img alt="Version 0.2.0 beta 1" src="https://img.shields.io/badge/release-v0.2.0--beta.1-006562"></a>
</p>

<p align="center">
  <strong><a href="https://github.com/AlSayyidAhmadSyaamil/Andronage/releases/download/v0.2.0-beta.1/Andronage-v0.2.0-beta.1.apk">Download signed APK (2.07 MB)</a></strong>
  &nbsp; · &nbsp; <a href="https://github.com/AlSayyidAhmadSyaamil/Andronage/releases/tag/v0.2.0-beta.1">Release notes &amp; SHA-256</a>
  &nbsp; · &nbsp; <a href="https://github.com/AlSayyidAhmadSyaamil/Andronage/issues">Report an issue</a>
</p>

## Your first scan

Andronage reads file metadata locally. It shows the ten largest files and folders in the scan, then lets you explore any folder by size. The interface is currently in Indonesian.

1. **Install** the APK on Android 11 or newer. If you previously installed a debug build, save your reports before uninstalling it if Android rejects the update.
2. **Grant access** with **Atur akses semua file**, then return to Andronage.
3. **Scan** internal shared storage or a mounted SD card with **Pindai volume**. Keep the app open. Tap **Batalkan** to cancel.
4. **Explore** with **Jelajahi folder** or save a report before leaving the session. Choose a local destination to keep the report offline.

## Choose a report

| What you want to do | Export | What you get |
|---|---|---|
| Sort files in a spreadsheet | `files.csv` | One row per file with path, size in bytes, category and modification time |
| Review files and folders together | `Andronage-Tree.csv` | Seven columns following the WizTree Tree View layout |
| Investigate storage usage and scan coverage | `Andronage.zip` | Six CSVs covering files, folders, categories, extensions, scan totals and errors |

For a storage audit, start with `summary.csv` and `errors.csv` in the ZIP. Sum `SizeBytes` in `files.csv` for the scanned total. Adding a folder to its parent counts the same files twice.

The tree export leaves `Allocated` and `Attributes` empty. Direct import into WizTree is unverified. See the [CSV specification](docs/CSV_SPECIFICATION.md) for encoding and field details.

## Privacy and coverage

Android's **All files access** grants broad read and write permissions. The scanner only reads metadata. Andronage has no Internet permission, ads or analytics. You choose when to save or share a report. File names and paths can reveal personal information.

Android restricts access to private app data and some system folders. The scanned total can therefore be smaller than the space Android reports as used. Large scans keep metadata in memory for the current session.

## Build and test

Use JDK 17 and Android SDK Platform 35. Set `ANDROID_HOME` or configure `sdk.dir` in `local.properties`.

**Windows**

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

**Linux and macOS**

```sh
bash gradlew testDebugUnitTest lintDebug assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. The [beta test run](https://github.com/AlSayyidAhmadSyaamil/Andronage/actions/runs/50604414708) covered shared storage access on an Android 11 emulator and ten scans of 100,000 one-byte files in app cache. Physical-device performance on the Vivo Y20 2021 remains unverified.

[Architecture](docs/ARCHITECTURE.md) · [Security](docs/SECURITY.md) · [Testing](docs/TESTING.md) · [Roadmap](docs/ROADMAP.md)
