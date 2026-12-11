# Downloads feature

Quran page images + Quran audio downloads manager (`DownloadsManagerActivity`, all Compose): an images tab and an audio tab whose recitations → reciters → suras lists form a back stack.

- Owned: `DownloadsScreens.kt` (stateless screens), `DownloadsNavState` (tabs + audio back stack, per-entry edit mode), routes in `DownloadsManagerActivity`, `viewmodel/*` (list logic + `DownloadsQuranImagesViewModel`), `model/DisplayableDownload`.
- Each audio back-stack entry has a unique id that keys its ViewModel in the activity store, so a new visit reloads and Back returns to the retained list.
- Not owned: the shared picker dialogs (`QuranRecitersDialogFragment`, `AudioDownloadAmountDialogFragment` + picker ViewModels) and `DeleteConfirmationDialog` — those live in `core/ui` and the pickers are reused by mushaf/settings. Download execution + completion signal live in `core/data/service` + `core/common/flowholder/DownloadFinishedHolder`.
- Never import from another `feature/*` package except `Activity` classes for navigation `Intent`s.
