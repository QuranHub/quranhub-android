# Mushaf UI

Quran page reader — the app's core feature. Owned by this area: page rendering, sura/juz navigation indexes, search, tafsir and the translation library, bookmarks & notes, per-aya audio (playback, recording, repeat). Not owned: running the downloads of tafsir/translation books (`core/data/download`), app-wide settings, DB creation/migration (see `core/data/local/db`). Shared UI models consumed by DAOs live in `core/data/model`; playback/download signals live in `core/common/flowholder`; shared picker dialogs live in `core/ui`.

## Entry Points

- `reader/MushafReaderDestination.kt` — the reader's Nav3 destination (`MushafReader.kt` route, `MushafReaderScreen.kt` chrome: bars, page seekbar, tafsir panel, aya audio popup); builds `MushafViewModel` (page, a zoom for each orientation, night mode, bars, seekbar, tafsir panel, audio popup, repeat dialog state, first-run coach mark step), `QuranPageViewModel` (page ayas, selection, the first aya waiting to play, aya actions menu and add-bookmark dialog state), `VoiceRecorderViewModel` (aya recorder and recording player) and `NoteEditorViewModel` (add/edit note dialog, shared with the notes screen), and `ReaderAudio` over them, and forwards user actions and ViewModel events to them. The destination itself only sends the audio service intents and shows toasts and the translations/reciter/download-amount pickers. Start here when tracing anything.
- `audio/AyaAudioService.kt` — thin Media3 `MediaSessionService` around an ExoPlayer that holds one aya at a time. The reader's intents, the media notification and headset buttons all end up in `AyaPlaylist`; `SessionPlayer` routes the session's play, pause, next and previous there.
- `audio/AyaPlaylist.kt` — decides which aya plays (JVM-tested; `AyaRepeatPolicy` holds the repeat rules) and publishes it to `core/common/flowholder/AudioPlaybackStateHolder`. It goes from aya to aya by itself, so playback and repeats go on without the reader.
- `reader/ReaderAudio.kt` — the reader's side of the audio, a plain JVM-tested class: sends the user's commands to the service, and follows what plays (`follow()`: popup, highlight, page) while the audio popup is open. It never decides what plays next.
- `reader/QuranPage.kt` — one mushaf page (image via Coil, drawn aya highlight, night inversion, zoom) and `MushafPager`, a right-to-left `HorizontalPager` where index = page - 1.
- `reader/MushafPageGeometry.kt` — page metrics, image scaling, aya hit-testing and highlight lines for the reader (no Android types, JVM-tested). Keep all page geometry math here.

## Architecture: MVVM (migration complete)

The MVP layer (presenters, view interfaces, RxJava2, EventBus) has been fully removed. Every screen follows one pattern:

- **Screen → ViewModel**: `XxxDestination` composable → `XxxViewModel` (AndroidViewModel + StateFlow state, Channel one-time events, coroutines) → `XxxInteractor` interface + `*Imp` → DAOs.
- **When adding a feature**: create a ViewModel in its screen's package, reuse/extend an interactor interface + `*Imp`. Do not create presenters or MVP view interfaces.
- ViewModels must NOT touch DAOs/databases directly — data access goes through an interactor.

## Subpackages

One package per screen, each with its screens, destination, ViewModels, interactors and models. Tests sit in the same package.

| Package | Role |
|---------|------|
| `reader/` | The page reader: destination, route and chrome, pager and page, page geometry, aya dialogs (`AyaDialogs.kt`), coach mark, voice recorder ViewModel, `ReaderAudio` |
| `audio/` | Playback service: `AyaAudioService`, `AyaPlaylist`, `AyaRepeatPolicy`, `RepeatModel` |
| `recording/` | Voice recordings, shared by the reader and the notes: `VoiceRecorder`, `RecordingPlayer`, `RecordingPlayback`, and the play button, progress bar and microphone permission request (`RecordingParts.kt`) |
| `index/` | Sura and juz index |
| `search/` | Search, its filters and the hizb math. The topics reuse its result row and `HizbQuarterSearchMapper` |
| `notes/` | Notes list and the note editor, which the reader opens too |
| `bookmarks/` | Bookmarks list. The reader's add-bookmark dialog reuses its type options |
| `topics/` | Topics and the ayas of a topic |
| `tafsir/` | Tafsir screen, translations library and the translation picker (`TranslationsDialog`), which the reader opens too |
| `common/` | Parts of the side screens: `MushafListParts`, `OptionPickerDialog`, `OpenAya` |

Imports go one way: `reader` may import the other packages, but none of them imports `reader`; `audio`, `recording` and `common` import no other mushaf package.

## Contracts & Invariants

- Data access always goes through the `*Interactor` interfaces; never import `core.data.local.db` DAOs into composables.
- Cross-component/service communication: cross-component signaling flows through typed flows — `core/common/flowholder/AudioPlaybackStateHolder` (the aya that plays, `null` while the audio service is not running; and ayas whose audio is missing), and `core/data/download/QuranAudioDownloads.finished` (the audio download queue came to its end). There is no greenrobot EventBus usage in this area.
- Async: coroutines + Flow only. RxJava and EventBus are removed from the codebase — do not reintroduce them.
- Search/navigation depends on mushaf topology constants in `core/data/Constants` (aya counts, page mapping) — don't duplicate these.
- Aya dialogs are Compose and render from ViewModel state (a nullable "open dialog" value); destinations only open them and handle their events. Picker dialogs (`core/ui/dialogs`, `TranslationsDialog`) open from saveable destination state and key their ViewModel per opening. The aya actions menu is a `Popup` placed below the pressed aya (`MushafPageGeometry.actionsMenuOffsetY`) in window coordinates. Recording and playback go through the `VoiceRecorder`/`RecordingPlayer` interfaces so the ViewModels stay JVM-testable.
- A page is an image, so `QuranPage` lays an invisible semantics node over each aya: TalkBack reads the aya there, taps it (bars) and long-presses it (menu). TalkBack's long press is a real touch on the center of the node, and Compose hides or trims a node that the boxes above it overlap, whatever its clip. So the node covers only `mainBox`, the aya's widest lines, and a child node on each of its lines lets a finger find it. The children aren't merged, because Compose drops merged children outside a node that the edge of the screen cuts, as on a zoomed page. Every aya has them, even with one line: Compose sorts nodes without children apart from the others, which breaks the reading order. Check a change there against the real accessibility tree (`AyaAccessibilityTest`), not `onNode`.
- The reader's first-run coach mark (`reader/ReaderShowcase.kt`, drawn by `MushafReaderScreen` over the page) renders `MushafUiState.showcase`. `MushafViewModel` shows the first unseen `ShowcaseStep` once the top bar is placed and on each tap or back press, marking it seen as it appears through `AppPreferencesManager` (the `PrefShowCaseView` file and the old FancyShowCaseView `showOnce` keys). Keep that file name and those keys, or users who saw the old showcase see it again. Once every step is seen the ViewModel stops checking for the rest of its life. It runs in landscape too.
- Compose for all UI; no XML layouts or Fragments. Destinations take navigation lambdas (open page/aya, open drawer, …) from `feature/main`; ViewModel arguments (e.g. the reader's start page) come from the destination key, via the entry's `SavedStateHandle`.
- Never import from another `feature/*` package; the host (`feature/main`) alone references feature destinations. Shared UI goes in `core/ui`.

## Anti-patterns

- Don't add `*Presenter`/`*PresenterImp` classes, MVP view interfaces, RxJava (`io.reactivex.*`), or greenrobot EventBus — use ViewModels, coroutines/Flows, and typed flow holders.
- Don't put DB queries in composables.
- Don't bypass `LocaleUtils`/app preferences for language or recitation settings — read via `AppPreferencesManager`.

## Related Context

- Root: `AGENTS.md` (Room gotchas, global invariants)
- Data layer: `app/src/main/java/app/quranhub/core/data/` (no AGENTS.md — see root "Room gotchas")
