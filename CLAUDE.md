# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

FlipTimer (翻转计时) is an Android app that uses the phone's accelerometer to detect physical flipping gestures. Placing the phone face-down starts a timer; flipping it face-up stops it. The app runs as a foreground service to maintain timing across screen-off and app backgrounding.

## Build & Run

```bash
# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# Install on connected device
./gradlew installDebug

# Clean build
./gradlew clean

# Run lint checks
./gradlew lint
```

No test suite exists yet. To add tests, use `./gradlew test` for unit tests and `./gradlew connectedAndroidTest` for instrumented tests.

## Tech Stack

- **Language**: Kotlin 1.9.20, JVM target 17
- **Build**: Gradle 8.5, AGP 8.1.4
- **UI**: Jetpack Compose with Material3 (BOM 2023.10.01), Compose Compiler 1.5.4
- **DI**: Hilt 2.48.1 (kapt, not KSP)
- **Database**: Room 2.6.0
- **Async**: Kotlin Coroutines + Flow
- **Min SDK**: 26 (Android 8.0), Target/Compile SDK: 34

## Architecture

The app follows a layered architecture with Hilt wiring everything together:

```
ui/          → Compose UI + ViewModel (MainScreen, HistoryScreen, MainViewModel, HistoryViewModel)
service/     → Foreground service (TimerService) — the core runtime
domain/      → Business logic (TimerManager, OrientationDetector, FeedbackManager)
data/        → Room database + repository (AppDatabase, TimerRepository)
di/          → Hilt modules (AppModule)
util/        → TimeFormatter, DateAggregator, SvgExporter, CsvExporter
```

### Key Data Flow

1. **OrientationDetector** reads the accelerometer at 5Hz, applies a low-pass filter (α=0.2), normalizes the Z-axis, and emits `DeviceOrientation` events only after the orientation is stable for 500ms with 1.5s debounce between flips.

2. **TimerService** (foreground service) collects orientation events and drives the timer lifecycle:
   - `FACE_DOWN` → inserts a `pending` record via TimerRepository, starts TimerManager
   - `FACE_UP` → stops TimerManager, marks record as `completed`
   - On service destroy → marks any `pending` record as `interrupted`

3. **TimerManager** tracks elapsed time using `SystemClock.elapsedRealtime()` (immune to wall-clock changes) and exposes `elapsedMs` as a StateFlow updated every second.

4. **MainViewModel** polls `TimerService.getInstanceState()` every 1s (static companion access, not bound service) and collects Room Flows for records and stats.

5. **MainScreen** renders the UI reactively from `MainUiState`.

### TimeRecordEntity Status Lifecycle

`pending` → `completed` (normal flip-up) or `interrupted` (service killed/crashed). On app startup, any leftover `pending` records are marked `interrupted`.

### Service ↔ ViewModel Communication

The service exposes state via a static `companion object` (`TimerService.getInstanceState()`) rather than bound service or shared flows. The ViewModel polls this every second. This is a deliberate simplification — if you need real-time event passing, consider using the existing `_flipEvents: MutableSharedFlow` on the service.

## Permissions

The app requires four permissions for its core functionality:
- `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` — 计时前台服务（Android 14+ 需声明类型）
- `WAKE_LOCK` — 灭屏保持 CPU 运行
- `POST_NOTIFICATIONS` — Android 13+ 通知权限（运行时申请）

## Key Implementation Details

- **WakeLock**: TimerService acquires a `PARTIAL_WAKE_LOCK` with a 4-hour timeout when timing starts, releases on stop. The tag is `"FlipTimer:WakeLock"`.
- **Notification**: Uses `IMPORTANCE_LOW` channel. The notification shows elapsed time (updated every second) and includes a "停止服务" action button.
- **Database**: Single table `time_record` in `flip_timer.db`, version 1, no migrations yet.
- **Theme**: iOS-style color palette (`IOSColors` object) — primary blue `#007AFF`, background `#F2F2F7`, red `#FF3B30`, green `#34C759`.
- **Pocket protection**: `OrientationDetector` applies two constraints before emitting `FACE_DOWN`:
  1. XY plane magnitude must be < 3.5 m/s² (phone must be roughly horizontal, not sideways in pocket)
  2. `FACE_DOWN` must transition from `FACE_UP` or `UNKNOWN` state (no random pocket triggers)
- **History screen UI (v3.1)**: iOS design language with:
  - `SegmentedControl` (今天/本周/本月) — `PeriodTab` enum
  - Stats section: stacked layout — 56sp duration (monospace, full-width) + 18sp count/interrupt row
  - Hourly distribution: 24-bar chart (`HourlyBucket`) shown when a heatmap day is selected
  - Weekly trend: 7-day mini bar chart (`DayTrend`)
  - Heatmap: 12-week grid with iOS green gradient (`Heat0..Heat4`)
  - Record list: iOS Inset Grouped style (rounded cards, 0.5dp dividers, circular icons)
- **Data aggregation**: `DateAggregator` (object/singleton) provides `aggregateByDate`, `aggregateByHour`, `generateDayTrend`, `generateHeatmap`, `filterByPeriod`, `getPeriodStats` — all computed in Kotlin from raw Room records.

## Conventions

- Code comments are in Chinese (中文注释) — follow this pattern for new code.
- The project uses `kapt` for Hilt and Room annotation processing (not KSP).
- Compose screens use `hiltViewModel()` for DI injection.
- All timestamps are Unix epoch milliseconds (`System.currentTimeMillis()` or `SystemClock.elapsedRealtime()`).
