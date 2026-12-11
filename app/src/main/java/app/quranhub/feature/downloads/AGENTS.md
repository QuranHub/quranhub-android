# Downloads feature

Quran page images + Quran audio downloads manager (`DownloadsDestination`, all Compose): an images tab and an audio tab whose recitations → reciters → suras lists form an inner back stack.

- Owned: `DownloadsScreens.kt` (stateless screens), `DownloadsNavState` (tabs + audio back stack, per-entry edit mode), routes and picker state in `DownloadsDestination`, `viewmodel/*` (list logic + `DownloadsQuranImagesViewModel`), `model/DisplayableDownload`.
- Each audio back-stack entry has a unique id that keys its ViewModel in the destination's Nav3 entry store, so a new visit reloads and Back returns to the retained list. Its `BackHandler` pops that inner stack before the app's Back.
- Not owned: the shared picker dialogs (`QuranRecitersDialog`, `AudioDownloadAmountDialog` + picker ViewModels) and `DeleteConfirmationDialog` — those live in `core/ui` and the pickers are reused by mushaf/settings. Download execution + completion signal live in `core/data/service` + `core/common/flowholder/DownloadFinishedHolder`.
- Never import from another `feature/*` package; navigate through the destination's lambdas.
