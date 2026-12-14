# ALIUM Home Launcher

**ALIUM** (`com.alium.launcher`) is a native Android home launcher built in **Kotlin + Jetpack Compose + Material 3** featuring a **Spatial Liquid Glass** visual system (Black, Silver, and White aesthetic with conditional Android 12+ backdrop blur and automatic Battery Saver fallbacks).

## Implemented Features

- **Multi-Page Home Workspace**: Swipeable `HorizontalPager` with configurable grid columns/rows (`3x4` to `8x10`), infinite scroll wrap, 120Hz-smooth page transitions (`Slide`, `Zoom`, `Fade`, `Cube`, `Card Stack`, `Spatial Depth`), optional gyroscope spatial parallax, Home Lock, and Undo/Redo layout history.
- **Folders & Drag/Move Placement**: Drop one app onto another to fold into a Liquid Glass folder, open Grid/List folder modal with inline rename, glass tint customization, add/remove apps, and multi-page customizable Dock (`1–3` pages, `3–7` icons).
- **Complete App Drawer**: Vertical and Horizontal drawer modes, instant search filter, alphabetical sorting, A–Z fast-scroll sidebar, Frequently Used & Recently Installed strips, custom Category tabs, Hidden Apps manager, and real-time `LauncherApps.Callback` package reactivity.
- **Real Android Widgets**: Genuine `AppWidgetHost` / `AppWidgetManager` integration with provider preview list, bind permission flow, widget configure activity launching, live size updates, resize/reconfigure overlay, and widget ID lifecycle cleanup.
- **Notifications & Live Media Card**: Optional `NotificationListenerService` (never requested without clear explanation) providing live unread dots, numeric badges, custom badge tint/scale, per-app badge toggles, and an active media playback control card.
- **Icon Packs & Per-App Customization**: Discovery and `appfilter.xml` / `drawable.xml` parsing for Nova/ADW/Apex icon packs, custom gallery icon selection, adaptive icon shapes (`Squircle`, `Circle`, `Rounded Square`, `Teardrop`), monochrome silver/accent tinting, and custom labels.
- **Centralized Gesture & Search Engines**: Priority-ordered gesture engine (swipes, double-tap, pinch, two-finger swipes, per-icon swipe-up) plus unified search (ranked apps, `LauncherApps` shortcuts, math calculator, unit converter, permission-gated contacts, clearable history, and web search).
- **18 Settings Pages & SAF Backup/Restore**: Full Navigation Compose settings suite with immediate DataStore persistence, Reset to Defaults confirmation, and versioned JSON export/import with schema validation and automatic rollback on failure.

## Architecture

```text
MainActivity + SettingsScreenHost (Jetpack Compose + Material 3)
   ├── HomeScreen / AppDrawerScreen / UnifiedSearchOverlay / FolderModalSheet
   ├── HomeViewModel (StateFlow unidirectional UI state + one-shot events)
   ├── Domain Engines (Pure Kotlin)
   │     ├── GridEngine (collision-checked placement, move, resize)
   │     ├── GestureEngine (6-tier conflict-resolution priority table)
   │     └── SearchEngine (app ranking, math parser, unit converter)
   └── Data Layer (AppContainer manual DI)
         ├── AliumDatabase (Room v2 + explicit Migration 1->2)
         ├── SettingsRepository (DataStore Preferences)
         ├── AppRepository + IconCache (bounded LRU) + IconPackManager
         ├── AliumWidgetHostManager (AppWidgetHost)
         ├── NotificationBadgeRepository + AliumNotificationListenerService
         ├── SearchRepository (Contacts + Shortcuts + History)
         └── BackupManager (SAF JSON Export/Import + Snapshot Rollback)
```

## Build & Test Instructions

### Requirements
- JDK 17+
- Android SDK `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`

### Local CLI Commands
```bash
chmod +x gradlew
./gradlew testDebugUnitTest lintDebug assembleDebug
```

### Signed Release APK & AAB (GitHub Actions)
Configure these four repository secrets under **GitHub → Settings → Secrets and variables → Actions**:
- `KEYSTORE_BASE64`: base64-encoded `.jks` upload keystore
- `KEYSTORE_PASSWORD`: keystore store password
- `KEY_ALIAS`: key alias (e.g. `upload`)
- `KEY_PASSWORD`: key password

Pushing a tag such as `v1.0.0` (or running `workflow_dispatch`) triggers `.github/workflows/build.yml`, producing signed `ALIUM.apk` and `ALIUM.aab` artifacts and publishing a GitHub Release.

## Setting ALIUM as Default Home
Open **ALIUM → Set ALIUM as Default Home** (or **Settings → About ALIUM → Set ALIUM as Default Home**) and select **ALIUM** in Android's Default Home App chooser.
