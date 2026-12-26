# Architecture

Hello by QKing (called Q Welcome up to version 2.7.3) is an Android application for fiber technicians to prepare and send Wi-Fi welcome messages. It uses Kotlin, Jetpack Compose, Material 3, Proto DataStore, and Navigation Compose. The application has two Gradle modules:

- `:app` contains Android UI, ViewModels, data access, navigation, and Android integrations.
- `:proto` owns the `UserPreferences` schema and generated Proto types.

## Dependency Lifetimes

`QWelcomeApplication` owns the process-lifetime `AppContainer`. The container holds only dependencies built with the application context, so it cannot retain an Activity.

```mermaid
flowchart TD
    Application[QWelcomeApplication] --> Container[AppContainer]
    Container --> Store[SettingsStore]
    Container --> Resources[AndroidResourceProvider]
    Container --> Updater[GitHubAppUpdater]
    Container --> ImportExport[ImportExportRepository]
    Container --> Packages[PackageManager]

    Activity[MainActivity] --> ActivityFactory[AppViewModelProvider]
    Container -. supplies dependencies .-> ActivityFactory
    ActivityFactory --> ActivityViewModels[Activity-scoped shared ViewModels]

    NavGraph[AppNavGraph] --> DestinationFactory[AppViewModelProvider]
    Container -. supplies dependencies .-> DestinationFactory
    DestinationFactory --> DestinationViewModels[Destination-scoped feature ViewModels]
```

`AppViewModelProvider` is a stateless adapter from `AppContainer` to Android's `ViewModelProvider.Factory` API. `MainActivity` creates it and uses it to create these Activity-scoped ViewModels:

- `CustomerIntakeViewModel`
- `SettingsViewModel`
- `TemplateSelectionViewModel`

`CustomerIntakeViewModel` keeps the form in its `SavedStateHandle` through `SavedIntakeForm`, so it comes back when Android closed the app in the background. Android holds that copy in its own memory; nothing is written to the app's files. These rules protect the customer:

- The form is always saved together with the time of the last activity (`recordUserActivity`). The 10-minute limit is checked when the ViewModel or the screen is created, at every start and resume, and by a timer while the app is in view, also beside another app in split screen. While the QR code is open the limit is 30 minutes, because a customer may still be scanning; closing it starts the normal 10 minutes. The timer only runs for customer details; Wi-Fi options left on an empty form are reset when the app is opened again after the limit.
- Android can stop the timer in the background, and no timer runs while the app is closed. Details past the limit are then removed when the app is opened again, before the form is drawn.
- New customer and the limit give the form new text fields (`formNumber`). A text field remembers what was typed in it, and Ctrl+Z would bring the previous customer back.
- The cursor moves on by itself after a paste (`fieldToFillAfter`), never while somebody types. A paste is recognized by what the keyboard hands over: the whole text at once, and not still being composed like a swiped word. The clipboard is not read. With a screen reader on, nothing moves.
- Saved values are overwritten, never removed. After a rotation AndroidX still holds the copy it saved before, and saves that copy again if the handle is empty. `CustomerIntakeSavedStateTest` covers this.

`AppNavGraph` creates its own factory for destination-scoped ViewModels:

- `TemplateEditorViewModel` receives the navigation back-stack entry's `SavedStateHandle` to restore the selected template or `NEW_TEMPLATE_ID` creation sentinel.
- What the editor has just stored reaches the library through the `savedStateHandle` of its back-stack entry (`SavedTemplate`). The library names it and offers "Use now".
- Templates may carry tags from older versions. No screen shows them. Saving a template and a full backup keep them; sharing leaves them out.
- `TemplateListViewModel` keeps library state while the editor is above its back-stack entry. After the library is popped or the process is recreated, persisted templates reload from `SettingsStore` while transient search and tag filters start fresh.
- `AddTemplatesViewModel` has no `SavedStateHandle`, because AndroidX would fill it from the request of another app. After process loss its page closes instead of reading the clipboard again.
- `ImportViewModel` and `ExportViewModel` intentionally start fresh when their routes are reopened or recreated after process loss, so staged import data, export results, selections, and pending file actions do not outlive their destination.
- Import and Export picker effects replay only until their route handles them. The route clears each replayed effect in `finally`, preventing lifecycle STOP/START transitions from launching the same external picker twice.

Use `applicationContext` for process-scoped dependencies and callback work that can outlive its callback. `MainActivity` retains its Activity context for UI operations.

## UI, State, and Events

The application uses MVVM and explicit Route/Screen boundaries:

```mermaid
flowchart LR
    Screen[Stateless Screen] -->|callback| Route[Route composable]
    Route -->|user action| ViewModel
    ViewModel -->|StateFlow UI state| Route
    Route -->|state and callbacks| Screen
    ViewModel -->|SharedFlow one-shot effect| Route
    Route -->|navigation, snackbar, intent| Android[Android or Navigation API]
```

- Screens render plain UI state and callbacks. They do not obtain ViewModels themselves.
- Routes obtain shared Activity-scoped ViewModels through `CompositionLocal`s or receive destination-scoped ViewModels directly from `AppNavGraph`, then collect state with `collectAsStateWithLifecycle()` and handle one-shot effects.
- `MainActivity` provides the shared `CustomerIntakeViewModel`, `SettingsViewModel`, `TemplateSelectionViewModel`, and `Navigator` through `CompositionLocalProvider`.
- `TemplateListRoute`, `TemplateEditorRoute`, `ImportRoute`, and `ExportRoute` receive destination-scoped ViewModels directly from the navigation graph.
- Persistent UI state belongs in a `StateFlow`. Transient actions such as snackbars and external intents use feature-specific `SharedFlow` effects.

Navigation routes are type-safe Kotlin serialization types in `navigation/Routes.kt`. `Routes.TemplateEditor(templateId)` carries editor identity in the route, rather than storing it in the template-list state.

## Persistence and Import/Export

`SettingsStore` is the single wrapper around the `user_preferences.pb` Proto DataStore document. The schema in `proto/src/main/proto/user_preferences.proto` contains privacy settings, technician profile, user templates, active-template selection, and template recency data.

`StartupCoordinator` gates feature ViewModels until the first persistence read succeeds. If it fails, a recovery screen offers to try again. Only when the content of the file is damaged (`CorruptionException`), it also offers, with a confirmation, to start with default settings: the damaged file stays beside the new one as `user_preferences.damaged.pb`, and screen capture protection is on. `UserPreferencesSerializer` reads all bytes before it parses them, so a failed read of a healthy file never counts as damage.

Template rules are enforced at the data boundary:

- The built-in template has the stable ID `default` and cannot be edited or deleted as a user template.
- New-template navigation uses the UI-only sentinel `__new__`.
- `TemplateStructureValidation` rejects blank and reserved IDs, duplicate IDs within a batch, and blank names/content before import or persistence.
- `TemplateProblems.of(content)` is the one check for missing details, slips such as `{{ pasword }}`, customer details inside a web link, and the title of a shared template inside a message. It runs in the editor, on the cards, when a template is chosen or shared, on import, and before Text and Share. Undo and a restored backup keep a template with a slip in use, so the check before sending must stay.

`ImportExportRepository` coordinates JSON export, validation, conflict resolution, and persistence through focused services on an injectable computation dispatcher. Full backups may contain zero custom templates, and import confirmation displays compatibility and content warnings. Full-backup imports call `SettingsStore.restoreFullBackup()`, which writes templates, technician profile, and active-template selection in one `DataStore.updateData` transaction.

### Shared templates

A template leaves as text (`TemplateText`) or as a template pack file. **The text format is a promise:** such messages stay in chats for years, so never change its first or last line, and keep an entry "Paste a template" in something called "Template" on the form.

Everything that comes in goes through `SharedTemplateReader` (cleans the text, makes new IDs for foreign ones, refuses more than 1 MB, 200 templates or 10,000 characters in one) and `planSharedTemplates` (new, changed or already there). The review page and `SettingsStore.addSharedTemplates()` use the same plan, so the page shows what is written. Nothing is replaced unless it was chosen, and only templates come in: never a profile or the message in use.

There are four ways in, all with `AddTemplatesScreen`: Paste a template and Open a template file (`AddTemplatesRoute`), Import in Settings, and a tap on a `.json` file in another app (`OpenTemplateFileActivity`). That activity is exported, so it uses nothing of the request but a `content:` address and has its own task, which keeps the form untouched. The clipboard is read once, after a tap. Shared files lie in `cache/shared_files`; those older than 24 hours go at the next start or share.

`CustomerMessageValidator` separates message-required fields from live WiFi credential errors. Each message action captures one form snapshot for validation, generation, and the SMS recipient. QR eligibility always evaluates the shared WiFi validators rather than trusting displayed errors.

`QrCodeImageService` owns bitmap lifetimes, gallery output, and immutable shared QR files. QR cache entries expire after 24 hours rather than being overwritten or deleted on every startup. The updater stores pending download metadata atomically outside Android backup, re-verifies restored downloads, and retains the verified APK when the installer is cancelled.

The existing JUnit4, MockK, coroutine, and Compose instrumentation stack is retained. GitLab runs the screen tests of `sharedTest` with Robolectric. It compiles the device tests but does not run them, see [Device Tests](TROUBLESHOOTING.md#device-tests). Debug and smoke builds use their own application IDs, so they install beside the release app. A debug-signed `smoke` build type inherits release R8/resource shrinking; `-PtestBuildType=smoke` selects its instrumentation target. Smoke tests exercise typed routes and real Proto/JSON backup restoration; QR tests decode actual generated PNGs using a test-only decoder.

## Adding a Feature

1. Put persistence and business rules in `data/` or a focused collaborator, not in a composable.
2. Create a feature ViewModel with explicit `StateFlow` UI state and feature-specific one-shot effects where needed.
3. Add a Route composable to collect the ViewModel state and a stateless Screen composable to render it.
4. Add a serializable route in `navigation/Routes.kt` and wire it in `AppNavGraph` when the feature needs a destination.
5. Add process-scoped dependencies to `AppContainer` only when they are application-context-safe and shared. Keep `AppViewModelProvider` stateless.
6. Add or update unit tests for data and ViewModel behavior, then Compose tests for stable screen interactions.
7. Run the focused Gradle task first, then the local verification gate documented in [the roadmap](MAINTAINABILITY_SCALABILITY_ROADMAP.md).

## Useful Entry Points

- [QWelcomeApplication](../app/src/main/java/com/kingpaging/qwelcome/QWelcomeApplication.kt) initializes process-wide behavior.
- [AppContainer](../app/src/main/java/com/kingpaging/qwelcome/di/AppContainer.kt) defines process dependencies.
- [MainActivity](../app/src/main/java/com/kingpaging/qwelcome/MainActivity.kt) owns the shared Activity-scoped ViewModels and CompositionLocals.
- [AppNavGraph](../app/src/main/java/com/kingpaging/qwelcome/navigation/AppNavGraph.kt) owns navigation and destination-scoped feature ViewModels.
- [SettingsStore](../app/src/main/java/com/kingpaging/qwelcome/data/SettingsStore.kt) owns persistence operations.
