# Contributing to Mindful Launcher

Thank you for your interest in contributing to **Mindful Launcher**!

## Local Development Setup

1. Install **JDK 21** (configured in `gradle/gradle-daemon-jvm.properties`).
2. Install **Android SDK** (`platforms;android-37.0` and `build-tools;37.0.0`).
3. Create `local.properties` in the repo root (gitignored) with your SDK path:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
4. Build and run unit tests:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug --no-daemon
   ```

## Guidelines

- Keep the launcher minimal, fast, and privacy-respecting (no analytics or tracking SDKs).
- Follow existing Kotlin & Jetpack Compose Material 3 conventions, keeping `Dispatchers.IO` for disk/network work.
- Add unit tests under `app/src/test/java/` for new logic and run `./gradlew testDebugUnitTest` before opening a pull request.
- Do not commit `local.properties`, `signing.properties`, or `.keystore` files.
