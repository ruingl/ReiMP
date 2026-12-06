---
trigger: always_on
description: Strict Material 3 Expressive UI and Jetpack Compose architecture standards for ReiMP.
---

# Material 3 Expressive UI & Compose Standards

Follow these strict rules whenever authoring or modifying any Android Jetpack Compose UI in this workspace:

## 1. Material 3 Expressive Theme & Motion
- **Always use `MaterialExpressiveTheme`** as the root theme wrapper (instead of a generic `MaterialTheme` without expressive tokens) whenever Material 3 `1.4.0+` / `1.5.0` expressive APIs are available in the project.
- **Always use `MotionScheme.expressive()`** for spring-based physics and spatial/effects animations (`MaterialTheme.motionScheme.defaultSpatialSpec()`, `fastSpatialSpec()`, `slowSpatialSpec()`, `defaultEffectsSpec()`). Avoid rigid linear or generic tween easing for layout, shape morphing, or interactive state transitions unless specifically animating a continuous phase (such as a progress wave).
- Derive dynamic tonal color palettes from media artwork or system dynamic color, maintaining high contrast on expressive containers (`primaryContainer`, `secondaryContainer`, `tertiaryContainer`, and tonal `surfaceContainer*` layers).

## 2. Prefer Material 3 Expressive Components
- Prefer expressive, tactile Material 3 Expressive components over generic flat layouts or legacy M2/M3 defaults:
  - **`FloatingToolbar`** (horizontal/vertical docked or floating expressive action bars) instead of flat bottom toolbars where appropriate.
  - **`SplitButtonLayout`** for primary actions paired with secondary/source selectors (e.g., Download + Download Source dropdown).
  - **Wavy progress indicators** (`LinearWavyProgressIndicator`, `CircularWavyProgressIndicator`, or expressive wavy playback seekbars) for active media playback and determinate/indeterminate loading states.
  - **Shape-morphing toggles & buttons** (`ToggleButton`, `IconToggleButton`, morphing Play/Pause controls that transition corner shapes with expressive spring specs).
  - **Emphasized typography** (`display*Emphasized`, `headline*Emphasized`, `title*Emphasized`, `label*Emphasized` or high-contrast expressive weight/tracking hierarchy) to establish clear visual hierarchy.
  - **Expressive container shapes** (generous squircles, pill buttons, and clear grouping via `surfaceContainer*` elevation tiers).

## 3. Unidirectional Data Flow (UDF) & Previews
- **Strictly follow Unidirectional Data Flow (UDF):**
  - State flows down via immutable UI state models (`UiState` data classes / `StateFlow`).
  - Events flow up via explicit lambda callbacks (`onPlayTrack`, `onSeekTo`, `onSelectDownloadSource`, etc.).
- **Keep screen and component composables stateless:**
  - Never pass a `ViewModel` directly into reusable UI composables or leaf screens. Use a thin route/host composable to collect `StateFlow` state from the `ViewModel` and delegate rendering to a pure stateless screen composable.
  - Accept a `modifier: Modifier = Modifier` parameter on reusable composables.
- **Provide `@Preview` functions for every screen:**
  - Every screen composable must include at least one `@Preview` composable (with representative sample data and wrapped in the app's expressive theme) so it can be inspected independently in Android Studio previews.
