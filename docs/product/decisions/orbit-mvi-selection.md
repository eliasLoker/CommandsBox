# Select Orbit MVI for CommandsBox

**Status:** Approved  
**Approval date:** 2026-12-07  
**Approver:** Product owner

## Context and problem

CommandsBox uses a custom `:multi-mvi` module for presentation state, UI-to-ViewModel events, ViewModel-to-UI effects, state restoration, and Compose collection. The project needs a multiplatform MVI framework that supports its configured Android, Desktop/JVM, and iOS Simulator ARM64 targets, including a native SwiftUI app whose presentation logic remains independent of `:common-ui`.

The framework should support an incremental conceptual migration from the existing ViewModel-oriented approach, preserve the current user behavior, and provide an established framework rather than expanding the custom tooling.

## Options considered

1. **Keep and continue expanding `:multi-mvi`.** This minimizes immediate dependency changes, but retains the ongoing maintenance responsibility for custom state, effects, persistence, and UI integration tooling.
2. **Orbit MVI.** A multiplatform state-management framework with separate core, ViewModel, Compose, and testing integrations. Its ViewModel/container approach is relatively close to the existing app structure.
3. **FlowMVI.** A multiplatform framework with a broader plugin and tooling feature set. It offers extensive capabilities but introduces more framework concepts and surface area than the migration requires.
4. **MVIKotlin.** A mature Store-based MVI framework with logging and time-travel tooling. It is flexible and UI-independent, but represents a larger conceptual shift from the current ViewModel-based presentation setup.

## Decision

Adopt **Orbit MVI** for active CommandsBox presentation logic. Migrate all active consumers, including Compose screens and native iOS bridges. Do not maintain an active compatibility adapter around `:multi-mvi` after migration.

Keep the `multi-mvi/` source directory in the repository as inactive legacy reference, but remove `:multi-mvi` from `settings.gradle.kts`, active dependencies, and framework exports.

## Consequences and trade-offs

- Shared presentation logic gains a maintained multiplatform MVI framework and its testing support.
- The migration can retain the existing ViewModel-oriented organization more closely than a Store-first rewrite.
- Compose-specific integration can remain in `:common-ui`, while presentation logic and native iOS bridge access remain independent of Compose UI.
- Existing typed contracts and the Swift-facing bridge facade must be maintained while their internal implementation changes.
- Orbit effect-delivery semantics and state restoration must be verified against the app’s multiple consumers and configured targets.
- Keeping the old source directory avoids deleting the prior implementation immediately, but it must be clearly documented as inactive to prevent accidental future use.
- This is an open-source dependency choice and cannot guarantee that Orbit will never be abandoned. Keeping framework usage behind CommandsBox’ own presentation and bridge boundaries limits future replacement cost.

## Date and owner approval

- **Date:** 2026-12-07
- **Owner approval:** The product owner selected Orbit MVI and approved the transition specification on 2026-12-07.

## Related specification

- [`docs/product/specs/orbit-mvi-transition.md`](../specs/orbit-mvi-transition.md)
