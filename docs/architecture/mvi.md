# MVI Architecture in CommandsBox

CommandsBox uses [Orbit MVI](https://github.com/orbit-mvi/orbit-mvi) for active
presentation logic. Orbit containers live in `:common-presentation`; screens and
Compose collection live in `:common-ui`. The retired `:multi-mvi` module is kept
only as inactive legacy source and must not be used by new work.

## 1. ViewState — UI State

Use one primary UI state object for a standard screen.

Requirements:

- Define the state as a dedicated `data class` for the screen.
- **Declare the screen-specific ViewState data class in its own separate Kotlin source file.**
- **Do not declare the ViewState data class in the Screen file, ViewModel file, or any other Kotlin source file containing unrelated declarations.**
- Name the file after the ViewState class. For example, `ExampleViewState` must be declared in `ExampleViewState.kt`.
- Keep the ViewState class in the appropriate package for the screen.
- Every standard new screen ViewState must include `val isLoading: Boolean = false`, even if loading behavior is not currently implemented.
- Mark standard screen ViewState classes with `@Serializable` so they can be stored through `SavedStateHandle`.
- Do not implement a framework marker interface. Orbit state is ordinary data.

Do not create multiple independent primary UI state objects for one screen unless
there is a justified need.

Existing references:

- `common-presentation/src/commonMain/kotlin/com/magictools/commandsBox/commonpresentation/ui/home/HomeViewState.kt`
- `common-presentation/src/commonMain/kotlin/com/magictools/commandsBox/commonpresentation/ui/main/MainViewState.kt`
- `common-presentation/src/commonMain/kotlin/com/magictools/commandsBox/commonpresentation/ui/settings/SettingsViewState.kt`

## 2. ViewModel

- Base `ViewModel`s on `androidx.lifecycle.ViewModel`.
- Use constructor-injected `SavedStateHandle` for standard screen state.
- Create the Orbit container with `ViewModel.orbitContainer(...)` from
  `org.orbitmvi.orbit.viewmodel`, passing the initial state, `SavedStateHandle`,
  and the state serializer.
- Keep the container private. CommandsBox exposes typed `StateFlow` state and
  typed one-off effects instead of exposing `OrbitContainer` to Compose or
  Swift. The current pattern uses a private `OrbitContainerHost` implementation
  inside each ViewModel.
- Use Kotlin Coroutines and the dispatchers adopted by the project for
  asynchronous operations.
- Reuse existing repositories and dependencies instead of duplicating their
  functionality.
- Keep business logic and state transitions out of UI rendering functions.
- **Always** use `AppMainDispatcher` when providing a coroutine context.
  CommandsBox configures Orbit's event-loop and intent dispatchers with
  `AppMainDispatcher` to preserve this convention.

Reference pattern (`HomeViewModel` and the other active ViewModels):

```kotlin
@AssistedInject
class ExampleViewModel(
    @Assisted savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val orbit = object : OrbitContainerHost<ExampleViewState, ExampleViewState, ExampleAction> {
        override val container: OrbitContainer<ExampleViewState, ExampleViewState, ExampleAction> =
            this@ExampleViewModel.orbitContainer(
                initialState = ExampleViewState(),
                savedStateHandle = savedStateHandle,
                serializer = ExampleViewState.serializer(),
                buildSettings = {
                    eventLoopDispatcher = { AppMainDispatcher }
                    intentLaunchingDispatcher = { AppMainDispatcher }
                }
            )
    }

    val viewState: StateFlow<ExampleViewState> = orbit.container.stateFlow

    val action: Flow<ExampleAction> = orbit.container.sideEffectFlow

    val onNewEvent: (ExampleEvent) -> Unit = { event ->
        when (event) {
            ExampleEvent.SomeInput -> orbit.intent {
                reduce { state.copy(/* ... */) }
            }
        }
    }

    init {
        // Keep the SavedStateHandle-backed internal state flow collected so
        // Orbit continues to persist state while the UI observes public state.
        viewModelScope.launch { orbit.container.stateFlow.collect { } }
    }
}
```

Notes:

- `reduce { state.copy(...) }` operates on the current internal state and is the
  only way a ViewModel should update that state.
- Reading the current state inside an intent uses `state`.
- Launch asynchronous work inside an intent. Do not mutate state through a
  parallel `MutableStateFlow` outside Orbit.

## 3. Events — UI to ViewModel

Use a screen-specific sealed interface for UI-to-ViewModel input. (The concept is
referred to as a "view event" in this document; it is an ordinary sealed
interface, not a framework type.)

Conventions:

- Define the screen's event type as a `sealed interface` in the screen's
  presentation package (for example `HomeInteractions.kt`).
- The event type does not need to implement a framework marker interface.
- Expose a single `onNewEvent: (ScreenEvent) -> Unit` handler from the
  ViewModel.
- Handle every event variant by starting an Orbit intent.
- Define event types according to user actions and existing project
  conventions.

Examples from `HomeViewModel`:

- `OnAddCommandClicked`
- `OnTabSelected`

## 4. Effects — Actions from ViewModel to UI

Use a screen-specific sealed interface for one-off UI effects.

Conventions:

- Define the screen's effect/action type as a `sealed interface`.
- Expose it as `val action: Flow<ScreenAction> =
  orbit.container.sideEffectFlow`.
- Emit effects from inside an intent with `postSideEffect(...)`.
- Handle navigation and other UI effects at the screen integration level, not
  inside rendering functions.
- Compose collects effects in a `LaunchedEffect` and performs the navigation or
  other UI action there.
- The native iOS bridge observes the same effect flow and forwards typed
  actions to Swift. Each collector owns its subscription and cancellation.

Examples:

- `SettingsAction.NavigateBack` is collected by both `SettingsScreen` and the
  native Settings bridge.
- `HomeAction.NavigateToSettings` is collected by both `HomeScreen` and the
  native Home bridge; the screen integrations perform the navigation.

Orbit's Compose integration (`orbit-compose`) is optional. CommandsBox
deliberately keeps the container private and observes plain `StateFlow`/`Flow`
values so Orbit internals do not leak into the public ViewModel API or the
native framework.

## 5. Internal ViewModel State

Some screens need state that should not be part of the rendered UI state. Home
keeps the full repository tab/command model plus pending dialog identifiers in
an internal Orbit state and derives the public `HomeViewState` from it.

Conventions:

- Prefer Orbit's internal/external state support: declare an internal
  `@Serializable` state class and use the `transformState` overload of
  `orbitContainer`.
- Persist the internal state through `SavedStateHandle` using Orbit's serializer
  support.
- Keep the internal state flow collected (for example in `init`) so Orbit's
  saved-state decorator keeps writing updates even when the UI observes only
  the derived external state.
- Do not duplicate the same data in internal state and public ViewState without
  a specific reason.

## 6. Separation of Screen and View

Follow the existing `HomeScreen`/`HomeViewModel` implementation.

**Screen:**

- Obtains the `ViewModel` through Metro's Compose integration using the
  project's established approach, such as `metroViewModel()`.
- Collects `viewState` with `collectAsState()`.
- Collects the effect flow in a `LaunchedEffect` and handles navigation or other
  UI effects there.
- Passes the state and event handler to the rendering function.

**View:**

- Accepts state and a callback for sending events.
- Renders the UI from the supplied data.
- Does not obtain a `ViewModel` itself.
- Does not perform navigation directly.
- Should remain independently testable and suitable for `@Preview` where possible.

**ViewModel:**

- Handles typed events.
- Coordinates repositories and other dependencies.
- Updates state through Orbit `reduce`.
- Posts typed one-off effects through `postSideEffect` when required.

Keep state and callbacks explicitly passed between layers. Do not couple
rendering functions directly to a `ViewModel` when the existing screen pattern
separates `Screen` and `View`.

## 7. Metro Registration

The project uses [Metro](https://zacsweers.github.io/metro/) for dependency injection.
Bindings are declared with Metro annotations and aggregated into a compile-time graph;
there is no runtime container to start.

ViewModels, ViewStates, and event/effect contracts live in
`:common-presentation`; screens and navigation stay in `:common-ui`.
`:common-presentation` depends on `orbit-core` and `orbit-viewmodel`, never on
Compose UI or `:common-ui`.

Register a new `ViewModel` by annotating it with `@AssistedInject` and adding an
`@AssistedFactory` factory that contributes the ViewModel into the Metro multibinding map:

```kotlin
@AssistedInject
class ExampleViewModel(
    @Assisted savedStateHandle: SavedStateHandle,
    // ...other dependencies
) : ViewModel() {

    @AssistedFactory
    @ViewModelAssistedFactoryKey(ExampleViewModel::class)
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): ExampleViewModel =
            create(createViewModelSavedStateHandle(extras))

        fun create(@Assisted savedStateHandle: SavedStateHandle): ExampleViewModel
    }
}
```

`AppViewModelFactory` (in `:common-presentation`) implements Metro's
`MetroViewModelFactory` and is contributed to `AppScope` with `@ContributesBinding`.
Each app entry point creates its own platform-specific `@DependencyGraph` that extends
`ViewModelGraph` and provides the factory through `LocalMetroViewModelFactory`.

Register other presentation dependencies with Metro annotations:

- `@Inject` + `@SingleIn(AppScope::class)` for singletons.
- `@ContributesBinding(AppScope::class)` for interface bindings.
- `@BindingContainer` + `@ContributesTo(AppScope::class)` for platform-specific
  binding containers.
- `@Provides` for dependencies that cannot be constructor-injected.

Platform-specific bindings (database builders, clipboard implementations) live in the
platform source set and contribute to the same `AppScope`. Shared code must not assume
that a common graph can see platform-only bindings; each app entry point creates its own
graph in its platform source set.

Before changing dependency injection configuration:

1. Inspect the new `ViewModel` constructor.
2. Ensure all its dependencies are resolvable through Metro.
3. Review existing bindings and contributions.
4. Make only the necessary changes.

## 8. New Screen Creation Checklist

When creating a new screen, create all required screen components and connect
them using the existing project architecture. Use `HomeScreen`, `HomeViewModel`,
and the active Orbit-based ViewModels as the primary references.

Do not stop after creating only the UI or model classes. Complete the screen
structure, event handling, ViewModel state, previews, and required dependency
injection registration.

### 8.1. ViewState

- **The screen-specific ViewState data class must be declared in its own dedicated Kotlin file.**
- **Never declare the ViewState data class inside the Screen file or ViewModel file.**
- Name the file after the ViewState class, for example, `ExampleViewState.kt`.
- Create a dedicated `ViewState` data class for the screen.
- Do not implement a framework marker interface.
- Always include `val isLoading: Boolean = false` as a default property, even when loading behavior is not yet implemented.
- Add `@Serializable` and the necessary imports.
- Initialize it with `orbitContainer(initialState, savedStateHandle, serializer)` following the existing ViewModel pattern.
- Do not replace the concrete state data class with a marker interface when passing state to the rendering function.

### 8.2. Argument

- Always create a dedicated argument type for every standard new screen.
- Annotate the argument type with `@Serializable`.
- Follow the naming, package structure, serialization, and navigation conventions of existing screen argument types.
- Include only arguments required by the screen. Do not invent arbitrary fields merely to populate the class.
- If the screen requires no argument values, still provide the dedicated argument type using a valid representation supported by the project's serialization and navigation setup.
- Inspect the existing navigation implementation to determine how argument types are declared, passed, and consumed.
- Do not create an unused argument type that is disconnected from the screen's actual navigation or initialization flow.

### 8.3. Screen and View

Create a dedicated Screen file containing the screen's event and effect contracts and both composable functions.

**Event and effect contracts:**

- Declare a screen-specific `sealed interface` for events in the screen's presentation package.
- Declare a screen-specific `sealed interface` for effects when the screen needs them.
- Keep contract declarations in dedicated interaction files, following the organization of `HomeInteractions.kt` and `SettingsInteractions.kt`.
- Create concrete event and effect implementations according to the screen's actual behavior.
- Do not invent unused behavior merely to populate the interfaces.

**Public Screen function:**

- Create a public `Screen` composable function that accepts the screen's `Argument` object as a parameter.
- Obtain the ViewModel through Metro's Compose integration, such as `metroViewModel()`.
- Collect the ViewModel's `viewState` with `collectAsState()`.
- Collect the ViewModel's effect flow in a `LaunchedEffect` and handle navigation or other UI effects there.
- Pass the concrete state data class and the event callback to the separate rendering function.
- Preserve existing navigation and UI effect handling conventions.

**Separate View function:**

- Create a separate composable function named `View`.
- Accept the concrete screen-specific `ViewState` data class as the `state` parameter.
- Accept an event callback using the screen-specific event type.
- Render UI from the supplied state and dispatch user interactions through the callback.
- Do not obtain a ViewModel or perform navigation directly inside `View`.

### 8.4. ViewModel

- Create a dedicated ViewModel for the screen, following existing naming and package conventions.
- Base it on `androidx.lifecycle.ViewModel` and use constructor injection.
- Use constructor-injected `SavedStateHandle`.
- Create the Orbit container through `ViewModel.orbitContainer(...)`, passing the serializer for the state.
- Keep the container private and expose typed `viewState` and effect flows.
- Always declare an `onNewEvent` handler using the screen-specific event type.
- Handle event variants by starting Orbit intents and updating state with `reduce`.
- Emit UI effects with `postSideEffect` when the screen requires them.
- Set Orbit's dispatchers to `AppMainDispatcher`.
- Keep the internal state flow collected for saved-state persistence.
- Inspect `HomeViewModel` before writing the declarations.
- Do not guess Orbit API signatures or generics; use the actual library API.
- Do not omit `viewState` or `onNewEvent` merely because the initial screen has no complex logic or asynchronous operations.

### 8.5. Compose Previews

- Inspect every `@Preview` function in `HomeScreen`.
- Create the equivalent preview variants for the new screen, adapting their content, sample states, and arguments.
- Preserve the same preview coverage categories and number of previews unless a particular variant is genuinely incompatible with the new screen.
- If a preview variant cannot be reproduced, explain why and provide an appropriate equivalent when possible.
- Previews should invoke the `View` function directly and remain independent of a running ViewModel, Metro graph, repositories, or platform services wherever the existing setup allows it.
- Do not omit previews merely to reduce the amount of generated code.

### 8.6. Dependency Injection and Verification

- Register the new ViewModel by annotating it with `@AssistedInject` and adding an `@AssistedFactory` factory with `@ViewModelAssistedFactoryKey(...)` and `@ContributesIntoMap(AppScope::class)`, following the existing `HomeViewModel` pattern. Each app entry point's `@DependencyGraph` aggregates the contributed ViewModel factories through `ViewModelGraph`.
- Ensure that all required constructor dependencies are already resolvable through Metro or add only the necessary bindings.
- Inspect the complete set of files created and modified for the screen.
- Run the appropriate build or checks when possible.
- Check `git status --short` and ensure that all required new source files are included in the final changes. Explicitly report any remaining untracked files.
- Before finishing, verify that the Screen, View, ViewModel, state, event handling, effects, previews, and Metro registration are connected consistently.
- Inspect the existing navigation configuration and identify all registration or routing changes required for the new screen.
- When the task requires a fully integrated screen, register it in the appropriate existing navigation flow.
- Ensure the screen's `Argument` is passed and consumed according to the existing navigation and ViewModel initialization patterns.
- Do not introduce new navigation abstractions or routes without inspecting the existing implementation.
- Verify that the screen-specific ViewState data class is declared in its own Kotlin source file and is not embedded in the Screen or ViewModel file.
- Verify that every required screen component is located in the appropriate source file rather than grouped into a single file for convenience.

## 9. Legacy `multi-mvi`

The `multi-mvi/` directory is retained only as inactive legacy reference. It is
not included in `settings.gradle.kts`, is not a Gradle project, and must not be
referenced by active builds or source code. Do not add new code against its
delegates, helpers, or marker interfaces.
