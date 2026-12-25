# Hello by QKing

Called Q Welcome up to version 2.7.3. The Android package ID (`com.kingpaging.qwelcome`), the signing key and the GitHub repository name stay the same, so installed copies keep updating.

A modern Android app for fiber internet technicians to quickly send professional WiFi welcome messages to new customers.

![Android](https://img.shields.io/badge/Android-26%2B-green?logo=android)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.0-blue?logo=kotlin)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material3-purple)
![License](https://img.shields.io/badge/License-MIT-yellow)

## Features

- **Quick Message Generation** — Fill in customer details and instantly generate a welcome message
- **Multiple Send Options** — SMS, Share sheet, or Copy to clipboard
- **QR Code Generation** — Generate WiFi QR codes customers can scan to connect
- **Light and Dark Themes** — Calm navy and lavender surfaces that follow the system setting
- **Custom Templates** — Create and manage multiple message templates
- **Import/Export** — Backup and share templates between devices
- **Privacy-Focused** — Customer data is stored on-device. The intake form is cleared after 10 minutes of inactivity (30 while the QR code is open), at the latest when the app is opened again, and a note on the form says so. If Android closed the app in the background, the form comes back within 10 minutes of the last activity. Crash reporting can be enabled or disabled in Settings
- **Input Validation** — Real-time validation with helpful error messages

## Requirements

- Android 8.0 (API 26) or higher
- ~10 MB storage

## Installation

### Option A: Download APK

1. Go to [Releases](https://github.com/H2OKing89/QWelcome/releases)
2. Download the APK from the latest release
3. Enable "Install from unknown sources" if prompted
4. Install and enjoy!

### Option B: Build from Source

```bash
# Clone the repo
git clone https://gitlab.qking.dev/H2OKing/hello-by-qking.git
cd hello-by-qking

# Make gradlew executable (Unix/Mac only)
chmod +x gradlew

# Build debug APK
# Unix/Mac:
./gradlew assembleDebug
# Windows:
gradlew.bat assembleDebug

# APK will be at: app/build/outputs/apk/debug/app-debug.apk
```

The repository includes a non-production Firebase configuration for debug builds. A **local** release build requires your own `app/google-services.json` in addition to release signing.

The **CI release workflow** (`.github/workflows/release.yml`) does not read a checked-in `app/google-services.json`; it generates one at build time and signs the APK from repository secrets. The following secrets must be configured under repo Settings → Secrets and variables → Actions:

| Secret | Purpose |
|---|---|
| `GOOGLE_SERVICES_JSON_BASE64` | Base64-encoded `google-services.json` for the release Firebase project, decoded to `app/google-services.json` before the build. |
| `KEYSTORE_BASE64` | Base64-encoded release signing keystore, decoded to `qwelcome-release.keystore`. |
| `KEYSTORE_PASSWORD` | Password for the release keystore. |
| `KEY_PASSWORD` | Password for the `qwelcome` signing key inside the keystore. |

## Tech Stack

- **Language:** Kotlin 2.4.0
- **UI:** Jetpack Compose with Material 3
- **Architecture:** MVVM with StateFlow
- **Storage:** Proto DataStore
- **Navigation:** Navigation Compose
- **QR Generation:** QRose library
- **Crash reporting:** Firebase Crashlytics (optional)
- **Updates:** GitHub Releases in-app updater
- **Min SDK:** 26 (Android 8.0)
- **Target SDK:** 36

## Project Structure

```text
app/src/main/java/com/kingpaging/qwelcome/
├── data/           # Data models, repository, DataStore
├── di/             # Dependency injection (CompositionLocal providers)
├── navigation/     # Navigator abstraction for intents
├── ui/             # Compose screens and components
│   ├── components/ # Reusable UI components
│   ├── theme/      # Colors, typography, theming
│   ├── settings/   # Settings screen
│   ├── templates/  # Template management
│   ├── export/     # Export functionality
│   └── import_pkg/ # Import functionality
├── util/           # Utility classes (QR, phone formatting, etc.)
└── viewmodel/      # ViewModels for each screen
```

## Source and automation

[GitLab](https://gitlab.qking.dev/H2OKing/hello-by-qking) is the primary development repository. The protected default branch is mirrored to [GitHub](https://github.com/H2OKing89/QWelcome); use GitLab for new changes. Existing GitHub releases and the app's GitHub-based updater remain in place. See [GitLab CI and mirror operations](docs/GITLAB_CI.md) for coverage and limitations.

## Development

### Prerequisites

- Android Studio (latest stable recommended)
- JDK 17 or newer (required by Gradle and CI; app Java and Kotlin bytecode targets remain 11)
- Android SDK 36

### Building

The Gradle tasks below are tested with JDK 17.

```bash
# Debug build
./gradlew assembleDebug

# Release build (requires signing config)
./gradlew assembleRelease

# Run unit tests (JVM)
./gradlew test

# Run connected Android instrumented tests (on a device or emulator)
./gradlew connectedAndroidTest

# Run Android Lint (all variants)
./gradlew lint
```

### Gradle Daemon JVM Metadata

- `gradle/gradle-daemon-jvm.properties` is generated by `updateDaemonJvm` and is intentionally ignored in git.
- Regenerate locally when needed with:

```bash
./gradlew updateDaemonJvm
```

### Code Style

This project follows standard Kotlin coding conventions. The codebase uses:

- MVVM architecture
- Unidirectional data flow with StateFlow
- Compose for all UI

### Project Guides

- [Architecture](docs/ARCHITECTURE.md)
- [Dependency updates](docs/DEPENDENCY_UPDATE_GUIDE.md)
- [Troubleshooting](docs/TROUBLESHOOTING.md)
- [Release and tagging](docs/RELEASE_GUIDE.md)

## Contributing

1. Create a feature branch (`git checkout -b feature/amazing-feature`)
2. Commit your changes
3. Push to GitLab (`git push origin feature/amazing-feature`)
4. Open a merge request in GitLab

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## Acknowledgments

- [QRose](https://github.com/nicholasodnotnieto/qrose) for QR code generation
- Jetpack Compose team for the amazing UI toolkit
