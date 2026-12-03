# Phases

One phase at a time. Each phase ends with an app that builds and runs on the
phone, and a short test checklist.

## How every phase works

1. Claude writes the code on the dev server, runs the `:domain` unit tests
   there, commits, and pushes.
2. GitHub builds the app (about 5 to 10 minutes) and puts `MicOn.apk` on the
   repository's Releases page.
3. You download `MicOn.apk` on the phone and install it (steps below).
4. You go through the phase's test checklist.
5. If something is wrong, describe what happened or send a screenshot.
   Claude fixes it and pushes again.
6. When the checklist is done, the phase is marked finished here.

The dev server cannot compile the Android part (see
[ARCHITECTURE.md](ARCHITECTURE.md), "Two machines"). So the first build of
new Android code happens on GitHub, and small build errors are normal. A
failed build does not replace the last working APK.

## Decisions so far

| Question | Decision |
|---|---|
| Where is the app built? | On GitHub (GitHub Actions), after every push. No Android Studio on any PC. |
| How does it get to the phone? | Download `MicOn.apk` from the Releases page in the phone's browser. |
| Test phone | Android 10. No separate on-device recognizer; the app asks for offline recognition and falls back to the internet. |
| When does Continue unlock? | When the answer passes, or after 3 failed attempts. |
| Tools on the dev server | JDK 21 only. The Android SDK cannot be downloaded there. |

---

## Phase 0 — Setup

Status: **in progress**

Tasks:

- [x] Check the dev server (Java, Android SDK, adb, phone).
- [x] Ask questions about the requirements.
- [x] Install JDK 21 on the dev server and prove that a pure Kotlin build
      with unit tests works there.
- [x] Write `CLAUDE.md`, `docs/ARCHITECTURE.md`, `docs/LESSON_FORMAT.md`,
      `docs/PHASES.md`.
- [x] You approve the plan.
- [x] Create the project skeleton: Gradle wrapper, version list, `.gitignore`,
      `:domain` with one small test, `:app` with one screen that shows "MicOn".
- [x] Set up the build on GitHub (`.github/workflows/build.yml`).
- [ ] The build on GitHub succeeds.
- [ ] Install the empty app on the phone.

Done when:

- [x] `gradlew -p domain test` passes on the dev server.
- [ ] The build on GitHub is green and `MicOn.apk` is on the Releases page.
- [ ] The app opens on the phone and shows "MicOn".

### Installing the app on the phone

One time:

1. Open the Chrome browser on the phone and sign in to github.com with the
   account that owns the repository. (The repository is private, so the
   download only works when you are signed in.)

Every new build:

1. In Chrome on the phone, open
   `https://github.com/Majid-Kia/MicOn/releases`.
2. Under "Latest build", check that the text says "Build OK" and shows a
   new time. Then tap `MicOn.apk` to download it.
3. Open the downloaded file. The first time, Android asks if Chrome may
   install apps: tap "Settings", turn on "Allow from this source", and go
   back.
4. Tap "Install" (or "Update"). If Google Play Protect shows a warning, tap
   "Install anyway". The app is not from the Play Store, so this is normal.

To see if a build is still running, open the "Actions" tab of the
repository. A yellow circle means it is running, a green check means it is
finished, a red cross means it failed.

### Phase 0 test checklist (for you)

- [ ] The Releases page shows "Build OK" and a file `MicOn.apk`.
- [ ] The app installs and opens on the phone.
- [ ] The screen shows the word "MicOn" in the middle.


---

## Phase 1 — Speaking prototype

Status: **domain part done; the Android part waits for the Phase 0 test**

One hard-coded question. The app speaks, listens, and shows the transcript.

Tasks:

- [x] `TextSpeaker` and `SpeechToText` interfaces in `:domain`.
- [ ] `AndroidTextSpeaker` (built-in text-to-speech).
- [ ] `AndroidSpeechToText` (built-in speech recognizer, prefer offline).
- [ ] Ask for the microphone permission.
- [ ] One screen: the question text, a Start button, the live transcript,
      the final transcript, a plain error message.
- [ ] `AppContainer` for manual dependency injection.

Done when (test on the phone):

- [ ] The app speaks the question and shows its text.
- [ ] The microphone opens after the question is finished, not before.
- [ ] The first time, Android asks for the microphone permission.
- [ ] What you say appears as text.
- [ ] If you deny the permission, the app shows a message and does not crash.
- [ ] If you say nothing, the app shows a message and you can try again.
- [ ] Test once in airplane mode and note the result. This tells us if
      offline recognition works on your phone.

---

## Phase 2 — Lesson engine

Status: **domain part done (70 unit tests); the Android part is not started**

The domain part was written early, before the first Android build. It
needs no phone and is fully tested on the dev server.

Load a lesson from JSON. All four step types, answer checking, feedback,
retry.

Tasks:

- [x] Lesson models, `LessonParser`, `LessonValidator`, with unit tests.
- [x] `TextNormalizer` and `KeywordAnswerChecker`, with unit tests.
- [x] `LessonSession` (step order, attempts, Continue rule), with unit tests.
- [x] The example lesson from [LESSON_FORMAT.md](LESSON_FORMAT.md) in the
      assets, and a unit test that validates every lesson file.
- [ ] `AssetCourseRepository`.
- [ ] Lesson screen for Listen, Repeat, Answer, Mini-story.
- [ ] Feedback: transcript, good, missing, model answer as text and audio.
- [ ] Try again / Continue, and a "lesson finished" screen.

Done when:

- [ ] All `:domain` unit tests pass on the dev server.
- [ ] You can play the example lesson from the first step to the last.
- [ ] Listen: the dialogue plays, and you can replay it.
- [ ] Repeat: a correct repeat passes; a wrong sentence fails and shows the
      missing words.
- [ ] Answer: a good answer passes; a short or off-topic answer fails and
      shows what is missing.
- [ ] Mini-story: the story plays, then every question is asked in order.
- [ ] Continue stays locked until the answer passes or you have tried 3 times.
- [ ] The model answer is shown and you can hear it.
- [ ] Changing only the JSON file changes the lesson.

---

## Phase 3 — Content

Status: not started

The full B1 job interview course as JSON.

Tasks:

- [ ] You provide the lesson texts.
- [ ] Agree on the list of units and lessons.
- [ ] Turn the texts into JSON files (`course.json` + lesson files).
- [x] Unit test that validates every lesson file (done in Phase 2:
      `CourseContentTest`).
- [ ] Tune keyword checks with the results of your real tests.

Done when:

- [ ] All lessons are in the assets and the validation test passes.
- [ ] You have played every lesson once on the phone.
- [ ] Answers that were marked wrong but were correct are fixed.

---

## Phase 4 — Structure and progress

Status: not started

Tasks:

- [ ] Home screen with the course, its units and lessons.
- [ ] Navigation between home and lesson.
- [ ] Room database for progress.
- [ ] Mark a lesson completed when its last step is done.
- [ ] Locked and unlocked lessons.

Done when:

- [ ] The home screen shows all units and lessons in order.
- [ ] Only the first lesson is open on a fresh install.
- [ ] Finishing a lesson unlocks the next one.
- [ ] A locked lesson cannot be opened.
- [ ] Progress is still there after closing and reopening the app.

---

## Phase 5 — Polish

Status: not started

Tasks:

- [ ] Settings screen: speech speed, saved between app starts.
- [ ] Clear messages and a way forward for: no microphone permission, no
      network, nothing heard, no speech recognizer on the phone, no English
      voice.
- [ ] Fixes from your daily use.

Done when:

- [ ] Changing the speech speed changes the voice, and the setting is kept.
- [ ] Each error above shows a clear message and the app does not crash or
      get stuck.
- [ ] Your list of daily-use problems is empty or moved to "later".

---

## Phase 6 — Later, not now

Publishing, more levels (A1 to C1), more topics, optional AI feedback.
No tasks yet.
