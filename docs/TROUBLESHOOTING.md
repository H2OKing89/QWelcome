# Troubleshooting Guide

## Build Setup

Use JDK 17 or newer with Android SDK 36 installed. The app targets Java and Kotlin bytecode level 11, but Gradle and CI run on JDK 17.

```bash
chmod +x gradlew
./gradlew :app:assembleDebug
```

For a complete local check, run:

```bash
./gradlew :app:testDebugUnitTest \
  :app:compileDebugAndroidTestKotlin \
  :app:ktlintCheck \
  :app:detekt \
  :app:lintDebug \
  :app:assembleDebug
```

Use `./gradlew --warning-mode all <task>` when Gradle reports deprecations. The current protobuf toolchain may emit Gradle 10 compatibility warnings; identify the plugin or dependency source before changing build scripts.

## Google Services Errors

The repository includes non-production Google Services configurations for debug and smoke builds, in `app/src/debug` and `app/src/smoke`. CI uses those files too. `.github/actions/create-google-services` only adds a dummy configuration for the release ID.

For a local release build, provide a production `app/google-services.json` and signing material. Do not commit production Firebase configuration or keystores.

If `processDebugGoogleServices` or `processReleaseGoogleServices` fails:

1. Confirm the JSON file is at `app/google-services.json` for release builds or `app/src/debug/google-services.json` for debug builds.
2. Confirm the JSON contains an Android client whose package name matches the build: `com.kingpaging.qwelcome` for release, `com.kingpaging.qwelcome.debug` for debug, and `com.kingpaging.qwelcome.smoke` for the shrunk test build.
3. Run `./gradlew :app:processDebugGoogleServices` or `./gradlew :app:processReleaseGoogleServices` to isolate the failure.

## Proto DataStore and Generated Sources

Gradle generates the Proto classes again by itself after a change to `proto/src/main/proto/user_preferences.proto`. Only when the generated code looks wrong, try a clean build:

```bash
./gradlew clean :proto:build :app:assembleDebug
```

Keep field numbers stable. Add removed field numbers to `reserved`; reusing them can misinterpret persisted user data. `StoredSettingsTest` opens settings files that released versions saved. If it fails, correct the schema, never the files: the ones on the phones stay as they are.

## Device Tests

The tests in `app/src/sharedTest` also run with the unit tests, on an Android that Robolectric imitates. That is not a phone: no keyboard opens and no font is measured, so they are part of the device tests as well.

The others need a phone or an emulator. GitLab compiles them but does not run them, so somebody has to start them: all of them before every release, and the matching class after a change to a screen, to navigation or to saved data. They run in the debug or smoke app, which is removed afterwards together with everything it had saved. The real app beside it is not touched.

Always name the phone. Without `--serial` the tests start on every connected device. This lists the serials:

```bash
adb devices -l
```

All tests:

```bash
./gradlew :app:connectedDebugAndroidTest --serial <serial>
```

The tests of the shrunk build, which is the app as users get it:

```bash
./gradlew :app:connectedSmokeAndroidTest -PtestBuildType=smoke --serial <serial> \
  -Pandroid.testInstrumentationRunnerArguments.class=com.kingpaging.qwelcome.smoke.ReleaseSmokeTest,com.kingpaging.qwelcome.navigation.DestinationViewModelScopeTest,com.kingpaging.qwelcome.data.QrCodeImageServiceTest
```

For a single class, add its name to the first command, for example `-Pandroid.testInstrumentationRunnerArguments.class=com.kingpaging.qwelcome.ui.templates.TemplateEditorScreenTest`. When many tests in one run fail on a Samsung phone, run the failed classes again one by one before you look for a fault in the app.

The report is in `app/build/reports/androidTests/connected/`.

Connected tests install `androidx.test.services:test-services` temporarily through the `androidTestUtil` configuration. AGP's Unified Test Platform grants this package `MANAGE_EXTERNAL_STORAGE` during setup and removes the utility APK during cleanup. Keep its version aligned with the `androidx.test.services:storage` version resolved by AndroidX Test Runner. If the dependency is removed or mismatched, physical-device runs can print `No UID for androidx.test.services in user 0` before otherwise successful tests.

## Installation and Signing Problems

Debug and smoke builds have their own IDs (`com.kingpaging.qwelcome.debug` and `com.kingpaging.qwelcome.smoke`), so they install beside the real app and never replace it or its data.

An `INSTALL_FAILED_UPDATE_INCOMPATIBLE` error means the installed copy of the same build was signed with a different certificate. Use the same signing key for an update. For a development-only reinstall, uninstall the debug package first; this deletes the debug build's local data. Debug builds made before 24 December 2026 still use the release ID `com.kingpaging.qwelcome` and block the real app: export a full backup in that build, run `adb uninstall com.kingpaging.qwelcome`, then install the release and import the backup. Screen capture protection is not part of the backup, so switch it on again in Settings if it was on.

```bash
adb uninstall com.kingpaging.qwelcome.debug
adb install app/build/outputs/apk/debug/app-debug.apk
```

For local release builds, configure either the repository-root `qwelcome-release.keystore` or `KEYSTORE_FILE`, plus these environment variables:

- `KEYSTORE_PASSWORD`
- `KEY_ALIAS` (defaults to `qwelcome`)
- `KEY_PASSWORD`

The release workflow additionally requires `GOOGLE_SERVICES_JSON_BASE64` and `KEYSTORE_BASE64` repository secrets. It fails before signing if the pushed `vX.Y.Z` tag does not match `VERSION_NAME` or if `CHANGELOG.md` lacks that released version.

## Release and Versioning Problems

Use `scripts/bump-version.sh` or `scripts/bump-version.ps1` to update `version.properties`, move the `Unreleased` changelog entries, create the release commit, and create an annotated tag. Follow [the release guide](RELEASE_GUIDE.md) for the required branch and retagging order.

If the release workflow stops before signing, inspect the metadata error first:

- A tag must use the `vX.Y.Z` form.
- The tag version must equal `VERSION_NAME` in `version.properties`.
- `CHANGELOG.md` must have a non-empty `## [X.Y.Z]` section.

Correct the release branch, merge it, recreate the annotated tag on the final default-branch commit, and push the corrected tag. Do not bypass metadata checks by editing the workflow.
