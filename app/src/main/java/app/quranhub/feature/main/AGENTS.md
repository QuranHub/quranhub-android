# Main shell (host)

App entry + navigation hub, the app's only Activity: `MainActivity` (launch intents, language restart, status-bar style, notification permission), `MainNavHost` (Nav3 `NavDisplay` inside a Material3 `ModalNavigationDrawer`, key → feature destination mapping), `MainDrawer` (drawer content), `Destination` (Parcelable back-stack keys + `DrawerItem`), `MainViewModel` (back stack and navigation rules), notification-permission delegate.

- `MainViewModel` owns every navigation decision and is JVM-tested: launch stack (onboarding until the wizard is done; notification or running audio service → reader at the playing aya; last-read page setting; language restart reopens Settings), drawer item → destination, Back (a single side screen → reader at the last read page; a search result's reader pops back to Search; Back on the reader or onboarding leaves the app). The back stack and drawer selection live in its `SavedStateHandle`.
- Side screens replace the stack; only a search result pushes. `Reader.visit` makes each opening a fresh Nav3 entry (and fresh entry-scoped ViewModels).
- `PendingIntent`s (audio + FCM notifications) still target `MainActivity`; `AyaAudioService.FROM_NOTIFICATION` drives `start`/`onNewIntent`.
- `NavDisplay` only handles Back when there is an entry to pop, so `MainNavHost` adds a `BackHandler` for single side screens. The drawer is gesture-closable only; it opens from the screens' menu buttons and is absent on Settings, Downloads and onboarding.
- This is the only package allowed to reference other features. Features expose `XxxDestination` composables with navigation lambdas; never pass the Activity or `MainViewModel` into a feature.
- Never add data access, download logic, or reader UI here — those belong to `core/data` and the owning feature.
