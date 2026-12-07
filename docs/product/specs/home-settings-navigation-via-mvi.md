# Home-to-Settings Navigation Through Orbit MVI

**Status:** Approved  
**Approval date:** 2026-12-07  
**Approver:** Product owner

## Feature overview

Route the Home Settings-button interaction through the shared Orbit MVI event/action flow on both Compose and native SwiftUI. The platform screen integration remains responsible for performing the actual navigation.

## Problem and expected value

The Compose and SwiftUI Home screens currently navigate directly through callbacks when the user clicks Settings. This bypasses the shared Home ViewModel's event/action flow. Using the shared MVI path on both UI implementations makes the interaction consistent with the app's presentation architecture while keeping navigation ownership in each platform's screen integration.

## User flow

### Compose

1. The user clicks the Settings button in Home.
2. The UI sends a typed Settings-click event to `HomeViewModel`.
3. `HomeViewModel` processes the event and emits a typed navigation action through its Orbit side-effect flow.
4. `HomeScreen` handles the action and invokes the navigation callback provided by `MainNavHost`.
5. `MainNavHost` navigates to the existing Settings destination.

### Native SwiftUI

1. The user clicks the Settings button in Home.
2. SwiftUI dispatches the same typed Home event through the native bridge.
3. `HomeViewModel` processes the event and emits the same typed navigation action.
4. The native bridge forwards the action to `NativeAppHost`.
5. `RootView` observes the resulting signal and transitions to the existing Settings screen.

Settings-to-Home behavior remains unchanged.

## Functional requirements

- Add a typed Home event representing the Settings-button click.
- Add a typed Home action representing navigation to Settings.
- Handle the event in `HomeViewModel` and emit the action through its existing Orbit effect flow.
- Update `HomeScreen` to collect and handle the Home navigation action, then invoke its existing navigation callback.
- Update the native Home bridge and SwiftUI host/root integration to forward and handle the same action.
- Both platform integrations must dispatch the event rather than performing navigation directly in the Home button callback.
- Keep the actual route transition in `MainNavHost` for Compose and `RootView` for SwiftUI.
- Update `docs/architecture/native-viewmodel-bridge.md` to describe Home action observation and navigation delegation.
- Preserve all other Home events/actions, existing Settings navigation/back behavior, route names, and UI appearance.

## Business rules

- `HomeViewModel` decides that the Settings action has occurred and emits a typed effect; it does not navigate or depend on either UI framework.
- Compose and SwiftUI screen integrations own route transitions.
- Native bridge classes remain delegators and do not add business logic or screen state.

## Edge cases and risks

- Each platform's active Home integration must handle the emitted action once; the Home effect must not be silently collected and discarded.
- Existing Settings back behavior and Home interactions must remain unaffected.
- The native bridge must continue delivering callbacks on the main dispatcher and preserve its existing observation cancellation and host cleanup behavior.

## Data and persistence behavior

Not applicable. The change does not alter persisted data or state restoration.

## Acceptance criteria

1. Clicking Settings in Compose Home sends a typed event to `HomeViewModel`; the ViewModel emits a typed action; `HomeScreen` handles it and requests navigation through the existing callback.
2. Clicking Settings in native SwiftUI Home dispatches the same event through the native bridge; the ViewModel emits the action; the native host/root handles it and transitions to the existing Settings screen.
3. Neither Home UI implementation directly navigates from the Settings-button callback.
4. Settings back navigation, existing routes, and other Home interactions remain unchanged.
5. The native bridge remains a delegator and retains existing callback threading and cleanup behavior.
6. Relevant configured Android, Desktop/JVM, and Compose iOS targets compile. Native iOS framework verification is run where macOS/Xcode is available; unavailable verification is reported accurately.
7. `docs/architecture/native-viewmodel-bridge.md` documents that Home now emits a navigation action.

## Out of scope

- Changing the Settings destination, route configuration, or Settings back behavior.
- Changing any Home behavior other than routing the Settings click through MVI.
- UI redesign or animation changes.
- Adding new dependencies or changing the Orbit framework integration.
- Adding automated regression tests for this interaction; the existing approved product decision says migration-specific ViewModel regression tests are not required.

## Confirmed decisions

- The Settings-button interaction uses a typed Home event, a ViewModel-emitted Orbit action, and screen-level navigation handling.
- The same interaction flow applies to both Compose and native SwiftUI.
- Platform screen integrations, not the ViewModel, perform route transitions.

## Remaining assumptions

- Existing Home action observation APIs and host signal patterns are sufficient for forwarding the new navigation action without introducing a new bridge abstraction.

## Related documents

- `docs/architecture/mvi.md`
- `docs/architecture/native-viewmodel-bridge.md`
- [`docs/product/specs/orbit-mvi-transition.md`](orbit-mvi-transition.md)
- [`docs/product/decisions/home-settings-navigation-via-mvi.md`](../decisions/home-settings-navigation-via-mvi.md)
