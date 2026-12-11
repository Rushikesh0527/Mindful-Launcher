# Mindful Launcher

A calm, minimal, fast Android launcher designed to reduce screen distractions while giving you instant access to apps, contacts, files, instant tools, AI answers, and your favorite RSS feeds.

![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)

---

## Features

### 1. Minimal Home Screen
- **Distraction-Free Typography & Layout**: Large clock, date, battery status, optional weather (via Open-Meteo, no API key required), favorite apps, and customizable alignments/fonts.
- **Centered Bottom Shortcut Bar**: Quick-launch icons pinned at the bottom center (Dialer, Global Search, RSS Feed, Widget Page, or any app/shortcut).
- **At a Glance & Built-in Widgets**: Optional greeting and live weather summary right under the date, plus built-in **World Clocks**, **Countdown**, **Notes** (Markdown-capable), **Pomodoro**, **Media Controls**, **Screen Time**, and a swipeable **Widget Page** for any Android home-screen widget.
- **Appearance & Icon Packs**: AMOLED black or photo wallpaper modes, custom `.ttf`/`.otf` font import, glow & color styles, and optional [Arcticons](https://arcticons.com/) icon pack integration.

### 2. Global Search (Swipe Down)
Swipe **down** on the Home screen (or bind it to any gesture in **Settings → Gestures**) to open **Global Search** with a fresh input every time:
- **Apps**: Instant fuzzy/prefix matching across installed apps, Work Profile, and Private Space.
- **Contacts**: Search contacts and tap to **Call**, **SMS**, or **WhatsApp**.
- **Files**: Search documents, images, audio, and downloads on your device.
- **Device Settings**: Toggle **Setting search** in **Settings → Global Search** to jump straight to Wi-Fi, Bluetooth, Display, Battery, Developer Options, etc.
- **Websites & Web Search**: Type any domain (`github.com`) to open directly, or search with Google, DuckDuckGo, Perplexity, Brave, or YouTube.
- **AI Answers**: Ask any question and tap **Ask AI** for a concise inline answer (supports **Google Gemini** and **OpenAI-compatible** endpoints).
- **Instant Tools**:
  - **Calculator**: `250 * 1.18`, `(12 + 8) / 4`
  - **Unit Converter**: `10 km to miles`, `72 kg to lbs`, `100 f to c`
  - **Currency Converter**: `100 usd to inr` (live rates, no API key required)
  - **Date & Time**: `45 days from today`, `today + 2 weeks`, `now`
  - **Color Visualizer**: `#FF5733`, `rgb(255, 87, 51)`
  - **Alarms & Timers**: `alarm 7:30 am`, `timer 15 min`
  - **Dictionary**: `define lucid`

### 3. RSS Feed (Gesture-Activated)
Stay informed without algorithmic feeds:
- **Bind to Any Gesture**: Open **Settings → Gestures** and assign **RSS Feed** to **Swipe Left**, **Swipe Right** (slides in smoothly as a side page), or any **Two-Finger Swipe** (Up / Down / Left / Right), or pin it to a bottom shortcut.
- **RSS 2.0, Atom & Auto-Discovery**: Paste a feed URL or any website URL — Mindful Launcher automatically discovers `<link rel="alternate">` RSS/Atom feeds.
- **OPML Import / Export**: Bring existing subscriptions in or export them as `mindful-feeds.opml` in **Settings → RSS Feed**.
- **Distraction-Free Reading**: Filter by source or **Saved** bookmarks, search headlines, toggle plain-text summaries, hide read articles, or preview articles in an in-app bottom sheet before opening in your browser.
- **Offline Cache**: Cached articles load instantly when you open the feed.

### 4. Mindful Pause (Take a Breath)
Break habitual app opening on distracting apps (inspired by *One Sec*):
1. Go to **Settings → Mindful Pause**.
2. Enable **Mindful Pause** and choose a pause duration (`3s`–`30s`).
3. Select distracting apps (e.g., Instagram, YouTube, X).
4. Whenever you launch those apps from Home, the App Drawer, Global Search, or a gesture, a calm breathing screen with a countdown appears before letting you continue or return.

### 5. App Drawer, Profiles & Backups
- **App Drawer**: Instant keyboard/dot search, custom categories, alphabetical or usage sorting, hide/rename apps, Work Profile and Android 15+ **Private Space** support.
- **Configuration Backup & Restore**: Export/import your setup (preferences, favorites, shortcuts, categories, custom fonts) as `mindful-launcher-configuration.json` in **Settings**.

---

## Default & Customizable Gestures

| Gesture | Action |
| :--- | :--- |
| **Swipe Up** | Open App Drawer |
| **Swipe Down** | Open Global Search |
| **Swipe Left / Right** | Customizable in **Settings → Gestures** (App, Shortcut, Widget Page, Global Search, or **RSS Feed**) |
| **Two-Finger Swipe (Up / Down / Left / Right)** | Customizable in **Settings → Gestures** |
| **Double-Tap Empty Space** | Optional Screen Lock (via Accessibility Service) or launch an app |
| **Long-Press Home** | Edit Home screen & open Launcher Settings |

---

## Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3
- **Architecture & DI**: MVVM + Hilt (`@HiltAndroidApp`, `@HiltViewModel`, `@Singleton`)
- **Persistence**: Jetpack DataStore (Preferences) & Room (`AppDatabase`)
- **Zero Heavy Network Bloat**: Weather, Currency, Dictionary, AI Answers, and RSS/Atom parsing run directly on `HttpURLConnection`, `org.json`, and standard XML DOM parsing on `Dispatchers.IO`.
- **SDK Targets**: `minSdk = 26` (Android 8.0), `targetSdk = 36`, `compileSdk = 37`

---

## Build From Source

### Prerequisites
- **JDK 21** (required by `gradle/gradle-daemon-jvm.properties`)
- **Android SDK** with Platform 37 (`platforms;android-37.0`) and Build-Tools 37 (`build-tools;37.0.0`)

### Commands

```bash
# Run unit tests
./gradlew testDebugUnitTest --no-daemon

# Build debug APK
./gradlew assembleDebug --no-daemon

# Install & launch on a connected USB debugging device
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n io.github.luantak.fokuslauncher.debug/com.lu4p.fokuslauncher.MainActivity
```

---

## Permissions & Privacy

Mindful Launcher asks only for permissions needed by the features you turn on:
- **Internet**: Weather (Open-Meteo), Currency/Dictionary tools, optional AI Answers, and subscribed RSS feeds.
- **Location (Optional)**: Local weather on the home screen.
- **Contacts / Storage (Optional)**: Only requested if you enable Contacts or Files in **Global Search**.
- **Accessibility Service (Optional)**: Only used for double-tap screen lock and returning home after a long lock; never reads other apps' screen content.

---

## Attribution & License

Mindful Launcher is built upon [Fokus Launcher](https://github.com/luantak/FokusLauncher) by Paul Scheduikat and contributors (see [AUTHORS](AUTHORS)).

Licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) for details.
