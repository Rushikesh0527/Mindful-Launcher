# AI Context — Mindful Launcher

Concise architectural map for AI coding agents so you can locate files and make changes without scanning the whole repository.

## Tech Stack
- **Language / UI**: Kotlin, Jetpack Compose, Material 3
- **DI**: Hilt (`@HiltAndroidApp`, `@HiltViewModel`, `@Singleton`)
- **Persistence**:
  - `PreferencesManager` (`FokusLauncherPreferencesDataStore`) — core launcher prefs
  - `GlobalSearchPreferences` (`global_search_preferences` DataStore) — Global Search & At a Glance prefs
  - `MindfulPauseManager` (`mindful_pause_preferences` DataStore) — Mindful Pause config & active request state
  - Room (`AppDatabase`) — hidden/renamed apps & legacy tables
- **SDK**: `minSdk = 26`, `targetSdk = 36`, `compileSdk = 37`, Gradle `9.7.0`, AGP `9.4.1`, JDK `21`

## Build & Install Commands
```bash
# Requires JDK 21 (e.g. ~/.local/share/mise/installs/java/21) & Android SDK in local.properties
JAVA_HOME=/home/rushi/.local/share/mise/installs/java/21 ./gradlew assembleDebug --no-daemon
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n io.github.luantak.fokuslauncher.debug/com.lu4p.fokuslauncher.MainActivity
```

## Package Map (`app/src/main/java/com/lu4p/fokuslauncher/`)
- `MainActivity.kt` — single-activity entry point (`HOME` + `LAUNCHER`)
- `ui/navigation/NavGraph.kt` — all routes (`Routes.*`), Home gesture handling (swipe up = drawer, swipe down = Global Search, swipe left/right side pages for Widgets / RSS Feed, two-finger swipes), `GlobalSearchScreen` & `RssFeedScreen` overlays, and top-level `MindfulPauseOverlay`.
- `ui/home/`
  - `HomeScreen.kt` — clock, date/battery, At a Glance, weather, extra widgets, favorite apps, centered bottom shortcut bar.
  - `HomeViewModel.kt` — Home state, favorites, bottom shortcuts (`editRightShortcuts`), widget actions.
- `ui/drawer/`
  - `AppDrawerScreen.kt` & `AppDrawerViewModel.kt` — minimal app drawer (categories & dot search removed).
- `search/` (Global Search + Mindful Pause backend)
  - `GlobalSearchModels.kt` — `GlobalSearchSettings`, `AiProviderType`, `WebSearchEngine`, `InstantToolResult`, `AiAnswerState`, `GlobalSearchContact`, `GlobalSearchFile`.
  - `GlobalSearchPreferences.kt` — DataStore for Global Search & `showAtAGlance`.
  - `InstantToolsEvaluator.kt` & `tools/` (`CalculatorUtils.kt`, `UnitConverterUtils.kt`) — calculator, unit converter, date/time, color `#RRGGBB`/`rgb()`, alarm/timer, URL detection.
  - `NetworkToolsRepository.kt` — live currency (`open.er-api.com`), dictionary (`dictionaryapi.dev`), AI (`Gemini` & `OpenAI-compatible` via `HttpURLConnection` + `org.json`).
  - `ContactsSearchRepository.kt` — `ContactsContract` search + Dial/SMS/WhatsApp intents.
  - `FilesSearchRepository.kt` — `MediaStore.Files` search + `ACTION_VIEW`.
  - `DeviceSettingsSearchRepository.kt` — curated Android `Settings.ACTION_*` catalog.
  - `MindfulPauseManager.kt` — DataStore-backed distracting app list + duration + `launchOrPause(...)` gate.
- `ui/search/`
  - `GlobalSearchScreen.kt` & `GlobalSearchViewModel.kt` — unified Global Search UI (resets query on open/dispose).
  - `MindfulPauseOverlay.kt` — breathing animation + countdown overlay before opening paused apps.
- `rss/` (RSS Feed backend)
  - `RssModels.kt`, `RssParser.kt`, `RssPreferences.kt`, `RssRepository.kt` — RSS 2.0 / Atom / OPML parser, DataStore prefs, offline cache, HTML feed auto-discovery.
- `ui/rss/`
  - `RssFeedScreen.kt` & `RssFeedViewModel.kt` — distraction-free RSS reader UI, source filter chips, bookmarks, reader preview sheet.
- `ui/settings/`
  - `SettingsScreen.kt` — main settings hub.
  - `GlobalSearchSettingsScreen.kt` & `GlobalSearchSettingsViewModel.kt` — Global Search toggles, "How to use" card, search engine, AI config.
  - `RssSettingsScreen.kt` — RSS Feed subscriptions, OPML import/export, reading & display toggles.
  - `MindfulPauseSettingsScreen.kt` — Mindful Pause toggle, duration chips, app picker.
  - `HomeWidgetsSettingsScreen.kt` — Home widgets & At a Glance toggle.
  - `EditShortcutsScreen.kt` — edit bottom shortcuts.
  - `GesturesSettingsScreen.kt` — swipe/double-tap/two-finger gesture targets (including `ShortcutTarget.GlobalSearch`).
  - `ConfigurationBackupRow.kt` & `data/backup/ConfigurationBackup.kt` — exports `mindful-launcher-configuration.json`.
- `res/values/strings.xml` & `app/src/debug/res/values/strings.xml` — app name (`Mindful Launcher`) and all UI strings.
- `res/drawable/ic_launcher_background.xml` & `ic_launcher_foreground.xml` — adaptive launcher icon.

## Conventions
- Keep `HomeViewModel` and `AppDrawerViewModel` constructor signatures stable if adding new features so existing unit tests don't break; inject new Hilt ViewModels directly into composables or `NavGraph` when appropriate.
- Run `GlobalSearchScreen` / `AppRepository` queries on `Dispatchers.IO` and avoid `imePadding()` on full-screen outer containers to keep animations smooth.
