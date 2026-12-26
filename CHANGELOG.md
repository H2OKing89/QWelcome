# Changelog

All notable changes to Hello by QKing, called Q Welcome up to version 2.7.3, will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed

- **One Look Everywhere** - Everything you can tap has the same lavender, and corners match on all screens. The search box and the small notes are easier to see in the sun. Backup no longer shows a cloud, because the app uploads nothing by itself: you choose where a backup goes.
- **Calmer Template Library** - More templates fit on the screen. Cards show "Customer name" instead of `{{ customer_name }}`, and only the one in use says "In use".
- **Use Now** - After you create or change a template, one tap puts it in use.
- **Use and Edit in the Preview** - Read a template with a long press, then use or change it right there.
- **Customize a Copy Stores Nothing Before You Tap Create** - Looking around no longer leaves a "Default (Copy)" behind.
- **A Changed Template Keeps Its Place** - Before, it jumped to the end of the menu.
- **Create Says What Is Missing** - Without a name, the button now tells you and puts the cursor there. Sentences start with a capital letter.

### Removed

- **Tags and the Rename Window** - The name is the first thing in Edit. Tags you already have stay in your backups.
- **Warning Above 20 Templates** - It recommended an archive that never existed.

### Fixed

- **Last Line of a Long Message** - It no longer hides behind the phone's navigation buttons.

## [2.12.0] - 2026-12-26

### Changed

- **One Steady Row of Buttons** - Text, QR code and Share now sit in one row that stays the same when the keyboard opens or closes. Before, Share and Copy popped in and pushed everything up.
- **Wi-Fi Sign Easier to Read** - Larger text, and I, l and 1 look different in the network name. A hidden network says so. The code copes better with stains and scratches. The saved picture is now made for A4 or Letter paper and is ready faster.
- **Sharing the Sign Helps on the Same Phone** - Next to the picture stands the network name, the password and how to connect, for customers who cannot scan their own screen.
- **Two Kinds of Buzz, No Beep** - One buzz for "it worked", another for "something is missing or failed". A tap alone no longer buzzes.
- **Plainer Words** - Each thing has one name everywhere, errors are whole sentences, and Privacy says when customer details are cleared.

### Removed

- **Copy Button** - From Android 10 on, the window behind Share has its own Copy. A message copied there stays on the clipboard when you tap New customer, so copy something else before you paste for the next one.
- **Crash Reports** - The switch is gone, and so is Google's crash service inside the app. The app is smaller and needs one permission less.

### Fixed

- **Special Characters in the QR Code** - A colon in a network name or password is now marked the way the Wi-Fi code format asks for. Without that, a scanner app could read it wrong.
- **Print Queue Without the Network Name** - The job is just called "Wi-Fi sign".
- **Phone Number Always Visible** - With larger text the Text button could lose the phone number. It now goes on a second line.

## [2.11.0] - 2026-12-25

### Changed

- **Text and QR Code Side by Side** - Both buttons now always sit at the bottom, so there is no more scrolling to the QR code. The Text button, called SMS before, shows the number it will use. Share and Copy are below, and step aside while the keyboard is open to leave more room for the form.
- **QR Code Says What Is Missing** - Tapping it too early takes you to the network name or password that is still needed.
- **Shorter Wi-Fi Security Menu** - Three choices instead of five: "WPA2 / WPA3", "WPA3 only" and "Open, no password". Two of the old ones made exactly the same QR code as the first. The row shows what is chosen without opening it.
- **One Way to Share a Template** - "Text to a colleague" is gone. "Share…" does the same, and Messages is in its list.

### Fixed

- **Password Survives a Wrong Tap** - Choosing an open network by mistake no longer deletes the password you typed.

## [2.10.0] - 2026-12-25

### Added

- **Paste Five Details in a Row** - Tap the first field, open your keyboard's clipboard list and tap one item after the other. After each pasted detail the cursor moves on to the next empty field by itself. It stays where it is while you type, when a pasted detail has an error or a hint, such as a space at the end, after a password of letters only, and with a screen reader on.

### Changed

- **Import Shows What It Will Do** - Before you confirm, each template of a backup says "New", "Replaces yours" or "Unchanged", and which one is in use now. The text of one that replaces yours is open to read. You also see whose profile you get and which message is in use afterwards.
- **Share Your Backup as a File** - Share in Export sends one file, for Quick Share, e-mail or Drive, instead of a screen full of code. "Copy", the raw text and the list of recent share apps are gone. The file is called "Hello-by-QKing-backup" with the date.
- **Calm While You Type** - Phone number and password no longer turn red before you are finished. The phone number counts the digits, and a value that is too short is marked when you leave the field.
- **Phone Numbers You Can Check** - A complete number is shown as (502) 555-0123 as soon as you leave the field.
- **Clearer Words Under the Phone Number** - One digit too many now says so, instead of "US numbers start with 1".
- **Your Backup File Is the Only Backup** - Android no longer copies leftovers of the app, such as crash files, into your Google account. Templates and profile were never part of that. To move to a new phone, save a backup in Settings, Export.
- **Open Networks** - A message now says "Password: none needed" instead of "Password: No password - open network".

### Fixed

- **Foreign Numbers** - A few numbers from abroad, such as Norwegian ones, were taken for US numbers. Messages would have opened with a stranger's number.
- **Names in Capitals** - TJ, J.R., III and DEBRA'S PLACE come out right in the message.
- **An Empty Profile Never Wipes Yours** - A backup from before you filled in your profile leaves it alone.
- **Plain Words About a Bad Backup** - A damaged file is called damaged, without lines of computer text.
- **No Messaging App** - If no app can open the text, Hello says so, instead of an empty Android window.
- **Old Errors Go Away** - Choosing a template that does not need the account number or the password removes the error under that field.

## [2.9.0] - 2026-12-25

**Phones with Android 9 or 10 need this version once by hand:** open the release page on the phone and install the app from there. After that, updates work from inside the app again.

### Added

- **Share a Template** - Tap the three dots on a template. "Text to a colleague" opens Messages with the template as readable text. "Share…" sends one or several as a file, for Quick Share, e-mail or Drive, or one as text to any other chat. Only the name and the text go out, never your profile or a customer.
- **Add a Template Somebody Sent You** - Copy the message, then tap Template on the form and Paste a template. Or tap the received file, or use Add in the template library. You see the whole text before anything is stored. If you have another version of it, both are kept unless you choose Replace.
- **Mistyped Details Are Caught** - A slip such as {{ pasword }} is named while you write a message. SMS, Share and Copy stop as well, so a customer never gets a gap or program code. The same goes for a web link that would send customer details to a website.
- **Screen Stays On While Scanning** - The phone no longer goes dark for the first five minutes while the QR code is open.
- **Hint About Invisible Characters** - If a pasted network name or password contains a special space or a character you cannot see, the app points it out. It never changes the value by itself.
- **Start Again After a Damaged File** - If the saved settings are ever damaged, you can start with default settings and import a backup, instead of being locked out. Screenshots are blocked after such a start until you allow them in Settings.

### Changed

- **Faster Screens** - Moving between screens takes 0.2 seconds instead of 0.7.
- **Easier to Read Wi-Fi Details** - Network name and password use a fixed-width font, so I, l and 1 look different. A field with an error has a red outline instead of a red block.
- **Save the Sign With One Tap** - The question before saving is gone. A line above the buttons says that the sign shows the password and that pictures may be copied to your photo backup.
- **New Customer Clears the Copied Message** - If the last thing you copied is a message from Hello, New customer removes it from the clipboard. Whatever you copied in other apps stays.
- **Import Never Replaces a Template Unasked** - Settings, Import now shows shared templates on the same page as above. Only a full backup replaces templates you already have, and it says so before you confirm.
- **Export Is for Your Backup** - "Template Pack" is gone from Export. Share templates from the template library instead.
- **Copies Get Their Own Name** - A second copy of a template is called "(Copy 2)".
- **Clear Words About Import and Backup** - Importing a backup says what is added and what is replaced, and that nothing else is deleted. The Backup page reminds you to save a backup before you change phones.
- **Before You Install an Update** - The page names the version and says that installing clears the customer on the form. The download notification goes away when the file is there; come back to About & updates to install.
- **Release Notes and Download** - The button in About & updates opens the latest release.
- **Smaller Download** - The app is about 0.3 MB smaller.

### Fixed

- **Customer Passwords Stay Out of Your Password Manager** - The phone no longer offers to save a customer's Wi-Fi password as if it were your own login.
- **The Right Message After Back** - A quick tap right after Back can no longer choose another message without you noticing.
- **Whole Backups** - Saving a backup over an older, longer file no longer damages it. A file that was damaged this way before stays damaged: open yours once with Import, up to the review page, and save a new one if it fails.
- **Updates on Android 9 and 10** - The app accepts its own update there again.
- **Android Says Whether an Update Worked** - From the next update on, you see "App installed" or the reason why not.
- **Safer Settings** - Losing power right after saving can no longer destroy your templates and profile.
- **Pasted Text Shows the Way It Goes Out** - Line breaks and tabs from a copied name, phone or account number become a space. Around a network name or password they are dropped; inside one, the app shows an error instead of sending something that does not work.
- **Names Stay As Typed** - The keyboard no longer corrects customer names by itself.
- **App Switcher on Android 12 and Older** - It no longer shows a customer's details. On these phones a filled-in form cannot be photographed or recorded.
- **Saving the Sign Always Answers** - You see whether the sign was saved, also if you close the QR code or turn the phone right after tapping Save.
- **One Form Only** - Opening the app from the installer and later from the home screen no longer shows a second, empty form on Android 13 and older.

## [2.8.0] - 2026-12-24

### Added

- **Wi-Fi Sign to Print** - The QR code now comes as a finished sign with the network name and password. Print it, save it as a PDF or picture, or share it.
- **WPA3, WPA2 and Hidden Networks** - Advanced options on the intake form set the security type and mark a hidden network, so the QR code fits the customer's router.
- **Undo for New Customer** - New customer can be undone for 10 seconds.
- **Privacy & Protection** - A new page in Settings. Screen capture protection hides the app in screenshots, recordings and Recents. Crash reporting is off until you switch it on.
- **Review Before Importing** - Before a backup or template file is imported, the app names each template that lacks something and says what it is.
- **Settings Recovery** - If the saved settings or old templates cannot be opened, the app says so and offers to try again or save a recovery copy, instead of starting empty.
- **Tap-First Template Library** - Added whole-card template selection, long-press previews, compact overflow actions, tag filtering, search, Rename, and a clear active-template indicator for faster field use.
- **Template Selection Test Coverage** - Added persistence and Compose coverage for recency ordering, Undo, invalid templates, tags, Rename, IME focus, and lifecycle event ownership.

### Changed

- **Settings in Sections** - Profile, templates, backup, privacy and updates each have their own page, with a preview of your signature and a warning before unsaved changes are lost.
- **New Name: Hello by QKing** - Q Welcome is now Hello by QKing, with a new mark on the home screen, the splash screen and the app bar. Look for it under H in the app list. Installed copies update as before and keep their profile and templates. New QR images are saved in Pictures/Hello by QKing; earlier ones stay in Pictures/QWelcome.
- **Readable Wi-Fi Password** - The password on the intake form is now shown while you type, with the eye button to hide it. The keyboard starts names with a capital letter, spaces around the name and account number are dropped, and a network name or password that starts or ends with a space is pointed out. On Android 13 and newer, the app's card in Recents no longer shows the form.
- **Fresh Start for Each Customer** - New customer now returns to the top of the form, closes Advanced options, and sits a little further from the Settings button.
- **Test Builds Beside the Real App** - Debug and smoke builds have their own app ID and name, so they no longer replace the installed app or its templates.
- **Focused Template Editor** - Reworked the template editor into a dedicated message workspace with placeholder insertion, keyboard-safe controls, tag management, validation feedback, and unsaved-change protection.
- **Template Recency and Undo** - Persist template last-used timestamps and provide a transaction-safe Undo action after changing the active template.

### Fixed

- **Half-Filled Form Kept** - When Android closes the app in the background, the intake form is still there when you come back within 10 minutes. It is kept in the phone's temporary memory and not written to a file.
- **Cleared Form Explained** - The form is still cleared after 10 minutes of inactivity, and choosing a template now counts as activity. A note at the top says that the form was cleared, the keyboard closes and the form starts at the top.
- **Cleared Details Stay Cleared** - Ctrl+Z on an attached keyboard no longer brings back the previous customer's text. Details past the 10 minutes no longer flash up when the phone was turned in the background, and they are also cleared while another app is used in split screen on Android 8 and 9.
- **QR Code Stays Open While Scanning** - An open QR code no longer closes after 10 minutes. The form is kept for up to 30 minutes while the code is open, and closing it starts the normal 10 minutes again.
- **Crash Reports Arrive** - Earlier versions were built without a working connection, so their crash reports never reached anyone.
- **Undo After New Customer** - The Undo bar closes after 10 seconds or as soon as the next customer is typed, and can no longer replace the new customer with the previous one.
- **Blank Screen After a Double Tap on Back** - Two quick taps on a back arrow no longer close the main screen as well.
- **SMS Right After Copy** - SMS, Share and Copy no longer block each other for two seconds, and a repeat tap is ignored without an error message. The extra "copied" pop-up over the SMS button is gone.
- **Back on Android 11 and Older** - Back on a filled form now hides the app, as on newer versions, instead of discarding the customer's details.
- **Import Template Restore** - Restore an imported active template without incorrectly recording it as a local template use.

## [2.7.3] - 2026-04-18

### Added

- **UI Tests for Template Editor** - Added comprehensive automated UI tests for the Template Editor screen ensuring reliable validation, character limit handling, and discard dialog behavior.

### Changed

- **Dependency Updates** - Updated various core dependencies to their latest stable versions for 2026:
  - Kotlin 2.3.20
  - Compose BOM 2026.03.01
  - Android Gradle Plugin 9.1.1
  - Navigation Compose 2.9.7
  - Firebase BOM 34.12.0
  - Protobuf 4.34.1
- **Gradle 10 Compatibility** - Resolved various deprecation warnings including multi-string dependency notation in the proto module and deprecated ClipboardManager APIs.

### Fixed

- **Code Quality Cleanup** - Fixed multiple Kotlin compiler warnings, removed unnecessary non-null assertions, and migrated to modern `LocalClipboard` APIs (Note: `Navigator.kt` continues to use the standard system `ClipboardManager` as it operates outside the Compose context).

## [2.7.2] - 2026-02-18

### Fixed

- **QR Sheet Reappear Bug** - QR code bottom sheet no longer silently reopens after a user clears the SSID or password and then re-enters valid values; sheet state is now managed in the ViewModel with an automatic guard that resets the sheet whenever QR conditions become invalid
- **QR Enabled Logic Centralized** - Moved `qrEnabled` computation from the composable into `CustomerIntakeUiState` as a derived property and `showQrSheet` into ViewModel state, making both testable and consistently enforced across all state transitions

### Changed

- **AGP 9.0.0 → 9.0.1** - Updated Android Gradle Plugin to latest patch release
- **Kotlin 2.0.21 → 2.2.10** - Updated Kotlin to latest release
- **Gradle 9.1.0 → 9.2.1** - Updated Gradle wrapper distribution

### Documentation

- **Release Guide Phase 0** - Documented the required pre-release flow: all fix/feature PRs must be merged into `master` before the release branch is cut

## [2.7.1] - 2026-02-12

### Fixed

- **Template Editor Keyboard Overlap** - Replaced dialog-based template editing with a dedicated full-screen editor route so keyboard insets no longer hide editor actions, while preserving validation and unsaved-change protections

## [2.7.0] - 2026-02-11

### Added

- **Template Tags and Filtering** - Added template tags in the editor, tag suggestions, and tag filter chips in template management for faster organization and lookup
- **Template Count Soft-Limit Warning** - Added a dismissible warning banner when template count exceeds 20 to help keep the app responsive with large template sets
- **Recent Share Targets** - Added recent share target memory and quick-share actions in export so frequently used apps are one tap away

### Changed

- **Share Flow Enhancements** - Improved sharing with optional subjects, direct share-to-app support, and chooser target tracking to streamline repeat exports
- **Import/Export Roadmap Organization** - Moved JSON import/export roadmap and related archived planning docs under `docs/ARCHIVE` for clearer documentation structure
- **Build Docs Clarity** - Updated README build/test instructions for Windows and Unix workflows, including Gradle daemon metadata notes

### Fixed

- **Share Target Error Handling** - Hardened share target resolution and fallback behavior to avoid failures when apps are unavailable or restricted
- **Imported Default Template Selection** - Fixed default template activation after import when conflict resolution remaps template IDs

## [2.6.1] - 2026-02-10

### Fixed

- **App Installer Robustness** - Enhanced install intent creation to verify install activity exists before launching, preventing crashes on devices without package managers
- **SHA256 Digest Parsing** - Fixed `extractSha256Hex()` to handle case-insensitive "sha256:"/"SHA256:" prefix normalization for better digest compatibility
- **Signer Set Validation** - Fixed `signerSetsMatch()` to correctly handle empty installer or archive signer sets, returning false instead of throwing exceptions
- **Update Installation Message** - Corrected error message resource reference to display appropriate "update installation unavailable" message instead of browser error text

### Changed

- **Installer Intent Creation** - Refactored to use `setDataAndType()` with MIME type constant for more robust APK installation handling

## [2.6.0] - 2026-02-09

### Added

- **In-App Updater** - Implemented GitHub-based automatic update checking and installation for users outside the Play Store with DownloadManager integration, signer fingerprint validation, and background download support
- **AppUpdater Interface** - New abstraction layer for update operations enabling testable update flows and dependency injection in ViewModels
- **GitHubAppUpdater Implementation** - Production updater service handling GitHub release API queries, APK download management, and secure package installation with full signer verification
- **UpdateChecker Enhancements** - Expanded release parsing to extract APK download URLs, file sizes, and publication timestamps for comprehensive update metadata
- **Update UI in Settings** - Added update checking, download progress, and install prompts in SettingsScreen with visual indicators for available updates and download status
- **FakeAppUpdater Test Double** - Created test implementation of AppUpdater for isolated ViewModel and UI testing without network or system dependencies
- **Compose UI Tests for Update Dialog** - Added SettingsScreenUpdateDialogTest covering update available/checking/error states, download progress, and install prompts
- **Comprehensive Updater Unit Tests** - Created GitHubAppUpdaterTest (301 lines) with tests for download status parsing, signer validation, and update metadata extraction
- **UpdateChecker Test Coverage** - Expanded UpdateCheckerTest with edge cases for empty assets, non-APK files, and malformed release responses

### Changed

- **SettingsViewModel Update State Management** - Enhanced with `UpdateState` sealed class (Idle/Checking/Available/Error), download progress tracking, and lifecycle-aware download status polling
- **Settings Screen Layout** - Reorganized to accommodate update checking UI with polished error handling, download progress bars, and install action buttons
- **AndroidManifest Permissions** - Added `REQUEST_INSTALL_PACKAGES` permission and package visibility queries for Android 11+ install intent compatibility
- **FileProvider Configuration** - Created `file_paths.xml` with external downloads path mapping for secure APK file sharing during installation

### Fixed

- **Test Cursor Mocking** - Replaced framework MatrixCursor with fully mocked Cursor in GitHubAppUpdaterTest to ensure reliable unit test execution without Robolectric
- **Compose Lint Error** - Pre-captured `stringResource()` values before `LaunchedEffect` blocks in SettingsScreen to satisfy LocalContextGetResourceValueCall lint rule
- **APK Signer Key Rotation** - Enhanced `getSignerFingerprints` to include `signingCertificateHistory` for apps using Android key rotation, preventing false rejections of valid upgrades
- **DownloadManager Roaming** - Set `setAllowedOverRoaming(false)` to prevent unexpected data charges for users on roaming networks
- **Exception Handling Specificity** - Replaced broad `Exception` catches with targeted `IOException` and `IllegalArgumentException` handlers in updater code for precise error diagnosis

## [2.5.0] - 2026-02-09

### Added

- **Comprehensive Test Coverage** - Added Compose UI tests for CustomerIntakeScreen with 144 test cases, DataStore migration tests, and ViewModel tests for Import and Settings screens ensuring robust functionality across the app
- **FakeNavigator and FakeSoundPlayer Test Utilities** - Created test doubles for improved test isolation and behavior verification in unit and integration tests
- **SoundPlayer Interface** - New abstraction layer for audio feedback decoupling UI components from concrete SoundManager implementation for improved testability
- **WiFi Validation Rules** - Centralized validation constants and logic in dedicated `WifiValidationRules` utility for consistent WiFi SSID and password validation across the app
- **Modular Import/Export Services** - Split monolithic `ImportExportRepository` into focused services: `ExportService`, `ImportValidationService`, and `ImportApplyService` for better maintainability
- **Settings Store Mappers** - Extracted proto mapping logic into dedicated `SettingsStoreMappers` module separating data transformation from storage operations
- **DataStore Migration Module** - Moved Preferences-to-Proto migration logic into standalone `PreferencesToProtoMigration` class with comprehensive error handling
- **Template Metadata Fields** - Added `sortOrder` and `tags` fields to Template proto for future customization and categorization features

### Changed

- **SoundManager Lifecycle Management** - Wired SoundManager to ProcessLifecycleOwner in QWelcomeApplication for automatic cleanup when app backgrounds, preventing audio resource leaks
- **UI Sound Decoupling** - Replaced direct SoundManager calls in UI components with SoundPlayer interface via CompositionLocal, enabling dependency injection and testable sound feedback
- **Refactored Large Composables** - Split 489-line CustomerIntakeScreen into focused sub-composables (`GradientHeader`, form components) improving readability and maintainability
- **Template List Screen Reorganization** - Restructured TemplateListScreen with improved layout, better error messaging, and enhanced user feedback
- **Import/Export Error Handling** - Comprehensive error message localization and improved validation feedback across import and export workflows
- **AppViewModelFactory Optimization** - Cached ViewModelFactory instance using `remember {}` in MainActivity preventing unnecessary recreations on recomposition
- **Replaced Material Components Theme** - Switched from `Theme.MaterialComponents.DayNight.NoActionBar` to `Theme.AppCompat.DayNight.NoActionBar` in themes.xml removing unused Material View dependency
- **Updated AppCompat Dependency** - Removed direct `com.google.android.material:material` usage, added explicit `androidx.appcompat:appcompat:1.7.1` via version catalog
- **UiEvent Sealed Classes** - Converted sealed class instances from `object` to `data object` following Kotlin 1.9+ best practices for better debugging output

### Fixed

- **Import ViewModel String Resource** - Corrected string resource reference in ImportViewModel error handling
- **Settings ViewModel Externalization** - Moved hardcoded strings to string resources for proper localization support
- **Export Status Emoji** - Removed unnecessary emoji from export status string for cleaner UI presentation

### Removed

- **ExampleInstrumentedTest.kt** - Removed default Android Studio placeholder test file
- **Unused View Material Dependency** - Eliminated dependency on `com.google.android.material:material` reducing APK size and build complexity

## [2.4.0] - 2026-02-08

### Added

- **String Resources for Localization** - Migrated all hardcoded UI strings to `strings.xml` across CustomerIntakeScreen, SettingsScreen, NeonComponents, QrCodeBottomSheet, ExportScreen, ImportScreen, and TemplateListScreen with comprehensive accessibility support including content descriptions for screen readers
- **NeonDropdownMenuBox Component** - New cyberpunk-styled dropdown wrapper component that encapsulates Material3 ExposedDropdownMenuBox with experimental API annotations, providing reusable dropdown functionality with consistent theming
- **NeonTopAppBar Component** - New cyberpunk-styled top app bar wrapper component that encapsulates Material3 TopAppBar with experimental API annotations, ensuring consistent navigation bar styling across screens
- **SoundManager Lifecycle Management** - App-level lifecycle observer in QWelcomeApplication for automatic SoundManager restart on app foreground and shutdown on background with comprehensive error handling and Crashlytics logging
- **Lifecycle Process Dependency** - Added androidx.lifecycle:lifecycle-process for ProcessLifecycleOwner support in app lifecycle management

### Changed

- **WiFi Validation Refactoring** - Centralized SSID and password validation logic in WifiQrGenerator utility, removing duplicate validation code from CustomerIntakeViewModel and improving maintainability
- **Experimental API Isolation** - Removed `@OptIn(ExperimentalMaterial3Api::class)` annotations from screen composables (CustomerIntakeScreen, SettingsScreen) by encapsulating experimental APIs in dedicated wrapper components
- **AppViewModelFactory Optimization** - Use `remember {}` in MainActivity to cache ViewModelFactory instance, preventing unnecessary recreations on recomposition
- **Lifecycle Version Consolidation** - Unified lifecycle dependency versions in libs.versions.toml using single `lifecycle = "2.10.0"` reference instead of separate version entries for runtime, viewmodel-compose, and process artifacts
- **Build Configuration** - Enabled Gradle parallel builds in gradle.properties and added KotlinJvmCompile configuration in app/build.gradle.kts for explicit JVM target specification
- **Error Handling** - Enhanced SoundManager lifecycle error handling to pass exceptions directly to Crashlytics with contextual logging instead of RuntimeException wrapping, preserving original exception types for better diagnostics
- **Code Organization** - Moved companion object placement in QWelcomeApplication to end of class per Kotlin style conventions
- **Import Structure** - Migrated wildcard imports to explicit imports in SettingsScreen for improved code clarity
- **Sealed Class Instances** - Converted `object` to `data object` for UiEvent sealed class instances following Kotlin best practices
- **Bump Script Changelog Handling** - Fixed PowerShell bump-version.ps1 to properly move [Unreleased] entries to version headings using state machine approach, replacing broken regex-based implementation

### Fixed

- **Accessibility** - Added comprehensive content descriptions for all interactive UI elements including buttons, icons, dropdowns, and navigation elements to improve screen reader support
- **Annotation Placement** - Relocated `@OptIn` annotations from file level to function level for better code clarity and reduced annotation scope

### Removed

- **ExampleUnitTest.kt** - Removed unused placeholder test file from test source set

## [2.3.3] - 2026-02-07

### Added

- **Comprehensive Haptic Feedback** - All interactive UI elements now provide tactile feedback for improved user experience:
  - Back navigation buttons across all screens
  - Template list actions (create, edit, duplicate, delete)
  - Export screen checkboxes and export option cards
  - Settings screen buttons (save, discard, check for updates)
  - Customer intake dropdown menu items and network toggle
  - Template variable copy buttons
  - Search field clear button
- **Release Documentation** - Added comprehensive `docs/RELEASE_GUIDE.md` with step-by-step release workflow for AI agents
- **Import Size Validation** - Enhanced import size limit messaging with dedicated `formatBytesAsMb()` helper
- **Enhanced Error Logging** - Added stack trace logging for QR code save/share failures and file save errors for better diagnostics

### Changed

- Consolidated duplicate SecurityException/IOException handling in export file save flow
- Updated Copilot instructions to reference release guide documentation

### Fixed

- **Code Quality** - Removed excessive trailing blank lines in UpdateChecker.kt

## [2.3.1] - 2026-02-02

### Fixed

- **Tech Profile Import Sync** - Settings screen now immediately displays imported tech profile data (name, title, dept) without requiring navigation away and back
- **Legacy JSON Support** - Added backward compatibility for older exports using `"area"` field instead of `"dept"`

### Changed

- Added `LaunchedEffect` in SettingsScreen to sync local state with imported data
- Enhanced `ExportedTechProfile` with fallback logic for area/dept fields

## [2.3.0] - 2026-02-01

### Added

- **Real-time Placeholder Validation** - Template editor shows missing required placeholders as you type
- **Discard Changes Dialog** - Confirmation prompt when dismissing editor with unsaved changes
- **Template Search** - Filter templates by name in the template list
- **Interactive Placeholder Chips** - Tap chips to insert placeholders at cursor position
- **Keyboard Navigation** - Name field → Next → focuses Content field in template editor
- `Template.sortOrder` field for custom template ordering (default pinned at top)
- `Template.tags` field for future categorization features
- `Template.findMissingPlaceholders()` with whitespace-tolerant regex validation
- `Template.hasRequiredPlaceholders()` convenience helper
- `InteractivePlaceholderChip` component with haptic feedback
- `CollapsiblePlaceholderChips` FlowRow component with expand/collapse
- `PlaceholderLabels` object for short display labels
- `TemplateTest` with 16 test cases for placeholder validation
- `docs/WEB_PORTAL_README.md` for companion config generator web tool

### Changed

- **Template Editor Dialog** - Increased height to 85% for comfortable editing
- **Template Cards** - Compact layout with always-visible action icons (edit, duplicate, delete)
- **Settings Screen** - Removed inline template editing, now links to dedicated Templates screen
- `TemplateListViewModel` validates required placeholders before save
- `TemplateListUiState` now includes `searchQuery` and `validationError` fields

### Removed

- Inline template editing from Settings screen (~200 lines of code)
- `safeTruncate()` helper function (no longer needed)

## [2.2.0] - 2026-02-01

### Added

- **Firebase Crashlytics** - Production crash reporting with automatic stack traces (disabled in debug)
- **Open Network WiFi Support** - Generate password-free QR codes for guest networks with `WIFI:T:nopass` format
- **Template Variables Sheet** - Bottom sheet showing all available placeholders with copy-to-clipboard
- **Settings Rate Limiting** - 60-second cooldown on update checks to prevent GitHub API abuse
- **Version Comparator** - Full SemVer 2.0 support with proper pre-release and build metadata handling
- **Build-Logic Convention Plugins** - Gradle convention plugins for centralized Android and Compose configuration
- New string resources for update check feedback and WiFi labels
- `TimeProvider` interface for testable, monotonic time sources
- `FakeTimeProvider` for unit tests with manual time control
- 3 new unit tests for auto-clear and process death scenarios

### Changed

- **BREAKING: Jetpack Navigation Compose** - Replaced manual Screen enum with type-safe `@Serializable` routes
- **Settings UI** - Reorganized with Save button at top, dismissible update notifications, About section at bottom
- **Cyberpunk Theme** - Added disabled state styling for `NeonOutlinedField`, Danger Zone uses `NeonButton` with error glow
- **Password Validation** - Automatically skipped for open networks, enabling password-free WiFi configurations
- **QR Section** - Shows "Open (No Password)" for unsecured networks instead of requiring password
- **Error Handling** - Better browser failure handling and rate-limit detection for update checks
- `CustomerIntakeViewModel` now uses `SavedStateHandle` to persist background timestamp
- `Navigator.copyToClipboard()` now returns `Boolean` to indicate success/failure
- All interval timing uses monotonic clock instead of wall clock

### Fixed

- **Issue 2:** Removed unused `template_var_service_type` string resource
- **Issue 3:** Auto-clear timeout now persists across process death using `SavedStateHandle`
- **Issue 4:** Switched to `SystemClock.elapsedRealtime()` for interval timing (immune to clock changes)
- **Issue 5:** Added error handling and accurate feedback for clipboard operations
- **Rate-Limit Detection** - Only treats HTTP 403 as rate-limited when `X-RateLimit-Remaining: 0` header present
- **Version Comparison** - Strips SemVer build metadata (`+build`) before parsing
- **Lifecycle Awareness** - Settings events now collected with `repeatOnLifecycle` to prevent off-screen toasts
- **ProGuard Rules** - Removed duplicate Firebase Crashlytics attribute rules
- **Build-Logic** - Added package declaration and defensive checks for `ApplicationExtension` availability
- **Tech Signature Formatting** - Consistent newline formatting between placeholder and auto-append paths

### Technical

- 20 comprehensive unit tests for `VersionComparator` (including build metadata handling)
- 4 new tests for settings rate limiting
- Navigation uses `NavController` for automatic back navigation handling
- Convention plugins in `build-logic/` for shared Gradle configuration

## [2.1.0] - 2026-01-30

### Added

- Version bump script (`scripts/bump-version.sh`) for one-command releases
- `version.properties` as single source of truth for app versioning
- `.gitattributes` to enforce LF line endings for scripts

### Changed

- App version is now read dynamically from `version.properties` instead of hardcoded in `build.gradle.kts`
- GitHub Actions release workflow now extracts real changelog content into the release body

### Technical

- ViewModel unit tests with test infrastructure
- Updated dependencies for coroutinesTest, turbine, and mockk
- Improved state collection with `collectAsStateWithLifecycle`
- Cleaned up ProGuard rules and error handling in import/export screens

## [1.0.0] - 2026-01-25

### Added

- Initial release of Q Welcome
- Customer intake form with validation
- SMS, Share, and Copy message options
- WiFi QR code generation
- Cyberpunk-themed UI with dark/light mode
- Custom message templates
- Template import/export functionality
- Tech profile signature support
- Auto-clear security feature (10-minute timeout)
- Rate limiting to prevent accidental double-sends
- Complete customer intake workflow
- Template management system
- Import/Export with JSON schema v1

### Technical

- MVVM architecture with Jetpack Compose
- StateFlow for reactive state management
- DataStore for local persistence
- ProGuard rules for release builds
