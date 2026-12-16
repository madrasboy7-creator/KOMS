# KOMS

Native Kotlin Android application built with Jetpack Compose and Material 3.

## Project Structure

- `app/src/main/java/com/koms/app/`
  - `KomsApplication.kt` — Application entry point
  - `MainActivity.kt` — Main launcher activity
  - `core/` — Shared utilities, dependency injection, and networking foundations
  - `data/` — Local storage, remote data sources, and repository implementations
  - `domain/` — Domain models, repository interfaces, and use cases
  - `feature/` — Feature modules/screens (to be added per requirements)
  - `ui/` — Theme, reusable UI components, and navigation

## Build & Verification

On Windows:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest
```

On macOS/Linux:

```bash
./gradlew assembleDebug testDebugUnitTest
```

## GitHub Synchronization Policy

All Antigravity development sessions in this repository follow the mandatory post-task GitHub synchronization workflow defined in [AGENTS.md](./AGENTS.md) and enforced via `.agents/hooks.json`.
