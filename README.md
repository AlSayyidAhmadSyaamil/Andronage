# Andronage

Offline Android storage analyzer, early v0.1.0 prototype. Android 11+.

1. Grant special all-files access in Settings and return to Andronage.
2. Choose a mounted shared storage volume. Keep the app open while scanning.
3. Inspect the largest entries or browse folders sorted by size.
4. Save files.csv or a ZIP containing all six CSV reports. Choose a local
   destination for offline use. Sharing is optional after a successful save.

Android grants read and write access. The scanner only reads metadata.
Private app data is outside scope. Hidden areas may produce no errors.
Results stay in memory until you leave the session. Large scans may exhaust RAM.
Reports contain potentially private paths. Review before sharing.

## Build

Use JDK 17 and the Android SDK with platform 35. Configure ANDROID_HOME
or local.properties. Run `gradlew.bat testDebugUnitTest lintDebug assembleDebug`
on Windows or `bash gradlew testDebugUnitTest lintDebug assembleDebug` on Linux.
Debug output is in app/build/outputs/apk/debug/. GitHub Actions also builds
a debug artifact on successful checks. No release signing key is included.

See [report format](docs/CSV_SPECIFICATION.md), [device checks](docs/TESTING.md)
and [roadmap](docs/ROADMAP.md).
