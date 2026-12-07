# Route Home Settings Navigation Through Orbit MVI

**Status:** Approved  
**Approval date:** 2026-12-07  
**Approver:** Product owner

## Context and problem

The Compose `HomeScreen` and native SwiftUI `HomeView` currently invoke their navigation callbacks directly when the user selects Settings. This bypasses the shared `HomeViewModel` event/action flow, even though both platform integrations share the same Home presentation behavior and have action-observation facilities.

## Options considered

1. Keep direct Home UI callbacks and navigate immediately in each platform UI.
2. Dispatch a typed Home event, have `HomeViewModel` emit a typed Orbit action, and let each platform screen integration perform its existing route transition.
3. Move route/navigation decisions into `HomeViewModel`.

## Decision

Use the shared MVI flow on both platforms: the Home UI dispatches a typed Settings-click event, `HomeViewModel` emits a typed navigation action, and the Compose or SwiftUI screen integration handles that action and performs the existing Settings transition.

Navigation remains outside the ViewModel. The Home UI must not navigate directly from its button callback.

## Consequences and trade-offs

- Compose and SwiftUI use one presentation decision path for the Settings action.
- The ViewModel remains UI-framework-independent; each platform continues to own route transitions.
- Home action handling and the native bridge gain one additional navigation effect to observe and forward.
- Native callback delivery, observation cancellation, and bridge cleanup must retain their existing behavior.
- No route, UI, or Settings back-flow changes are intended.

## Date and owner approval

- **Date:** 2026-12-07
- **Owner approval:** The product owner approved using the shared Home event/action flow for both Compose and native SwiftUI on 2026-12-07.

## Related specification

- [`docs/product/specs/home-settings-navigation-via-mvi.md`](../specs/home-settings-navigation-via-mvi.md)
