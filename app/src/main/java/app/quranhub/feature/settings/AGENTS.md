# Settings feature

App settings: `SettingsActivity` (XML toolbar) hosting `SettingsFragment`, whose view is a `ComposeView` showing `SettingsRoute`/`SettingsScreen` (`SettingsScreen.kt`) over `SettingsViewModel`.

- Owned: the settings screen, its composables and ViewModel.
- Not owned: locale/prefs storage (`core/data`), shared option-picker dialog (`core/ui`), app-wide utils (`core/common`).
- Settings opens the option pickers and reciter picker as `core/ui` dialogs (`DialogFragment`s with Compose content).
- Never import from another `feature/*` package except `Activity` classes for navigation `Intent`s.
