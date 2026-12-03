# Architecture

MicOn is an Android app that makes English learners speak. The app asks a
question out loud, listens to the spoken answer, checks it, and gives
feedback.

## Android words used in this document

| Word | Meaning |
|---|---|
| APK | The app file that is installed on the phone. |
| Gradle | The build tool. `gradlew` is a script in the project that downloads the right Gradle version by itself. |
| Module | A part of the project that Gradle builds separately. |
| Activity | One app window. This app has only one; all screens are drawn inside it. |
| Jetpack Compose | Android's UI toolkit. A screen is a Kotlin function. |
| ViewModel | A class that holds the state of a screen and survives screen rotation. |
| StateFlow | A value that the UI can watch. When it changes, the screen redraws. |
| Room | Android's library for a local SQLite database. |
| Assets | Files packed into the APK unchanged. The lessons are assets. |
| Manifest | `AndroidManifest.xml`. It declares the app's activity and permissions. |
| Runtime permission | A permission the user must allow in a dialog, like the microphone. |
| minSdk | The oldest Android version the app supports. 26 = Android 8.0. |
| adb | The tool that installs apps and reads logs from a phone over USB. |

## Two machines

The code is written on one machine and built on another.

| | Dev server (where the code is written) | GitHub Actions (GitHub's build servers) |
|---|---|---|
| Can reach Google's servers | **No** (blocked by the network) | Yes |
| Android SDK | Cannot be installed | Already installed |
| Builds | Only the `:domain` module | Everything |
| Result | Unit tests of `:domain` | `MicOn.apk` on the Releases page |

Every push to `main` starts a build on GitHub
(`.github/workflows/build.yml`). The phone downloads the APK from the
repository's Releases page. No PC needs Android Studio.

The Android SDK and all Android libraries are downloaded from Google's
servers, so the Android part cannot be compiled on the dev server. This is
the main reason for the two modules below.

## Modules

```
MicOn/
  domain/   pure Kotlin. No Android code. Builds and tests on any machine.
  app/      the Android app. Builds only on GitHub.
```

`:app` depends on `:domain`. `:domain` depends on nothing in Android.

Why two modules instead of one:

- Everything in `:domain` can be compiled and unit-tested on the dev server
  before it is pushed.
- The compiler guarantees that the answer checker is pure Kotlin. Android
  code cannot be imported there by mistake.

`domain/` is a complete Gradle build of its own, with its own
`settings.gradle.kts`. The root build includes it (`includeBuild("domain")`),
and `:app` uses it under the name `com.micon:domain`. On the dev server only
the domain build runs (`gradlew -p domain test`), so nothing from Google
needs to be downloaded. Both builds read their versions from the same file,
`gradle/libs.versions.toml`.

## Layers

```
 ui      (app)     Compose screens + ViewModels
  |
  v
 domain  (domain)  models, interfaces, answer checker, lesson session
  ^
  |
 data    (app)     lesson files, Room database, Android speech services
```

- `ui` and `data` both depend on `domain`. They do not depend on each other.
- `ui` only sees interfaces from `domain`. It never sees `SpeechRecognizer`,
  Room, or JSON.

## Packages and main classes

### `:domain` — `com.micon.domain`

| Package | Classes | Job |
|---|---|---|
| `model` | `Course`, `CourseUnit`, `Lesson`, `Step` (`ListenStep`, `RepeatStep`, `AnswerStep`, `MiniStoryStep`), `SpokenQuestion`, `AnswerCheck`, `KeywordGroup` | The lesson data. Same shape as the JSON in [LESSON_FORMAT.md](LESSON_FORMAT.md). |
| `content` | `LessonParser`, `LessonValidator` | Turn JSON text into models. Check the rules of the lesson format. |
| `checker` | `AnswerChecker`, `KeywordAnswerChecker`, `TextNormalizer`, `CheckResult` | Check a transcript. |
| `speech` | `SpeechToText`, `TextSpeaker`, `SpeechEvent`, `SpeechError` | Interfaces for the speech services. |
| `session` | `LessonSession`, `SessionItem`, `SessionState`, `LessonPlayer`, `PlayerState` | `LessonSession`: the rules of one lesson run (current item, attempt count, when Continue unlocks). `LessonPlayer`: runs a lesson with the three interfaces (speak, listen, check). |
| `repo` | `CourseRepository`, `ProgressRepository`, `SettingsRepository` | Interfaces for loading lessons, saving progress, and saving settings. |
| `settings` | `SpeechSpeed` | The speech speeds the user can choose (very slow, slow, normal, fast). |
| `progress` | `CourseProgress`, `CourseOverview`, `LessonStatus` | The lock rule, and the course list as the home screen shows it. |

A `SessionItem` is one screen of a lesson. Listen, Repeat and Answer steps
are one item each. A mini-story step becomes several items: the story
first, then one item for each question.

### `:app` — `com.micon.app`

| Package | Classes | Job |
|---|---|---|
| (root) | `MainActivity`, `MicOnApp` (Application), `AppContainer` | App start and manual dependency injection. |
| `ui.navigation` | `AppNavHost`, routes | Navigation Compose. |
| `ui.home` | `HomeScreen`, `HomeViewModel` | Courses, units, lessons, and their status (locked, open, completed). |
| `ui.lesson` | `LessonScreen`, `LessonViewModel` | The lesson screen. Shows the state of the `LessonPlayer`. |
| `ui.settings` | `SettingsScreen`, `SettingsViewModel` | Speech speed, and a button to test the voice. |
| `ui.common` | `ProblemCard`, `VoiceProblemCard`, `openAppSettings` and similar | Cards for speech problems, and buttons that open the phone's Settings app. |
| `ui.theme` | Material 3 theme | Colors and type. |
| `data.content` | `AssetCourseRepository` | Reads `assets/courses/` and calls `LessonParser`. |
| `data.progress` | `AppDatabase`, `LessonProgressEntity`, `LessonProgressDao`, `RoomProgressRepository` | Saved progress in Room. |
| `data.settings` | `PrefsSettingsRepository` | Saved settings in SharedPreferences. |
| `data.speech` | `AndroidSpeechToText`, `AndroidTextSpeaker` | The built-in Android speech services. |

## The three replaceable interfaces

All three are in `:domain`. The UI uses only these.

```kotlin
interface TextSpeaker {
    /** Speaks the text and waits. True if it was spoken to the end. */
    suspend fun speak(text: String, options: SpeakOptions = SpeakOptions()): Boolean
    fun stop()
}

interface SpeechToText {
    /** Opens the microphone. The flow ends after Final or Error. */
    fun listen(languageTag: String): Flow<SpeechEvent>
    fun stop()
}

sealed interface SpeechEvent {
    data object Ready : SpeechEvent                       // microphone is open
    data class Partial(val text: String) : SpeechEvent    // live text while speaking
    data class Final(val alternatives: List<String>) : SpeechEvent
    data class Error(val error: SpeechError, val detail: String? = null) : SpeechEvent
}

enum class SpeechError { NOTHING_HEARD, NO_PERMISSION, NO_NETWORK, UNAVAILABLE, BUSY, OTHER }

interface AnswerChecker {
    suspend fun checkRepeat(alternatives: List<String>, target: String, minSimilarity: Double): CheckResult
    suspend fun checkAnswer(alternatives: List<String>, question: SpokenQuestion): CheckResult
}

data class CheckResult(
    val passed: Boolean,
    val transcript: String,        // the alternative that scored best
    val good: List<String>,        // labels (or words) that were found
    val missing: List<String>,     // labels (or words) that were not found
    val modelAnswer: String,
    val tooShort: Boolean = false, // failed because the answer had too few words
)
```

Notes:

- `AnswerChecker` is `suspend` so that a later AI checker (a network call)
  fits the same interface. The version 1 checker does no waiting.
- The recognizer often returns several possible transcripts
  (`alternatives`). The checker uses the one that scores best.
- To replace a part later: write a new class for the interface and change
  one line in `AppContainer`.

## Data flow of one speaking step

```
LessonScreen  <-- StateFlow<LessonUiState> --  LessonViewModel
     |  user taps                                   |
     +--------------------------------------------->|  starts / cancels
                                                    v
                                               LessonPlayer  (domain)
                                                |    |    |    |
                                      TextSpeaker    |    |    LessonSession
                                          SpeechToText    AnswerChecker
```

`LessonPlayer` (in `:domain`) does the work of one step. It is unit-tested
with fake speech services. `LessonViewModel` only starts and cancels the
player's actions and passes the player's state to the screen.

1. `LessonPlayer.play()` takes the current item from `LessonSession`.
2. It calls `TextSpeaker.speak(question)`. The screen shows the text.
3. When the speech is finished, it calls `SpeechToText.listen()`. The
   microphone opens only now, so the app does not record its own voice.
4. `Partial` events update the live transcript on the screen.
5. On `Final`, it calls `AnswerChecker`. On `Error`, the screen shows what
   went wrong and a "Try again" button. An error is not an attempt.
6. It gives the `CheckResult` to `LessonSession`, which counts the attempt
   and decides if Continue is unlocked.
7. The screen shows the feedback: transcript, good, missing, model answer
   (text and a button to hear it).
8. The user taps "Try again" (back to 2) or "Continue" (next step).

`PlayerState.activity` for a speaking step moves through these values:

```
SPEAKING -> OPENING_MIC -> LISTENING -> CHECKING -> IDLE (feedback is shown)
                                                      |
                              Try again: back to SPEAKING
                              Continue (if unlocked): next step
```

When the user taps a button while something is running, the ViewModel
cancels the running action and waits until it has ended before it starts
the next one. So the app never speaks and listens at the same time.

### The Continue rule

Lives in `LessonSession`, with unit tests:

- Listen step: Continue unlocks when the audio has played once.
- Repeat, Answer, Mini-story question: Continue unlocks when the answer
  **passes**, or after **3** failed attempts.
- Only a spoken answer with a transcript counts as an attempt.

## Answer checking

Pure Kotlin, in `:domain`. Details and examples are in
[LESSON_FORMAT.md](LESSON_FORMAT.md).

- `TextNormalizer`: lowercase, remove punctuation, make short forms long
  (`I'm` -> `i am`), turn digits 0-99 into words.
- Repeat: similarity = (words of the target sentence found in the
  transcript, in order) / (words in the target sentence).
- Answer and mini-story: keyword groups, `minGroups`, `minWords`. An answer
  very close to a model answer also passes.

## Speech on Android

The test phone has **Android 10** (API 29). This decides what is possible.

### Speech recognition (`AndroidSpeechToText`)

- Uses `android.speech.SpeechRecognizer`. On most phones the Google app
  provides this service.
- The app asks the recognizer to **prefer offline** recognition (on the
  phone). This works without internet only if the English offline speech
  pack is downloaded in the Google app.
- If offline recognition fails before the user has spoken, the app starts
  listening again without that wish, and the recognizer uses the internet.
  It then stays in that mode until the app is restarted.
- Android 12 and newer also have a separate on-device recognizer. The app
  does not use it yet: it cannot be tested on the Android 10 test phone.
- The app itself does not need the internet permission. The recognition
  service makes its own connection.
- The recognizer's error codes are mapped to `SpeechError`.
- Needs the microphone permission (`RECORD_AUDIO`). It is a runtime
  permission, so the app asks for it the first time.

### Text-to-speech (`AndroidTextSpeaker`)

- Uses `android.speech.tts.TextToSpeech` with an English voice.
- `speak()` waits for the "utterance done" callback, so the ViewModel knows
  when to open the microphone.
- Speech speed comes from the settings. `LessonPlayer` reads it before
  every sentence, so a change is used at once.
- Dialogue speakers get a slightly different pitch.
- If the engine does not start or has no English voice, `speak()` returns
  false and the engine is closed. The next `speak()` starts a new one, so
  the app can speak again after the user has fixed the phone's settings.

### When speech does not work

The phone has no log we can read, so every problem is shown on the screen
as a card (`ProblemCard`): what happened, what to do, and sometimes a
button that opens the right screen of the phone's Settings app.

| Problem | What the card offers |
|---|---|
| Microphone not allowed | Button: the app's page in Settings (Permissions). The permission is checked again when the app comes back to the front. |
| No internet (`NO_NETWORK`) | Turn on Wi-Fi or mobile data; how to download offline recognition. |
| Nothing heard (`NOTHING_HEARD`) | Try again. It does not count as an attempt. |
| No speech recognizer (`UNAVAILABLE`) | Button: the Google app's page in Settings. |
| App cannot speak (no engine or no English voice) | Button: the phone's text-to-speech settings. The text stays on the screen, so the lesson can go on. |

A recognizer problem is never an attempt, so it never unlocks Continue.

### What the phone needs

- The Google app (for speech recognition), with the English offline speech
  pack for use without internet.
- A text-to-speech engine with an English voice (normally "Speech Services
  by Google").

## Lesson content (`data.content`)

- `AssetCourseRepository` lists `assets/courses/`, reads each `course.json`,
  and loads a lesson file when the lesson is opened.
- Parsing and validation are done by `LessonParser` and `LessonValidator`
  in `:domain`, so a unit test can check every lesson file on any machine.
- JSON library: kotlinx.serialization. The step `type` field selects the
  step class.

## Progress (`data.progress`)

One Room table, `lesson_progress`, with one row for each completed lesson:

| Column | Meaning |
|---|---|
| `courseId`, `lessonId` | Primary key. |
| `completedAt` | Time of the first completion. |

No row means the lesson is not completed. `LessonViewModel` writes the row
when the last step of a lesson is done.

Lock rule (calculated, not stored; `CourseProgress` in `:domain`, with unit
tests): the first lesson of a course is open. Every other lesson opens when
the lesson before it is completed. The order is the order in `course.json`,
across all units.

The home screen watches the table. When a lesson is completed, the list
updates by itself.

## Settings (`data.settings`)

One setting: the speech speed. It is stored with SharedPreferences,
Android's built-in storage for a few small values (a small file in the
app's private folder). It is kept when the app is closed or updated.

## Navigation (`ui.navigation`)

Three routes: `home`, `lesson/{courseId}/{lessonId}` and `settings`. The
phone's Back button returns to the home screen, and so do the Close button
of a lesson and the Back button of the settings.
Leaving a lesson stops the speech and closes the microphone. A lesson that
is left before its end is not saved; it starts from step 1 next time.

## Dependency injection

Manual, no library. `AppContainer` is created once in `MicOnApp` and holds
the single instances:

```kotlin
class AppContainer(context: Context) {
    val textSpeaker: TextSpeaker = AndroidTextSpeaker(context)
    val speechToText: SpeechToText = AndroidSpeechToText(context)
    val answerChecker: AnswerChecker = KeywordAnswerChecker()
    val courseRepository: CourseRepository = AssetCourseRepository(context.assets)
    val progressRepository: ProgressRepository = RoomProgressRepository(...)
    val settingsRepository: SettingsRepository = PrefsSettingsRepository(context)
}
```

Each ViewModel gets what it needs from the container through a small
factory.

## Technology

As in the project brief: Kotlin, Jetpack Compose, Material 3, single
activity, Navigation Compose, MVVM with ViewModel and StateFlow, Room,
kotlinx.serialization, coroutines, manual dependency injection, minSdk 26.

Exact versions are fixed in `gradle/libs.versions.toml` when the project is
created (Phase 0). The dev server and the GitHub build both use JDK 21.

### Differences from the brief

| Change | Why |
|---|---|
| Two Gradle modules (`:domain`, `:app`) instead of one | The dev server cannot build Android code. See "Two machines". |
| `AnswerChecker` functions are `suspend` | So an AI service can replace it later without changing the UI. |
| `LessonSession` class in `:domain` | The Continue rule and the attempt count can be unit-tested on the dev server. |
| Settings are in SharedPreferences, not in Room | It is one small value. A new Room table would need a database migration, and a mistake there would crash the app on a phone where we cannot read logs. SharedPreferences is part of Android, so no new library. |
