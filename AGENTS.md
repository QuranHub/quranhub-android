# AGENTS.md

QuranHub Android app: a Quran reader (Hafs & Warsh mushaf, audio recitations, tafsir/translation downloads). Package `app.quranhub`.

> **Note:** This file is symlinked to `CLAUDE.md` so that Claude Code picks it up. Whenever this file is edited, keep `CLAUDE.md` in sync — i.e. always symlink `CLAUDE.md` → `AGENTS.md` (see `.github` workflow for symlink enforcement or the commit hook). When renaming or moving, update the symlink: `ln -sf AGENTS.md CLAUDE.md`.
>
> **Any `AGENTS.md` in this repo must also have a `CLAUDE.md` symlink alongside it** (e.g. `app/src/main/java/app/quranhub/feature/mushaf/AGENTS.md` → `CLAUDE.md`) so Claude Code picks up nested intent-layer docs too.

## Git workflow

**Never commit directly to `master`.** `master` is branch-protected. Always create a new branch off `master` (e.g. `<area>/<short-description>`), commit changes there, push it, and open a PR targeting `master` (PRs must pass the required `build` status check before merge).

## Package layout (packaging by feature)

Single source tree under `app/src/main/java/app/quranhub/`:

- `feature/` — one package per feature, depending on `core/` only (never on each other, except Activity-navigation edges listed below):
  - `feature/mushaf` — Quran page reader (see its `AGENTS.md`).
  - `feature/downloads` — tafsir/translation/audio download lists + manager activity.
  - `feature/settings` — app settings. Note: `view_mushaf_*` layouts belong here, not to mushaf.
  - `feature/onboarding` — first-run wizard.
  - `feature/main` — app shell/host: `MainActivity` navigation hub + drawer. It is the only package allowed to reference other features (it hosts their fragments and routes navigation).
- `core/` — shared code, must never import from `feature/`:
  - `core/data` — Room DBs/DAOs/entities, prefs, repositories, downloaders, audio-download + messaging services, shared Quran metadata models.
  - `core/common` — app-wide utils, `base/` activities/services, typed flow holders (`flowholder/`: audio playback state, download-finished).
  - `core/ui` — shared dialogs (incl. reciter/audio-amount pickers + their ViewModels), shared widgets (`widget/SafeViewPager`, use it instead of plain `ViewPager`), shared list adapter, toolbar/search contracts, drawer helper.
- Navigation between features uses explicit Activity `Intent`s and the `feature/main` host (fragment swaps); there is no navigation graph. `res/` stays flat (Android constraint).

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
| `core/data` (local+remote+repository) | ~19k | NO — see Room gotchas below |
| `feature/settings`, `feature/main`, `feature/onboarding`, `core/common`, `core/ui` | <6k each | NO |
| `:lib:prdownloader-service` | ~5.7k | NO |

### Global Invariants

- XML Views only (ViewBinding/DataBinding) — no Jetpack Compose; no DI framework.
- Presentation layer is MVVM: every screen's state lives in a ViewModel exposed as StateFlow, one-time events through Channels; coroutines + Flows are the only async idiom (RxJava, EventBus, and MVP presenters/view-interfaces are fully removed — do not reintroduce them).
- Asset-backed DBs (`MushafDatabase`, `TranslationDatabase`) keep `@Database(version) = 2`; migrate via the `RoomAsset.databaseBuilder` version argument only.
- `UserDatabase` schema is exported to committed `app/schemas/` — bump version + export schema on any change.
- App locale is applied in three places in `QuranhubApplication` — keep all three in sync.

## Toolchain & commands

- Java 21 source/target compatibility (CI runs Temurin JDK 25), Gradle 9.9.3 wrapper, AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.14. compileSdk 37 / targetSdk 37 / minSdk 24. Versions live in `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`; check them there if this line looks stale.
- Verify changes with `./gradlew build` — this is exactly what CI runs (GitHub Actions `android.yml`, master push/PR only). `lint` has `abortOnError = false`, so lint failures don't fail the build.
- Local unit tests live in `app/src/test` and run with `./gradlew testDebugUnitTest` (also part of `./gradlew build`). The suite is being built up area by area (tracking issue #379). There are no instrumented tests, and CI doesn't run `connectedAndroidTest`. See **Testing** below.

## Modules

- `:app` — the entire application (single source tree under `app/src/main/java/app/quranhub/`).
- `:lib:prdownloader-service` — local Android library wrapping `com.github.amitshekhariitbhu:PRDownloader` (served via jitpack, declared in `settings.gradle.kts`). Used by download services.

## Architecture notes (not obvious from filenames)

- Classic XML Views only (ViewBinding + DataBinding enabled) — no Jetpack Compose. Kotlin-only sources.
- No DI framework; wiring is manual (ViewModels via `viewModelScope` + factory DSL). Cross-component communication uses explicit, typed flow holders (e.g. `core/common/flowholder/AudioPlaybackStateHolder`, `core/common/flowholder/DownloadFinishedHolder`) — not events or implicit channels. Async uses coroutines + Flows only.
- `feature/` is feature-organized (`main` shell, `mushaf`, `settings`, `downloads`, `onboarding`); `core/data` splits into `local` (Room), `remote` (api.quranhub.app REST), `repository`, `service` (FCM, audio downloader).
- Entry point `QuranhubApplication` is a `MultiDexApplication`. It re-applies the app locale in **three** places (`attachBaseContext`, `onCreate`, `onConfigurationChanged`) via `LocaleUtils.initAppLanguage` — keep all three in sync if touching locale logic.
- Firebase: `app/google-services.json` is committed. Crashlytics is toggled via the `enableCrashlytics` manifest placeholder (true in release, false in debug), not by build-type-specific code. Likewise, Firebase Performance's logcat output (`firebase_performance_logcat_enabled`) is driven by the `enablePerfLogcat` placeholder (true in debug, false in release) so release builds don't log from the main thread.

## Testing

JVM unit tests only (`app/src/test`, no emulator; CI runs `./gradlew build`). Test dependencies: JUnit 4, `kotlinx-coroutines-test`, Turbine, MockK, and Robolectric + `room-testing` for the Room tests only (see Room testing below). `unitTests.isReturnDefaultValues = true`, so `android.util.Log` and other framework stubs return defaults instead of throwing.

### Conventions

- **Naming:** backtick sentences describing the behavior, e.g. ``fun `normalize snaps drifted value below one back to one`()`` (see `QuranPageZoomTest`). One class per production class, in the same package as it.
- **One behavior per test.** Arrange / act / assert; no logic (loops, `if`) in assertions.
- **Coroutines and Flows:** use `runTest` and Turbine (`flow.test { awaitItem() … }`) for `StateFlow`/`Flow`/`Channel`. Never `Thread.sleep`, `delay` on the real clock, or `runBlocking` in new tests; use the test scheduler (`advanceUntilIdle()`, `runCurrent()`).
- **Fakes over mocks** for interactors and repositories (they are interfaces): write a small in-memory fake and assert on resulting state. Use MockK only for what can't be faked cheaply (`Application`, framework classes) or to verify an interaction that is itself the behavior.
- **Not worth testing:** trivial getters/setters and data-class plumbing, Android framework wiring (Activities, Fragments, Services, `onCreate` lifecycles), view/adapter binding code, third-party library behavior. Extract logic out of those into plain classes and test that instead.
- **Characterize bugs before fixing:** when a test exposes a real bug, pin current behavior in a test whose name starts with `KNOWN ISSUE` (e.g. ``fun `KNOWN ISSUE superseded load emits a spurious failure`()``) and fix the bug in a separate PR, which flips the test to the correct behavior. (Alternatively `@Ignore("#issue")` the desired behavior.)
- **Mutation-check new tests:** after writing tests for a piece of logic, temporarily break the production code (flip a condition, drop a branch) and confirm at least one test fails; then revert. A test that still passes proves nothing.

### Helpers (`app/src/test/java/app/quranhub/testutil/`)

- `MainDispatcherRule` — JUnit rule that sets `Dispatchers.Main` to a test dispatcher (default `UnconfinedTestDispatcher`; pass `StandardTestDispatcher()` to control scheduling) and resets it afterwards. Required for anything using `viewModelScope`. Add `@get:Rule val mainDispatcherRule = MainDispatcherRule()`; use `runTest(mainDispatcherRule.dispatcher)` when the test should share its scheduler.
- `fakeApplication(strings, stringArrays)` — relaxed MockK `Application` whose `getString(id)` / `getString(id, args)` / `resources.getStringArray(id)` return the supplied values, or a deterministic `"string_<id>"` / empty array. Use for ViewModels that take `Application` and read resources.
- `InMemoryPreferencesApplication` — real `Application` subclass whose `getSharedPreferences` is backed by in-memory `SharedPreferences`. Use it as the `Context`/`Application` for `AppPreferencesManager`, `SharedPrefsUtils` and anything reading prefs through a context; no Robolectric needed. `preferences("mushaf_prefs")` exposes the raw store for assertions.

- `FakeBookmarkDao` / `FakeNoteDao` / `FakeAyaDao` / `FakeHizbQuarterDao` (`FakeDaos.kt`) — in-memory DAOs for interactor tests; build new fakes with `unsupported<Dao>()` delegation so unfaked methods throw.

- `InMemoryUserDatabaseRule` / `DatabaseSingletonsRule` / `aya(...)` (`RoomTestSupport.kt`) — Room tests under Robolectric; see Room testing below.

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
- Depend on the interface (extract one if only an `*Imp` class exists), not the implementation.
- Where `withContext(Dispatchers.IO/Default)` is hardcoded, inject the `CoroutineDispatcher` the same way and pass `StandardTestDispatcher(testScheduler)` / `UnconfinedTestDispatcher` from the test.
- Singletons used as state (e.g. `AudioPlaybackStateHolder`) must expose a `@VisibleForTesting reset()` and be reset in `@Before`.
- Keep the refactor behavior-preserving and in the same PR as the tests that need it, but put the production seam in its own commit **before** the commit that adds the tests, so reviewers can check it in isolation. Don't change unrelated call sites.

## Room gotchas

- Three databases: `UserDatabase` (normal Room DB, schema exported to committed `app/schemas/`, currently v5 — bump `@Database(version)` and export a new schema on change) and two **asset-backed** DBs (`MushafDatabase`, `TranslationDatabase`) pre-populated via the custom `RoomAsset` helper from `app/src/main/assets/databases/`.
- For asset-backed DBs, `@Database(version)` must **stay at 2**; to migrate, bump the `version` argument passed to `RoomAsset.databaseBuilder` instead. Don't "fix" the version number.

### Room testing

Room tests are JVM tests run with `@RunWith(RobolectricTestRunner::class)` (SDK pinned to 34 in `app/src/test/resources/robolectric.properties`; Robolectric downloads that `android-all` jar from Maven on first run, so the first run needs network, later runs use the Gradle/Maven cache).

- **DAOs:** use `InMemoryUserDatabaseRule` (empty in-memory `UserDatabase`, main-thread queries allowed). It does not run the production seed callback; use `UserDatabase.getInstance(app)` for that.
- **`getInstance` / `*InteractorImp` tests:** add `DatabaseSingletonsRule` so the static `UserDatabase`/`MushafDatabase` singletons are closed and cleared between tests. Non-`suspend` DAO calls through `getInstance` refuse the main thread; wrap them in `withContext(Dispatchers.IO)`.
- **Migrations:** `MigrationTestHelper` reads `app/schemas/<db>/<version>.json` from assets. `app/build.gradle.kts` adds `app/schemas` to the `debug` source set's assets (Robolectric only sees the main variant's merged assets), so a new exported schema is picked up automatically. Pass `UserDatabase.Migration4To5Spec()`-style specs to the helper for auto-migrations with specs.
- **Mushaf asset DB:** `MushafDatabase.getInstance` copies the real 5.4 MB `mushaf_metadata.db` asset. Assert invariants (6236 ayas, 114 suras, 30 juz, 240 hizb quarters, filters agreeing with each other), not exact corpora.
- Gradle does not accept `--tests` without the `:app:` prefix when more than one module has tests: `./gradlew :app:testDebugUnitTest --tests '*BookmarkDaoTest'`.

## Conventions

- Code style follows Ribot's Android guidelines (see README); versioning is SemVer.
- Release builds have `isMinifyEnabled = false` — ProGuard rules exist but are effectively unused.
- App release version lives in `app/build.gradle.kts` (`versionCode`/`versionName`), not in a catalog.

## Agent skills

### Issue tracker

Issues are tracked in GitHub Issues on QuranHub/quranhub-android (via the `gh` CLI). See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role triage vocabulary (labels equal their names). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: root `CONTEXT.md` + `docs/adr/`. See `docs/agents/domain.md`.
