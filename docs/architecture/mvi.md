# Orbit MVI in CommandsBox

Orbit MVI is the active presentation framework. Orbit containers and ViewModels
belong in `:common-presentation`; Compose screens, collection, and navigation
belong in `:common-ui`. The native SwiftUI app consumes typed presentation APIs
through its app-owned bridge and must not depend on `:common-ui` or expose Orbit
container types to Swift.

The `multi-mvi/` directory is inactive legacy source. Do not use its APIs.

## State and ViewModels

- Give each screen one primary `@Serializable` state `data class` in its own
  `*ViewState.kt` file. Include `val isLoading: Boolean = false` for a standard
  new screen. Orbit does not require a state marker interface.
- Base screen ViewModels on `androidx.lifecycle.ViewModel`, inject
  `SavedStateHandle`, and create the Orbit container with the matching
  serializer. Keep the container private; expose a typed `StateFlow` for UI
  state and a typed `Flow` for one-off actions.
- Use Orbit `intent { ... }` for event work, `reduce { ... }` to update state,
  and `postSideEffect(...)` for UI effects such as navigation. Do not navigate
  from a ViewModel or rendering composable.
- Use `AppMainDispatcher` for Orbit's event-loop and intent-launching dispatchers
  and for coroutine contexts, following the active ViewModels.
- If a screen has internal state distinct from its UI state, use Orbit's
  internal/external state support and `transformState`. Serialize the internal
  state and preserve the active ViewModel pattern that collects the state flow
  for `SavedStateHandle` persistence. Avoid duplicating data without reason.

For concrete Orbit API usage, start with `HomeViewModel`, `SettingsViewModel`,
and `MainViewModel`. Home demonstrates internal/external state; Settings
demonstrates a simple UI state and a navigation effect.

## Events, effects, and UI layers

- Keep screen-specific typed event and action contracts in the screen's
  presentation `*Interactions.kt` file. These are ordinary Kotlin types, not
  Orbit or legacy `multi-mvi` marker types.
- Expose an `onNewEvent: (ScreenEvent) -> Unit` handler. Handle each event by
  starting an Orbit intent.
- Expose one-off actions from `container.sideEffectFlow`. Collect them in the
  platform screen integration: Compose screens use `LaunchedEffect`; the native
  iOS bridge forwards typed actions to Swift. Preserve subscription and
  cancellation behavior.
- Compose `Screen` functions obtain ViewModels through Metro, collect state and
  effects, and pass state plus callbacks to a rendering-only `View`. The `View`
  does not obtain a ViewModel or navigate. Keep it previewable and independently
  testable where practical.
- Navigation actions are emitted by the ViewModel, but route transitions stay
  in `MainNavHost` / the screen-level Compose integration or in SwiftUI's
  `RootView`.
- `orbit-compose` is optional. The current app collects plain `StateFlow` and
  `Flow` values; keep Orbit implementation types private.

Examples of current navigation actions:

- `HomeAction.NavigateToSettings` is handled by both Compose `HomeScreen` and
  the native Home bridge; each UI performs its own Settings transition.
- `SettingsAction.NavigateBack` is handled by Compose `SettingsScreen` and the
  native Settings bridge.

## Dependency injection and module boundaries

- Register ViewModels with the existing Metro pattern: `@AssistedInject`, an
  `@AssistedFactory`, and `@ViewModelAssistedFactoryKey` plus
  `@ContributesIntoMap(AppScope::class)`. Inspect active factories before
  changing DI.
- Keep `:common-presentation` independent of Compose UI and `:common-ui`.
  Platform adapters remain in their platform modules. `:common-ui` depends on
  presentation APIs; native iOS uses `:common-presentation` and its own bridge.
- Follow existing navigation and argument conventions; don't create routes or
  arguments unrelated to the screen's actual needs.

## New-screen checklist

1. Create a dedicated serializable state file and typed event/action contracts.
2. Create a ViewModel using `SavedStateHandle`, a private Orbit container, typed
   state/effect flows, `onNewEvent`, and the existing Metro factory pattern.
3. Create separate Compose `Screen` and rendering `View` functions. Collect
   state/effects in the Screen, pass callbacks to View, and provide previews
   based on existing screen conventions.
4. Register the screen in the existing navigation flow only when required.
5. Check module boundaries, saved-state behavior, native bridge exposure when
   relevant, and run the appropriate build/checks. Report exactly what ran and
   any platform verification that was unavailable.
