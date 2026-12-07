# Transition from `:multi-mvi` to Orbit MVI

**Status:** Approved  
**Approval date:** 2026-12-07  
**Approver:** Product owner

## Feature overview

Replace CommandsBox’ active use of its custom `:multi-mvi` tooling with Orbit MVI. Migrate the shared presentation logic, Compose integrations, and native iOS ViewModel bridges while preserving existing user-visible behavior.

Keep the `multi-mvi/` source directory in the repository, but remove `:multi-mvi` from the active Gradle project and all active dependencies.

## Problem and expected value

CommandsBox currently maintains custom MVI state, event, action, persistence, and Compose collection utilities. Replacing this tooling with Orbit MVI should provide a maintained, multiplatform framework while avoiding parallel active MVI implementations.

The migration must support the configured app targets: Android, Desktop/JVM, Compose iOS Simulator ARM64, and the native SwiftUI iOS Simulator ARM64 app. The native app must continue to use shared presentation behavior without depending on `:common-ui`.

## User flow

There is no intended user-visible change:

1. The user opens the app and sees the existing screen and data.
2. The user performs existing Home actions, such as selecting tabs, editing commands, changing tab order, or deleting items.
3. The user opens Settings, changes the theme, and returns.
4. Existing toast, dialog, clipboard, and navigation behavior continues as before.
5. These flows remain available in Android, Desktop, Compose iOS, and native SwiftUI iOS.

## Functional requirements

### Framework migration

- Migrate the active Main, Home, and Settings presentation logic from `:multi-mvi` utilities to Orbit MVI.
- Migrate active state observation and action/effect handling in `:common-ui`.
- Migrate the native iOS bridges so they observe the migrated state, dispatch the migrated presentation inputs, and observe relevant UI effects.
- Keep presentation logic in `:common-presentation`; keep Compose integration in `:common-ui`.
- Do not introduce a dependency from `:common-presentation` on `:common-ui` or Compose UI.
- Keep the existing Metro ViewModel registration and app graph behavior unless a concrete Orbit integration requirement makes a change necessary.

### Existing contracts and behavior

- Preserve typed, screen-specific UI input contracts and the behavior they trigger. They need not continue implementing marker interfaces from `:multi-mvi`.
- Preserve the existing typed native bridge facades and Swift-facing method names and usage, without requiring Swift call-site changes.
- Keep native bridges as delegators: they must not duplicate screen state, validation, repository operations, or business logic.
- Preserve existing state observation, event dispatch, one-off effects, callback delivery, individual subscription cancellation, and bridge/host cleanup behavior.
- Preserve the current separation between Compose `Screen` integration and state-driven rendering functions.

### Platform and module boundaries

- `:common-presentation` owns the Orbit integration used by shared presentation logic.
- `:common-ui` may use Orbit’s Compose integration, but that integration must not leak into `:common-presentation`.
- The native iOS bridge consumes the presentation contracts and state from `:common-presentation`; it must not require `:common-ui` or expose Orbit container internals to Swift.
- Keep app behavior available for the currently configured targets only. This specification does not add physical iOS device or other new target support.

### Legacy module and documentation

- Remove `include(":multi-mvi")` from `settings.gradle.kts`.
- Remove active Gradle project dependencies and framework exports of `:multi-mvi`.
- Retain the existing `multi-mvi/` directory and source files in the repository as inactive legacy reference; do not delete them as part of this migration.
- Update `README.md`, `AGENTS.md`, and `docs/architecture/mvi.md` so they describe Orbit as the active MVI framework and do not instruct new work to use the old delegates or helpers.
- Do not rewrite historical approved product specifications solely to reflect the migration.

## Business rules

- Existing Main, Home, and Settings behavior remains the source of truth; the framework change must not alter product rules.
- Repository operations, persistence of app data, theme preference storage, strings, and navigation semantics remain unchanged.
- Preserve the existing dispatcher convention for asynchronous presentation work.
- The native iOS app remains decoupled from `:common-ui`.

## Edge cases and risks

- Orbit one-off effect delivery must not cause duplicate handling or missed effects across Compose and native collectors.
- Cancelling one native observation must not stop other observations; closing the host must stop all observations owned by its bridges.
- Existing state restoration behavior must not silently regress during recreation or process restoration.
- The Home ViewModel has internal state as well as UI state; migration must preserve the behavior that depends on both.
- Removing the Gradle module must not leave active references, dependency exports, or architecture guidance pointing to `:multi-mvi`.
- The configured iOS Simulator framework must continue to expose the Kotlin types and APIs used by Swift.

## Data and persistence behavior

- Do not change Room/database data, user preferences, clipboard behavior, or other persistent product data.
- Preserve the current restoration behavior for serialized UI state and internal ViewModel state where the existing platform setup supports it.
- State restoration must use an Orbit-compatible mechanism or an explicitly justified equivalent; it must not be silently dropped as part of the migration.
- No long-term data migration is intended: the old MVI state format is not a new durable storage format.

## Acceptance criteria

1. Active Main, Home, and Settings presentation behavior uses Orbit MVI; no active consumer uses `com.magictools.multimvi` APIs.
2. All current Compose app targets continue to provide existing screen state, interactions, navigation, dialogs, toasts, and theme behavior.
3. All existing native iOS flows continue to work through the migrated bridge, including state updates, event dispatch, and Settings navigation effects.
4. The typed native bridge facades and Swift-facing method usage remain unchanged.
5. Individual bridge subscription cancellation and host cleanup continue to work without affecting unrelated subscriptions or ViewModels.
6. Existing UI and internal state restoration behavior is preserved to the extent supported by the configured platform state-handling setup.
7. Orbit core/presentation usage does not introduce Compose UI dependencies into `:common-presentation` or a `:common-ui` dependency into the native iOS app.
8. No active Gradle dependency or framework export references `:multi-mvi`, and `settings.gradle.kts` no longer includes the module.
9. The `multi-mvi/` directory remains in the repository as inactive legacy source.
10. `README.md`, `AGENTS.md`, and `docs/architecture/mvi.md` describe the active Orbit architecture and no longer prescribe the retired helpers.
11. Android, Desktop/JVM, Compose iOS Simulator ARM64, and native iOS Simulator ARM64 builds/checks required for the migration are run; actual commands and results are reported.
12. Dedicated ViewModel regression tests are not required for this migration. Remove the three JVM ViewModel test files previously added for this migration and do not replace them; report any remaining verification gaps.

## Out of scope

- New user-facing features, screen redesigns, or navigation changes.
- Rewriting business logic or changing repository/data behavior.
- Replacing Metro or changing app startup/DI architecture without a demonstrated Orbit requirement.
- Removing or editing the retained `multi-mvi/` source files.
- Adding support for physical iOS devices or targets not currently configured.
- Adding Compose UI to the native SwiftUI app.

## Confirmed decisions

- Orbit MVI is the selected framework.
- The migration is complete, not a staged migration with an active compatibility adapter.
- The migration includes the native iOS bridges.
- Keep `multi-mvi/` source in the repository but remove the module from active Gradle configuration.
- Preserve existing product behavior and typed Swift-facing bridge usage.
- Dedicated ViewModel regression tests are not required for this migration; the three migration-specific test files are removed and not replaced.

## Remaining assumptions

- The `multi-mvi/` directory is retained unchanged as legacy reference, not kept as an included-but-unused Gradle module.
- Orbit’s state restoration facilities can preserve the existing state restoration behavior on the project’s configured targets; this must be verified during implementation.
- Existing native bridge API compatibility can be maintained while adapting its internal observation to Orbit.

## Related documents

- `docs/architecture/mvi.md`
- `docs/architecture/native-viewmodel-bridge.md`
- `docs/product/specs/common-presentation-module.md`
- `docs/product/specs/ios-native-common-ui-decoupling.md`
- `docs/product/specs/native-viewmodel-observation-cleanup.md`
- [`docs/product/decisions/orbit-mvi-selection.md`](../decisions/orbit-mvi-selection.md)
