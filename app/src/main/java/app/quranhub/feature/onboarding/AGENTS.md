# Onboarding feature

First-run wizard: `FirstTimeWizardDestination` calls `FirstTimeWizardRoute`/`FirstTimeWizardScreen` (Compose, `HorizontalPager` of option lists) over `FirstTimeWizardViewModel`.

- Owned: wizard flow and its screens only.
- Not owned: the shared `OptionsList` composable + option dialog (`core/ui`), language/recitation settings storage (`core/data`), deciding when the wizard shows (`feature/main/MainViewModel`).
- Finishes through `onWizardFinished`; the host then opens the launch reader. A language change calls `onAppLanguageChanged`, and the host restarts the app (the wizard shows again until it is finished).
- Never import from another `feature/*` package.
