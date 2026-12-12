# Settings feature

App settings: `SettingsDestination` (top bar + `SettingsRoute`, plus the option and reciter picker dialogs) over `SettingsScreen` (`SettingsScreen.kt`) and `SettingsViewModel`.

- Owned: the settings screen, its top bar, composables and ViewModel.
- Not owned: locale/prefs storage (`core/data`), shared option/reciter picker dialogs (`core/ui/dialogs`), app-wide utils (`core/common`), navigation (`feature/main`).
- A language change calls `onAppLanguageChanged`; the host restarts the app and reopens Settings.
- Never import from another `feature/*` package; navigate through the destination's lambdas.
