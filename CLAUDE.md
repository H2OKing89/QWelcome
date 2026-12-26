# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Never

- **Write customer details to a new place:** name, phone, account number, network, password or the finished message in a file, setting, log line, crash report, notification or request to a server. The places that exist on purpose are the form and `SavedIntakeForm` (memory only), the message the technician sends, shares or copies, and the QR sign the technician saves, shares or prints.
- **Use a real person, phone number or employer** in code, tests, screenshots or commit messages. Take Jordan Example, (502) 555-0123, Example-Home-5G and Example Fiber.
- **Change the clipboard**, except when the technician taps Copy, or to remove the app's own message. Customer details are pasted from another app.
- **Change the package ID** `com.kingpaging.qwelcome`, the signing key or the GitHub address in `UpdateChecker.kt`. Installed copies would get no more updates. Only when the owner has renamed the repository does the address follow, see Common Pitfalls in the release guide.
- **Change or reuse a field number** in `user_preferences.proto`. Add removed numbers to `reserved`. Saved data depends on it.
- **Weaken what hides customer details** without asking: the 10-minute limit, screen capture protection, the hidden card in the app switcher, `backup_rules.xml` and `data_extraction_rules.xml`.
- **Add a permission, a network call or a library**, or raise `minSdk`, without asking.
- **Push to `master`, push a `v*` tag or publish** without being asked.
- **Commit anything from `docs/audit/`.** `master` is copied to a public GitHub page.

## Before You Finish

1. Run what the `android` job in GitLab runs. Both lines must pass. The lists of old exceptions (`app/detekt-baseline.xml`, `app/config/ktlint/baseline.xml`) may get shorter, never longer.

   ```bash
   ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:ktlintCheck :app:detekt :app:lintDebug
   ./gradlew :app:compileDebugAndroidTestKotlin :app:assembleSmoke
   ```

2. GitLab runs the screen tests in `app/src/sharedTest` on an imitated Android, but not the device tests. After a change to a screen, to navigation or to saved data, run the matching class on a phone, see [Device Tests](docs/TROUBLESHOOTING.md#device-tests).
3. Write in the merge request on which phone the change was tried, or that nobody tried it, and whether customer details are now stored or logged anywhere new.

## Guides

| Guide | Read it before you |
|-------|--------------------|
| [ARCHITECTURE](docs/ARCHITECTURE.md) | change the form, its time limit, navigation or storage, or add a feature |
| [DESIGN_SYSTEM](docs/DESIGN_SYSTEM.md) | change a screen or what the app says |
| [TROUBLESHOOTING](docs/TROUBLESHOOTING.md) | run device tests, or look for the reason of a failed build |
| [RELEASE_GUIDE](docs/RELEASE_GUIDE.md) | write the changelog, change the version, tag or publish |
| [GITLAB_CI](docs/GITLAB_CI.md) | change the pipeline or renew a token |

## Build Commands

```bash
# Debug APK. It has its own ID, so it installs beside the real app
./gradlew :app:assembleDebug

# Shrunk like the release, but signed for tests. Only GitLab builds a real release
./gradlew :app:assembleSmoke

# Unit tests
./gradlew :app:testDebugUnitTest

# Single test class
./gradlew :app:testDebugUnitTest --tests "com.kingpaging.qwelcome.util.PhoneUtilsTest"
```

## Architecture Overview

### MVVM with Explicit ViewModel Scopes

`MainActivity.kt` provides the shared `CustomerIntakeViewModel`, `SettingsViewModel`, and `TemplateSelectionViewModel` through `CompositionLocalProvider`:

```kotlin
// Only in Route functions and in AppNavGraph. Screens get plain state and callbacks.
val viewModel = LocalCustomerIntakeViewModel.current
val navigator = LocalNavigator.current
```

`TemplateListViewModel`, `TemplateEditorViewModel`, `ImportViewModel`, `ExportViewModel`, and `AddTemplatesViewModel` are destination-scoped in `AppNavGraph.kt` and passed directly to their routes. Template List keeps its state while the Editor is above it; after the library is removed or the process is recreated, persisted templates reload but transient filters start fresh. Import and Export intentionally start fresh when their destination is reopened or recreated after process loss. The intake form is emptied 10 minutes after the last activity (30 while the QR code is open). Within the 10 minutes it also comes back when Android closed the app; add every new form field to `SavedIntakeForm`. All shared providers are defined in `di/CompositionLocals.kt`.

### Data Flow

1. **UI Layer** (`ui/`) — Stateless Compose screens
2. **ViewModel Layer** (`viewmodel/`) — StateFlow for UI state, SharedFlow for one-shot events
3. **Data Layer** (`data/`) — Proto DataStore persistence via `SettingsStore`
4. **Navigation** (`navigation/Navigator.kt`) — Abstraction for intents (SMS, Share, Clipboard)

### Key Classes

| Class | Purpose |
|-------|---------|
| `SettingsStore` | Proto DataStore wrapper for templates, tech profile, settings |
| `AppViewModelProvider` | Stateless factory backed by the application-owned `AppContainer` |
| `Template` | Message template with UUID-based ID for conflict detection |
| `Navigator` | Interface abstracting Android intents for testability |

## Critical Patterns

### Template System

- Built-in default has `id = "default"` (constant `DEFAULT_TEMPLATE_ID`)
- New templates use `UUID.randomUUID().toString()`
- UI sentinel for creation: `id = "__new__"`
- Required placeholders: `{{ customer_name }}`, `{{ ssid }}`
- `TemplateProblems.of(content)` is the only check whether a template may be used, shared or sent
- Never change the first or last line in `TemplateText`: such messages stay in chats for years

### Proto DataStore

Data is stored in `user_preferences.pb`. Proto definitions are in `proto/src/main/proto/user_preferences.proto`.

### Phone Validation (NANP-Specific)

```kotlin
// Progressive mode for typing feedback, final mode for submit
validatePhoneNumber(phone, progressiveMode = true/false, resourceProvider)
```

Rules: 10 or 11 digits (11 must start with '1'), area code & exchange start with 2-9.

### SSID Validation

**32-byte limit** (UTF-8), not 32 characters. `WifiQrGenerator` validates bytes correctly.

### State Management

```kotlin
// UI state
private val _uiState = MutableStateFlow(CustomerIntakeUiState())
val uiState: StateFlow<CustomerIntakeUiState> = _uiState.asStateFlow()

// One-shot events (Toasts)
private val _uiEvent = MutableSharedFlow<UiEvent>()
val uiEvent: SharedFlow<UiEvent> = _uiEvent.asSharedFlow()
```

Use `collectAsStateWithLifecycle()` in Compose.

### Navigation

Routes are serializable types in `navigation/Routes.kt`, wired in `AppNavGraph.kt`.

### Import/Export

Two formats with versioned schema (`EXPORT_SCHEMA_VERSION`):
- **TemplatePack** — Templates only, name, text and ID (shared from the library, never replaces unasked)
- **FullBackup** — Templates, tech profile and the active template. Privacy settings stay on the phone

Files from every earlier version must still import.

## Theme System

- Dual light/dark mode (follows system)
- Standard colors: `MaterialTheme.colorScheme.primary/secondary/tertiary`
- Custom colors: `LocalCyberColors.current` (success, warning, etc.)
- Dark mode check: `LocalDarkTheme.current`

Custom components: `NeonPanel`, `NeonButton`, `NeonOutlinedField`, `CyberpunkBackdrop` in `ui/components/`.

## Testing

- Unit tests: `app/src/test`. Device tests: `app/src/androidTest`. Tests in `app/src/sharedTest` run as both, on the computer with Robolectric
- `WholeVisitTest` plays one customer visit on Android 8 and 15. It must pass after every change to the form or to sending
- Put a new screen test in `sharedTest`. It belongs in `androidTest` only when it needs the real application, pictures, printing or animation time. For a single test that needs a phone, call `onlyOnAPhone("why")` first
- Stand-ins for both, such as `FakeNavigator`, `FakeSoundPlayer` and `FakeAppUpdater`, are in `app/src/sharedTest`

```kotlin
// Provide only shared dependencies in tests via CompositionLocal
CompositionLocalProvider(LocalNavigator provides FakeNavigator()) { ... }
```

## Package Naming

- Use `import_pkg` (not `import` — reserved keyword)
- One folder per feature: `viewmodel/settings/SettingsViewModel.kt`, `ui/settings/SettingsRoute.kt`, `ui/settings/SettingsScreen.kt`
- The intake form sits directly in `viewmodel/` and `ui/`

## Text Input (Template Editor)

- Use `TextFieldState` / `rememberTextFieldState` / `BasicTextField` for multiline
- Never nest editors inside parent `verticalScroll`
- Apply `Modifier.imePadding()` for keyboard insets in dialogs
- Use `key(item.id)` when swapping/editing items

## Version Management

- Single source of truth: `version.properties` at project root (`VERSION_NAME`, `VERSION_CODE`)
- `app/build.gradle.kts` reads from this file — never hardcode versions in build files
- To release: add entries under `[Unreleased]` in `CHANGELOG.md`, only for what a user can notice, then run `scripts/bump-version.sh <major|minor|patch>`
- The script updates the properties file, rewrites the changelog, commits, and creates a git tag
- Pushing a `vX.Y.Z` tag to GitLab runs the `release` job (`scripts/release.sh`), which builds and signs the app. The `publish` job then waits for a click and publishes it with the changelog as a GitHub release, where installed apps look for updates

## SDK Requirements

- **minSdk:** 26 (Android 8.0)
- **targetSdk:** 36, **compileSdk:** 37
- **Java:** 11 is only the bytecode level. Gradle itself needs JDK 17 or newer
