# AGENTS.md

QuranHub Android app: a Quran reader (Hafs & Warsh mushaf, audio recitations, tafsir/translation downloads). Package `app.quranhub`.

> **Note:** This file is symlinked to `CLAUDE.md` so that Claude Code picks it up. Whenever this file is edited, keep `CLAUDE.md` in sync — i.e. always symlink `CLAUDE.md` → `AGENTS.md` (see `.github` workflow for symlink enforcement or the commit hook). When renaming or moving, update the symlink: `ln -sf AGENTS.md CLAUDE.md`.
>
> **Any `AGENTS.md` in this repo must also have a `CLAUDE.md` symlink alongside it** (e.g. `app/src/main/java/app/quranhub/feature/mushaf/AGENTS.md` → `CLAUDE.md`) so Claude Code picks up nested intent-layer docs too.

## Git workflow

**Never commit directly to `master`.** `master` is branch-protected. Always create a new branch off `master` (e.g. `<area>/<short-description>`), commit changes there, push it, and open a PR targeting `master` (PRs must pass the required `build`, `unit-and-snapshot-tests` and `instrumented-tests-compile` status checks before merge).

## Package layout (packaging by feature)

Single source tree under `app/src/main/java/app/quranhub/`:

- `feature/` — one package per feature, depending on `core/` only (never on each other; `feature/main` wires them together):
  - `feature/mushaf` — Quran page reader and its side screens, with the translation and tafsir library, one package per screen (see its `AGENTS.md`).
  - `feature/downloads` — the downloads manager: page images and recitation audio.
  - `feature/settings` — app settings.
  - `feature/onboarding` — first-run wizard.
  - `feature/main` — app shell/host: the single `MainActivity`, the Navigation 3 host + drawer, and `MainViewModel` (back stack, launch destination). It is the only package allowed to reference other features (it maps destination keys to their screens).
- `core/` — shared code, must never import from `feature/`:
  - `core/data` — Room DBs/DAOs/entities, prefs, repositories, WorkManager downloads (`download/`), recitation audio files (`audio/`), usage analytics (`analytics/`), messaging service, shared Quran metadata models.
  - `core/common` — app-wide utils and the typed flow holder (`flowholder/`: audio playback state). It imports nothing from `core/data` or `core/ui`.
  - `core/ui` — shared Compose dialogs (`dialogs/`: options list, reciter/audio-amount pickers with their ViewModels in `viewmodel/`, delete confirmation, `ScreenFractionDialog` sizing), the search field (`widget/`), the theme (`theme/`) and `util/appViewModel`.
- Single Activity on Navigation 3: `MainViewModel` owns the back stack (Parcelable `Destination` keys in `SavedStateHandle`), `MainNavHost` shows it in a `NavDisplay` inside a Material3 `ModalNavigationDrawer`, and each feature exposes an `XxxDestination` composable taking navigation lambdas. No Fragments, no other Activities. `res/` stays flat (Android constraint).

## Intent Layer

**Before modifying code in a subdirectory, read its AGENTS.md first** to understand local patterns and invariants.

- **Mushaf UI**: `app/src/main/java/app/quranhub/feature/mushaf/AGENTS.md` — Quran page reader, navigation indexes, search, tafsir, bookmarks/notes, per-aya audio. Largest and most complex UI area (~99k tokens).
- **Other features** (`feature/downloads`, `feature/settings`, `feature/onboarding`, `feature/main`) each carry a stub `AGENTS.md` (owner + boundaries); `core/` is documented in the Package layout section above, not per-package.

### Measurements

| Directory | Tokens | Needs node? |
|-----------|--------|-------------|
| `feature/` (total) | ~136k | covered by `feature/mushaf` child node |
| `feature/mushaf` | ~99k | YES (child node above) |
| `feature/downloads` | ~17.6k | NO |
| `core/data` (local+download+repository) | ~19k | NO — see Room gotchas below |
| `feature/settings`, `feature/main`, `feature/onboarding`, `core/common`, `core/ui` | <6k each | NO |

### Global Invariants

- All UI is Compose; there are no XML layouts, Fragments or ViewBinding, and none may be added. No DI framework.
- **Thin Android shells (hard rule):** The Activity, Services, BroadcastReceivers and composables stay thin — they wire inputs and render state. All logic lives in plain Kotlin classes without Android framework types, tested on the plain JVM. Robolectric is not used: if a test seems to need it, the code under test has an Android dependency that belongs behind an interface.
- Presentation layer is MVVM: every screen's state lives in a ViewModel exposed as StateFlow, one-time events through Channels; coroutines + Flows are the only async idiom (RxJava, EventBus, and MVP presenters/view-interfaces are fully removed — do not reintroduce them).
- `MushafDatabase` ships as an asset: its `@Database(version)` and the asset's `PRAGMA user_version` must always be equal. `TranslationDatabase` opens downloaded files and stays at version 2.
- `UserDatabase` schema is exported to committed `app/schemas/` — bump version + export schema on any change.
- App locale is applied in three places in `QuranhubApplication` — keep all three in sync. Its `getResources()` follows the current app language, so read ViewModel texts from the application, not from its base context.

## Toolchain & commands

- Java 21 source/target compatibility (CI runs Temurin JDK 25), Gradle 9.9.4 wrapper, AGP 9.5.3, Kotlin 2.5.0, KSP 2.3.16. compileSdk 37.1 / targetSdk 37 / minSdk 24. Versions live in `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`; check them there if this line looks stale.
- Verify changes with `./gradlew build verifyPaparazziDebug assembleDebugAndroidTest` — CI covers the same tasks (GitHub Actions `android.yml`, master push/PR only) in three parallel jobs: `build` runs `assemble lint`, `unit-and-snapshot-tests` runs `test verifyPaparazziDebug`, `instrumented-tests-compile` runs `assembleDebugAndroidTest`. Lint errors fail the build; warnings don't. The configuration cache, build cache and parallel builds are on in `gradle.properties`.
- Local unit tests live in `app/src/test` and run with `./gradlew testDebugUnitTest` (also part of `./gradlew build`). The suite is being built up area by area (tracking issue #379). Instrumented tests live in `app/src/androidTest`; CI compiles them but doesn't run them. See **Testing** below.

## Modules

- `:app` — the entire application (single source tree under `app/src/main/java/app/quranhub/`).

## Architecture notes (not obvious from filenames)

- All UI is Compose; `res/` keeps only resources (values, drawables, fonts, `xml/` configs). ViewBinding and DataBinding are off. Kotlin-only sources.
- No Views remain. `BaseActivity` is a `ComponentActivity`, and the window theme `AppTheme` (`res/values/styles.xml`) has the platform parent `android:Theme.Material.Light.NoActionBar`; it only sets the window background, status bar and font. The launcher starts on `SplashTheme` (`androidx.core:core-splashscreen`), which `installSplashScreen()` replaces with `AppTheme`. Drawables must use `@color/…`, not `?colorPrimary`: the platform theme doesn't define the AppCompat attributes, and an unresolved one draws nothing. `appcompat` is not a dependency of the app, but firebase-perf pulls it in (and Coil pulls `appcompat-resources`), so a leftover `androidx.appcompat` import still compiles: don't add one. The notification-permission snackbar is a Compose `SnackbarHost` in `MainNavHost`, fired by `MainViewModel.notificationPermissionDenied`.
- Compose screens: a stateless `XxxScreen(state, onEvent…)` composable plus a thin `XxxRoute(viewModel, …)` that collects the ViewModel's `StateFlow` with `collectAsStateWithLifecycle` and handles one-time Channel events in a `LaunchedEffect` (see `feature/settings/SettingsScreen.kt`). Each screen's `XxxDestination` builds its ViewModels (`core/ui/util/appViewModel`, scoped to the Nav3 entry) and calls the route; dialogs are composables sized by `ScreenFractionDialog` and opened from screen state (`core/ui/dialogs`).
- Text fields: the field owns its text (`TextFieldState`) and reports each change (`rememberObservedTextFieldState` in `core/ui/widget/SearchField.kt`). Writing the text back from the ViewModel loses characters while someone types; to replace it, give the field a new `key`, which has to survive process death like the text does.
- Accessibility: a button gets a `role`, an icon-only one a `contentDescription` that names its row when it sits in a list, and an option or tab uses `selectable` (a switch `toggleable`), so TalkBack says its state.
- Compose theme: `core/ui/theme/QuranhubTheme.kt` — hand-written Material3 light scheme from the XML colours and the `main_font` (Droid Kufi) typography, light only. Use plain dp/sp; there are no dimension resources.
- No DI framework; wiring is manual (ViewModels via `viewModelScope` + factory DSL). Cross-component communication uses explicit, typed flows (`core/common/flowholder/AudioPlaybackStateHolder`, `QuranAudioDownloads.finished`) — not events or implicit channels. Async uses coroutines + Flows only.
- Downloads (`core/data/download`): WorkManager runs them, OkHttp fetches the files. `QuranAudioDownloadQueue` runs one audio download at a time; `QuranAudioDownloader` (plain, JVM-tested) skips what is there and adds a row per file. `retryDownload` decides when to give up, and the worker then leaves a "Download failed" notification. Its worker must never return a failure: that would cancel the downloads queued behind it. `TranslationDownloadJobs` runs one job per book and stores the book once its file is complete.
- `feature/` is feature-organized (`main` shell, `mushaf`, `settings`, `downloads`, `onboarding`); `core/data` splits into `local` (Room), `repository` (Firestore), `download` (WorkManager), `audio` (recitation audio files), `service` (FCM).
- Debug builds turn on `StrictMode` in `QuranhubApplication`, which logs disk access on the main thread and leaked resources (logcat tag `StrictMode`). Network access there still crashes, as in release builds.
- Entry point `QuranhubApplication` (also Coil's `SingletonImageLoader.Factory`; `core/common/image/GlideCacheFetcher` serves images from the old Glide disk cache, no Glide dependency) re-applies the app locale in **three** places (`attachBaseContext`, `onCreate`, `onConfigurationChanged`) via `initAppLanguage` (`core/data/local/prefs`) — keep all three in sync if touching locale logic. `getResources()` calls it too, from whichever thread first reads a text after a language change.
- Push messages (`core/data/service`): Firebase shows notification messages itself while the app is in the background, on the channel `QuranhubApplication` creates at start. `FcmService` shows the rest, including data-only messages with a `title` or a `body`. Each device follows the topic `language_<app language>` (`updateLanguageTopic`), and saves every topic until it has left it, since a request can fail or run in a later process. It subscribes again in `onRegistered`, because a new installation id has no topics.
- Firestore answers from its cache when there is no connection, so an empty answer isn't an error: `RecitationsRepository` throws on an empty one from the cache, and `TranslationsViewModel` reports any empty one, since every language has books.
- Usage analytics (`core/data/analytics`): screens and ViewModels log a typed `AnalyticsEvent` through the `Analytics` interface. No event may carry what someone reads, searches or writes, not even a page or aya number, because that reveals religious practice. `AnalyticsSettings` follows the preferences, so the Settings switch and the user properties (recitation, app and translation language) need no call from the screen that changes them. The manifest leaves collection off until it runs, and removes the ad ID permissions that the SDK adds. Debug builds collect nothing unless built with `-Panalytics`. A new `Destination` needs a `Screen` name.
- Firebase: `app/google-services.json` is committed. Crashlytics is toggled via the `enableCrashlytics` manifest placeholder (true in release, false in debug), not by build-type-specific code. Likewise, Firebase Performance's logcat output (`firebase_performance_logcat_enabled`) is driven by the `enablePerfLogcat` placeholder (true in debug, false in release) so release builds don't log from the main thread.

## Testing

JVM unit tests in `app/src/test` (CI runs them in its `unit-and-snapshot-tests` job), plus instrumented tests in `app/src/androidTest` that run only locally (see Instrumented tests below). Test dependencies: JUnit 4, `kotlinx-coroutines-test`, Turbine, MockK, and `room-testing` + `sqlite-bundled-jvm` for the Room tests only (see Room testing below). Production code logs through Timber, never `android.util.Log` (see Snapshot tests); only debug builds plant a tree, so logging is a no-op in tests.

### Conventions

- **Naming:** backtick sentences describing the behavior, e.g. ``fun `normalize snaps drifted value below one back to one`()`` (see `QuranPageZoomTest`). One class per production class, in the same package as it.
- **One behavior per test.** Arrange / act / assert; no logic (loops, `if`) in assertions.
- **Coroutines and Flows:** use `runTest` and Turbine (`flow.test { awaitItem() … }`) for `StateFlow`/`Flow`/`Channel`. Never `Thread.sleep`, `delay` on the real clock, or `runBlocking` in new tests; use the test scheduler (`advanceUntilIdle()`, `runCurrent()`).
- **Fakes over mocks** for interactors and repositories (they are interfaces): write a small in-memory fake and assert on resulting state. Use MockK only for what can't be faked cheaply (`Application`, framework classes) or to verify an interaction that is itself the behavior.
- **Not worth testing:** trivial getters/setters and data-class plumbing, Android framework wiring (the Activity, Services, `onCreate` lifecycles), composable wiring, third-party library behavior. Extract logic out of those into plain classes and test that instead.
- **Characterize bugs before fixing:** when a test exposes a real bug, pin current behavior in a test whose name starts with `KNOWN ISSUE` (e.g. ``fun `KNOWN ISSUE superseded load emits a spurious failure`()``) and fix the bug in a separate PR, which flips the test to the correct behavior. (Alternatively `@Ignore("#issue")` the desired behavior.)
- **Mutation-check new tests:** after writing tests for a piece of logic, temporarily break the production code (flip a condition, drop a branch) and confirm at least one test fails; then revert. A test that still passes proves nothing.

### Snapshot tests (Paparazzi)

- Compose screens and dialogs get Paparazzi snapshot tests, using `snapshotPaparazzi()`, `snapshotPaparazzi(ArabicRtl)` or `snapshotPaparazzi(Landscape)` from `testutil/SnapshotTest.kt` (pinned to render at SDK 36 through Paparazzi's environment, since AGP rejects `testOptions.targetSdk` on app modules). Snapshot the stateless `XxxScreen`/content composable, not the route, with that file's `paparazzi.screen { … }` or `paparazzi.dialog { … }`, which add the theme.
- Snapshot and unit tests share one test JVM. Paparazzi's layoutlib puts a real `android.jar` on the test classpath whose natives are bound only once a Paparazzi rule starts, so any `android.util.Log` call in code under unit test throws `UnsatisfiedLinkError` unless a snapshot test ran first: log through `timber.log.Timber` instead. `app/src/test/java/android/app/Instrumentation.java` shadows the one framework class a test mocks (`UserDatabaseMigrationTest`'s `MigrationTestHelper` needs it; it has only `getContext`/`getTargetContext`). If a unit test hits `UnsatisfiedLinkError` from another framework class, keep that class out of the test rather than adding more shadows.
- Goldens live in `app/src/test/snapshots/` and are tracked with Git LFS (`.gitattributes`). Record them locally with `./gradlew recordPaparazziDebug` and commit them with the change; `android.yml` only verifies. macOS and Linux renders differ by at most one colour level on some edge pixels, within Paparazzi's tolerance, so recording rewrites PNGs whose screen did not change: commit only the goldens of screens you changed or added. JDK 21 and JDK 25 (CI) write `%d` with different digits in Arabic, so keep such numbers out of Arabic snapshots.
- On a PR from a branch of this repo, someone with write access can instead comment `/rerecord-snapshots`: `rerecord-snapshots.yml` runs `recordPaparazziDebug` on Linux and commits every golden whose file changed, plus new ones. That includes goldens last recorded on macOS whose screen did not change. It never deletes goldens of removed tests. GitHub holds the checks on that commit until someone presses **Approve workflows to run** in the PR's merge box.
- CI (`android.yml`) runs `./gradlew test verifyPaparazziDebug` in its `unit-and-snapshot-tests` job; plain `testDebugUnitTest` runs snapshot tests without comparing them.

### Helpers (`app/src/test/java/app/quranhub/testutil/`)

- `MainDispatcherRule` — JUnit rule that sets `Dispatchers.Main` to a test dispatcher (default `UnconfinedTestDispatcher`; pass `StandardTestDispatcher()` to control scheduling) and resets it afterwards. Required for anything using `viewModelScope`. Add `@get:Rule val mainDispatcherRule = MainDispatcherRule()`; use `runTest(mainDispatcherRule.dispatcher)` when the test should share its scheduler.
- `fakeApplication(strings, stringArrays)` — relaxed MockK `Application` whose `getString(id)` / `getString(id, args)` / `resources.getStringArray(id)` return the supplied values, or a deterministic `"string_<id>"` / empty array. Use for ViewModels that take `Application` and read resources.
- `InMemoryPreferencesApplication` — real `Application` subclass whose `getSharedPreferences` is backed by in-memory `SharedPreferences`. Use it as the `Context`/`Application` for `AppPreferencesManager`, `SharedPrefsUtils` and anything reading prefs through a context. `preferences("mushaf_prefs")` exposes the raw store for assertions.

- `FakeBookmarkDao` / `FakeNoteDao` / `FakeAyaDao` / `FakeHizbQuarterDao` (`FakeDaos.kt`) — in-memory DAOs for interactor tests; build new fakes with `unsupported<Dao>()` delegation so unfaked methods throw.

- `FakeAnalytics` — records the events, screens and user properties it is given. Pass it to every ViewModel that takes an `Analytics`: the default needs Firebase, which the JVM doesn't have.

- `InMemoryUserDatabaseRule` / `aya(...)` (`RoomTestSupport.kt`) — Room DAO tests on the bundled SQLite driver; see Room testing below.

### Instrumented tests (`app/src/androidTest`)

- Run with `./gradlew connectedDebugAndroidTest` on any attached device or emulator (`ANDROID_SERIAL=<serial>` when several are attached). CI only compiles them (`assembleDebugAndroidTest`).
- Debug builds are `app.quranhub.debug` (`applicationIdSuffix`), so tests never touch an installed release `app.quranhub`. The device shows them as "Quran Debug". Its Firebase client is in `app/google-services.json`. Anything keyed on the package name (provider authorities) must use `${applicationId}`.
- `QuranhubTestRunner` swaps in `TestQuranhubApplication`, whose Coil `FakeImageLoaderEngine` returns a blank page for every image, so the reader works offline. `QuranhubApplication` is `open` only for this.
- AndroidX Test Orchestrator with `clearPackageData` wipes app data before every test. Seed state with `SeedRule` placed outside the compose rule (`RuleChain.outerRule(SeedRule { … }).around(composeRule)`) so it runs before `MainActivity` starts; `testutil/Seeds.kt` holds the shared seeds (`onboarded` skips onboarding and the coach marks and grants notifications).
- Compose UI Test (`createAndroidComposeRule<MainActivity>` from `junit4.v2`) for app UI; with it a tap runs only at the next wait, so wait for its result before touching the activity directly. UiAutomator only for system UI. No Espresso, no `Thread.sleep`: wait with `waitUntil…` (5 s timeout).
- Find UI elements by text, content description or state description, as TalkBack would. Check which screen is on top with `assertScreen("Settings")`, which matches the test tag `MainNavHost` puts on each back stack entry (its destination's class name). The reader pager's `stateDescription` is the localized "Page N" (`ReaderRobot.assertPage`). Robots live in the package of the screen they drive (`feature/mushaf/reader/ReaderRobot`, `feature/main/DrawerRobot`).
- Test method names use snake_case: backtick names with spaces don't compile for Android below API 30.
- Seed bookmarks, notes and downloaded aya audio (silence) with `testutil/UserData.kt` (DAO calls in `runBlocking`, fine on the instrumentation thread) and read the result back from the database. What the UI draws without semantics (the aya highlight) is checked by counting pixels in `captureToImage()` (`testutil/Pixels.kt`); the fake page is `0xFFFFFFF0`.
- Process death: clear the activity's `viewModelStore` and then `scenario.recreate()` (`ProcessDeathTest`). A plain `recreate()` keeps the ViewModels and proves nothing about saved state. Never change device-wide settings such as "Don't keep activities" from a test.
- Rotate with `activity.requestedOrientation`; the reader's seek bar exists only in portrait, so wait on it to know the new layout is up.

### ViewModel seam convention

ViewModels construct their dependencies internally (`private val interactor = XInteractorImp(application)`), which makes them untestable. When adding tests for a ViewModel, expose the dependency as a constructor parameter **with a default**, so existing `by viewModels()` / factory call sites keep compiling and tests can pass a fake:

```kotlin
class XViewModel @JvmOverloads constructor(
    application: Application,
    private val interactor: XInteractor = XInteractorImp(application),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AndroidViewModel(application) { … }
```

- **Always add `@JvmOverloads`.** Plain Kotlin default parameters only generate the full-arity constructor, so reflection-based lookups such as `ViewModelProvider(this)[X::class.java]` (which look for an `(Application)` constructor) fail at runtime with "Cannot create an instance". Put the new collaborators last so the generated overloads keep the original signature.
- A `SavedStateHandle` parameter gets **no** default and comes before the collaborators that have one: with a default, a factory that forgets `createSavedStateHandle()` compiles and silently loses the state on process death.
- Depend on the interface (extract one if only an `*Imp` class exists), not the implementation.
- Where `withContext(Dispatchers.IO/Default)` is hardcoded, inject the `CoroutineDispatcher` the same way and pass `StandardTestDispatcher(testScheduler)` / `UnconfinedTestDispatcher` from the test.
- Singletons used as state (e.g. `AudioPlaybackStateHolder`) must expose a `@VisibleForTesting reset()` and be reset in `@Before`.
- Keep the refactor behavior-preserving and in the same PR as the tests that need it, but put the production seam in its own commit **before** the commit that adds the tests, so reviewers can check it in isolation. Don't change unrelated call sites.

## Room gotchas

- `UserDatabase` is a normal Room DB with its schema exported to committed `app/schemas/` (currently v6). Bump `@Database(version)` and export a new schema on any change.
- `UserDatabase.SeedCallback` adds the bookmark types and recitations on every open. Only versions 1 and 2 may be wiped, so a new version without a migration crashes instead of deleting the user's bookmarks.
- Cloud backup covers `user.db`, the app's preferences and the voice recordings (`res/xml/data_extraction_rules.xml`, and `backup_rules.xml` for Android 11 and earlier; keep both lists the same). Downloads are left out because Android skips a backup above 25 MB, so `UserDataBackupAgent` removes their rows after a restore.
- `MushafDatabase` is copied by Room from `app/src/main/assets/databases/mushaf_metadata.db` (`createFromAsset`). To change its data or schema, edit the asset with `sqlite3`, then raise `@Database(version)` and the asset's `PRAGMA user_version` to the same number. Room then replaces the copy on every device; if the numbers differ, it opens an empty database instead. `MushafDatabaseTest` fails when the version or the tables don't match.
- `TranslationDatabase` opens the translation files the user downloaded. Files on users' devices are already marked as version 2 by Room, so its version must **stay at 2**.

### Room testing

Room tests run on the plain JVM against the bundled SQLite driver (`androidx.sqlite:sqlite-bundled-jvm`, whose jar ships the desktop native libraries; the Android `sqlite-bundled` variant can't load its JNI library on the JVM). The context is a MockK `fakeApplication()`.

- **DAOs:** use `InMemoryUserDatabaseRule` (empty in-memory `UserDatabase` on `BundledSQLiteDriver`, main-thread queries allowed because the JVM's null main-looper stub would break Room's check). It does not run the production seed callback; call its `insertRecitations()` when a row needs a recitation.
- **Exceptions:** constraint and other SQLite failures surface as `androidx.sqlite.SQLiteException`, which on Android is a typealias for the `android.database.SQLException` stub, so the message is always null; assert the type only.
- **Migrations:** `UserDatabaseMigrationTest` uses the driver-based `MigrationTestHelper(instrumentation, file, BundledSQLiteDriver(), UserDatabase::class, autoMigrationSpecs = …)` with a mocked `Instrumentation` whose context opens `app/schemas/<db>/<version>.json` straight from the filesystem (Gradle runs unit tests from the `app/` directory) and a real temp file. New exported schemas are picked up automatically. Raw SQL goes through `SQLiteConnection` (`execSQL`, `prepare(…).use { it.step() }`).

## Conventions

- Code style follows Ribot's Android guidelines (see README); versioning is SemVer.
- Release builds are minified and resource-shrunk by R8 with the rules in `app/proguard-rules.pro`. Classes that Firestore fills by reflection (`core.data.model`) must stay kept there.
- A new text needs a translation in all six `values-*` folders, or `translatable="false"`: lint fails on a missing one.
- App release version lives in `app/build.gradle.kts` (`versionCode`/`versionName`), not in a catalog.

## Agent skills

### Issue tracker

Issues are tracked in GitHub Issues on QuranHub/quranhub-android (via the `gh` CLI). See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role triage vocabulary (labels equal their names). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: root `CONTEXT.md` + `docs/adr/`. See `docs/agents/domain.md`.
