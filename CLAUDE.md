# MicOn

Android app that makes English learners speak. The app asks a question out
loud, the user answers by voice, the app checks the answer and gives
feedback. First content: job interview English, CEFR B1. Version 1 is a
personal test build for the owner's phone (Android 10). No Play Store.

## Documents

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — modules, layers, classes, data flow.
- [docs/LESSON_FORMAT.md](docs/LESSON_FORMAT.md) — the lesson JSON format.
- [docs/PHASES.md](docs/PHASES.md) — phases, tasks, "done when" checklists, current status.

## Where things are built (important)

- **Dev server (this machine):** code is written here. Google's servers
  (`dl.google.com`, `maven.google.com`) are blocked by the network, so the
  Android SDK and Android libraries cannot be downloaded. Only the pure
  Kotlin `:domain` module builds here. Do not try to build `:app` here and
  do not look for mirrors or other ways around the block.
- **GitHub Actions:** every push to `main` runs
  `.github/workflows/build.yml`. It runs the unit tests, builds the APK,
  and publishes `MicOn.apk` and `build.log` on the repository's Releases
  page (release `latest`). If the build fails, only `build.log` is updated.
- **The phone:** the owner downloads `MicOn.apk` from the Releases page in
  the phone's browser and installs it. There is no Android Studio and no
  USB connection, so there are no live logs from the phone: errors must be
  shown on the screen.
- The repository is public. The build result can be read from here without
  a login: the GitHub API for the run status, and `build.log` on the release.
- All builds are signed with `debug.keystore` (a test key in the repo, not
  a secret), so a new APK installs over the old one and keeps its data.

Because `:app` cannot be compiled here: write Android code in small steps,
use only APIs you are sure about, and put as much logic as possible in
`:domain` where it is compiled and tested.

## Rules

- No paid services, no backend, no accounts, no ads, no analytics.
- Speech: Android's built-in `SpeechRecognizer` (prefer on-device or
  offline) and `TextToSpeech` only.
- All lesson content is original, stored as JSON in
  `app/src/main/assets/courses/`. No third-party copyrighted material.
  Adding a level or topic must need JSON files only.
- English-only user interface.
- Speech recognition, text-to-speech and answer checking stay behind the
  interfaces `SpeechToText`, `TextSpeaker`, `AnswerChecker`. The UI never
  uses the Android speech classes directly.
- `AnswerChecker` is pure Kotlin with unit tests.
- Layers: `ui` / `domain` / `data`. `ui` and `data` depend on `domain`, not
  on each other.
- Stack: Kotlin, Jetpack Compose, Material 3, single activity, Navigation
  Compose, MVVM (ViewModel + StateFlow), Room, kotlinx.serialization,
  coroutines, manual dependency injection (no Hilt), minSdk 26. Explain why
  before changing any of these.
- Keep it simple. Do not add features that are not in the current phase.
- The owner is new to Android. Explain Android-specific things briefly the
  first time they appear.

## How we work

- One phase at a time. Wait for approval before starting the next phase.
- Each phase ends with an app that builds and runs on the phone, plus a
  short test checklist for the owner.
- Commit after each working step and push. A push starts a build on GitHub.
- Update `docs/PHASES.md` when a task or a phase is finished.

## Commands

`domain/` is a complete Gradle build of its own (it has its own
`settings.gradle.kts`). The root build includes it with `includeBuild`.
Versions for both builds are in `gradle/libs.versions.toml`.

Dev server (PowerShell; JDK 21 is in `%USERPROFILE%\.jdks`, `JAVA_HOME` is set
for the user):

```powershell
.\gradlew.bat -p domain test                # unit tests of the pure Kotlin module
```

Never run Gradle from the root without `-p domain` here: the root build
needs the Android plugin from Google and fails.

GitHub Actions runs this (it also works on any PC that has the Android SDK):

```bash
./gradlew :domain:test assembleDebug        # unit tests, then the APK (app/build/outputs/apk/debug/)
```
