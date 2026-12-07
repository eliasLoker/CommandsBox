# Repository Guide

CommandsBox is a Kotlin Multiplatform app for storing and organizing CLI commands. Android, Desktop/JVM, and iOS Simulator ARM64 app integrations are configured; inspect module source sets before assuming target support. Treat source code as the current truth; do not assume planned features or platform support are implemented.

## Modules

- `:app-android`, `:app-desktop`, `:app-ios`, `:app-ios-native` — platform entry points and app setup.
- `:common-presentation` — shared ViewModels, presentation contracts, and presentation DI.
- `:common-ui` — shared Compose UI, navigation, and UI DI.
- `:data` — repositories and Room persistence; platform-specific database setup lives in source sets.
- `:common-resources` — shared Compose resources and localized strings.

The `multi-mvi/` directory is retained as inactive legacy source only. It is not
included in `settings.gradle.kts` and is not an active Gradle module. Do not use
its APIs or add new dependencies on it.

## Stack and Conventions

- Kotlin Multiplatform, Compose Multiplatform, Coroutines/Flow, Orbit MVI, Metro compile-time dependency injection, kotlinx.serialization, Room/SQLite, and Compose Navigation.
- Keep code in `commonMain` when its dependencies permit; follow existing platform source sets and module boundaries.
- Keep Orbit presentation logic in `:common-presentation`; keep Compose integration and navigation in `:common-ui`. The native SwiftUI app uses `:common-presentation` and its app-owned bridge, not `:common-ui`.
- Use the Gradle wrapper and `gradle/libs.versions.toml` for builds and dependency versions. Run relevant checks and report exactly what ran and its result.
- Before changing screens, ViewModels, or MVI, read [`docs/architecture/mvi.md`](docs/architecture/mvi.md) and inspect the current implementation, especially `HomeScreen` and `HomeViewModel`.

## Historical Documentation

- `docs/architecture/old-mvi.md` is retained only as a historical record of the retired custom MVI architecture. Do not read or follow it for implementation work unless a task explicitly asks about the old architecture.
- For current MVI guidance, use `docs/architecture/mvi.md`, which documents Orbit MVI.

## Documentation

- `docs/architecture/` contains engineering guidance; follow it for the relevant area.
- `docs/product/specs/` is for approved product specifications; `docs/product/decisions/` is for product decisions. Keep product documentation in English and distinguish decisions from assumptions.
