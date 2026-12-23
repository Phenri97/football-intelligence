# Android navigation and system integration

Status: implemented in the current UX refinement branch; device validation still required.

## Back navigation contract

The app uses a single-activity Compose UI with a screen state rather than Navigation Compose. A persisted in-memory route history now supplies the missing back stack.

Back priority:
1. Dismiss an open overflow menu, player/team detail dialog, or filter/competition menu.
2. If a match is active, pause the simulation and preserve the current match state instead of exiting or silently abandoning the match.
3. Otherwise, return to the previous in-app destination.
4. At the root destination, allow Android's normal back-to-home behavior.

The route history is stored with `rememberSaveable`, so it survives normal Activity recreation. New career creation resets the history to the dashboard. Finishing a match replaces the match route with the post-match route so Back returns to the career dashboard rather than to a stale live match.

A visible in-app back affordance appears on secondary screens when a match is not active. The overflow menu no longer offers the live-match screen when no match exists. The full-report action is only shown after the match has actually finished.

## Android system integration

- `enableEdgeToEdge()` enables modern system-bar behavior.
- Material 3 Scaffold owns safe drawing insets for the screen and bottom navigation.
- `windowSoftInputMode=adjustResize` supports keyboard/IME resizing for text-entry screens.
- `android:enableOnBackInvokedCallback=true` opts into the Android system back dispatcher.
- Compose `BackHandler` integrates hardware Back and gesture Back with the current app state.
- Existing Storage Access Framework document picker continues to use `ActivityResultContracts.OpenDocument`; the app does not request broad storage access.

## Destructive navigation safety

Starting a new career while a career already exists now requires explicit confirmation. The confirmation explains that the current local career will be replaced. Cancel and system Back dismiss the confirmation without changing the save.

## Validation still required on hardware

Automated CI can verify compilation and unit tests, but cannot prove device behavior. Test on at least one gesture-navigation device and one three-button-navigation configuration:
- Open secondary screens and use system Back repeatedly.
- Open overflow menus and detail dialogs; Back should dismiss the overlay before changing screens.
- Start a match, use Back, verify simulation pauses and resumes without losing minute, score, events or player minutes.
- Rotate/recreate the Activity and verify current route and career state restore.
- Open the keyboard, use Back to hide it, then use Back again to navigate.
- Check top/bottom safe areas with gesture and three-button navigation.
- Check narrow screens and large font scaling.

Do not claim full Android integration QA complete until these hardware checks pass.
