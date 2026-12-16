# Mushaf UI

Quran page reader — the app's core feature. Owned by this area: page rendering, page/sura/guz2 navigation indexes, search, tafsir, bookmarks & notes, per-aya audio (playback, recording, repeat). Not owned: downloads of tafsir/translation content (see `feature/downloads`), app-wide settings, DB creation/migration (see `core/data/local/db`). Shared UI models consumed by DAOs live in `core/data/model`; playback/download signals live in `core/common/flowholder`; shared picker dialogs live in `core/ui`.

## Entry Points

- `fragments/MushafFragment.kt` — a ComposeView hosting the reader (`ui/MushafReader.kt` route, `ui/MushafReaderScreen.kt` chrome: bars, page seekbar, tafsir panel, aya audio popup); wires `MushafViewModel` (page, zoom, night mode, bars, seekbar, tafsir panel, audio popup state), `QuranPageViewModel` (page ayas, selection, audio steps), the aya dialogs and audio. Start here when tracing anything.
- `ui/QuranPage.kt` — one mushaf page (image via Coil, drawn aya highlight, night inversion, zoom) and `MushafPager`, a right-to-left `HorizontalPager` where index = page - 1.
- `geometry/MushafPageGeometry.kt` — page metrics, image scaling, aya hit-testing and highlight lines for the reader (no Android types, JVM-tested). Keep all page geometry math here.
- `audio_manager/AyaAudioService.kt` — per-aya audio playback service; publishes playback state through `core/common/flowholder/AudioPlaybackStateHolder`.

## Architecture: MVVM (migration complete)

The MVP layer (presenters, view interfaces, RxJava2, EventBus) has been fully removed. Every screen follows one pattern:

- **Screen → ViewModel**: Fragment/Activity → `viewmodel/*` (AndroidViewModel + StateFlow state, Channel one-time events, coroutines) → `interactor/*` interface + `*Imp` → DAOs.
- **When adding a feature**: create a ViewModel in `viewmodel/`, reuse/extend an `interactor/` interface + `*Imp`. Do not create presenters or MVP view interfaces.
- ViewModels must NOT touch DAOs/databases directly — data access goes through `interactor/`.

## Subpackages

| Package | Role |
|---------|------|
| `fragments/` | All screens (9): page reader, Sura/Juz index (`SuraGuz2IndexFragment`), search, tafsir, topics, bookmarks/notes lists, translations library |
| `ui/` | Compose screens + routes the fragments host: reader chrome, pager and page, Sura/Juz index, bookmarks, notes, search, topics, topic ayas, tafsir, translations library and picker dialog (shared list parts in `MushafListParts.kt`) |
| `adapter/` | RecyclerView adapters for the bookmark-type and filter lists |
| `viewmodel/` | MVVM layer (13 ViewModels, StateFlow-based) |
| `interactor/` | Shared data-access interfaces + `*Imp` implementations |
| `model/` | UI models (mappers from Room entities live near their consumer) |
| `dialogs/` | Aya actions/bookmark/note/recorder/tafsir/translation picker dialogs |
| `audio_manager/` | `AyaAudioService`, repeat config |
| `listener/`, `util/` | Callback interfaces, mushaf-only helpers (`RecorderMediaHelper`, `IntentUtils`) |

## Contracts & Invariants

- Data access always goes through `interactor/*` interfaces; never import `core.data.local.db` DAOs into fragments/adapters.
- Cross-fragment/service communication: cross-component signaling flows through typed flow holders — `core/common/flowholder/AudioPlaybackStateHolder` (playback state), and `core/common/flowholder/DownloadFinishedHolder` (downloader-service completion; collected with repeatOnLifecycle, no register/unregister pairs). There is no greenrobot EventBus usage in this area.
- Async: coroutines + Flow only. RxJava and EventBus are removed from the codebase — do not reintroduce them.
- Search/navigation depends on mushaf topology constants in `core/data/Constants` (aya counts, page mapping) — don't duplicate these.
- Compose for all new UI; XML is being removed; no new XML layouts (the index, bookmarks, notes, search, topics, tafsir and translations screens and the reader pages are Compose in `ui/`; the rest is still XML + ViewBinding until migrated).
- Never import from another `feature/*` package except `Activity` classes for navigation `Intent`s; the host (`feature/main`) alone may reference feature fragments. Shared UI goes in `core/ui`.

## Anti-patterns

- Don't add `*Presenter`/`*PresenterImp` classes, MVP view interfaces, RxJava (`io.reactivex.*`), or greenrobot EventBus — use ViewModels, coroutines/Flows, and typed flow holders.
- Don't put DB queries in Fragments or Adapters.
- Don't bypass `LocaleUtils`/app preferences for language or recitation settings — read via `AppPreferencesManager`.

## Related Context

- Root: `AGENTS.md` (Room gotchas, global invariants)
- Data layer: `app/src/main/java/app/quranhub/core/data/` (no AGENTS.md — see root "Room gotchas")
