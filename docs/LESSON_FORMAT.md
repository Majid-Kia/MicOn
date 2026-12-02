# Lesson format

All lesson content is JSON in the app's assets. Adding a level or a topic
means adding files here. No code changes.

("Assets" are files that are packed into the app unchanged. The app reads
them at run time.)

## Folders

```
app/src/main/assets/courses/
  b1-job-interview/                 <- one folder per course
    course.json                     <- course info, units, lesson order
    lessons/
      u01-l01-tell-me-about-yourself.json
      u01-l02-....json
```

- The app finds courses by itself: every folder in `courses/` that contains
  a `course.json` is a course. There is no central list to edit.
- A lesson file is named `<lesson id>.json`.
- Use lowercase letters, digits and `-` in ids.
- Do not rename ids after you start using the app. Saved progress is stored
  by course id + lesson id.

## course.json

```json
{
  "formatVersion": 1,
  "id": "b1-job-interview",
  "title": "Job Interview English",
  "level": "B1",
  "topic": "job-interview",
  "language": "en-US",
  "units": [
    {
      "id": "u01",
      "title": "Introducing yourself",
      "lessons": [
        "u01-l01-tell-me-about-yourself",
        "u01-l02-your-experience"
      ]
    }
  ]
}
```

| Field | Required | Meaning |
|---|---|---|
| `formatVersion` | yes | Always `1` for now. |
| `id` | yes | Same as the folder name. |
| `title` | yes | Shown on the home screen. |
| `level` | yes | CEFR level: `A1`, `A2`, `B1`, `B2`, `C1`. |
| `topic` | yes | Short topic id, for example `job-interview`. |
| `language` | yes | Language tag for speech, for example `en-US` or `en-GB`. |
| `units` | yes | Units in order. Each unit lists its lesson ids in order. |

The order in `units` and `lessons` is the order in the app. It also decides
which lesson unlocks next.

## Lesson file

```json
{
  "formatVersion": 1,
  "id": "u01-l01-tell-me-about-yourself",
  "title": "Tell me about yourself",
  "summary": "Introduce yourself at the start of an interview.",
  "steps": [ ... ]
}
```

| Field | Required | Meaning |
|---|---|---|
| `formatVersion` | yes | Always `1` for now. |
| `id` | yes | Same as the file name without `.json`. |
| `title` | yes | Shown in the lesson list. |
| `summary` | no | One sentence shown under the title. |
| `steps` | yes | The steps in order. At least one. |

Every step has a `type` and an `id`. Step ids must be unique inside the lesson.

## Step types

### `listen`

The app reads a short dialogue out loud and shows the text. The user does not
speak. The user can replay it, then continue.

```json
{
  "type": "listen",
  "id": "s1",
  "title": "At the start of the interview",
  "lines": [
    { "speaker": "Interviewer", "text": "Can you tell me about yourself?" },
    { "speaker": "Lena", "text": "Of course. My name is Lena Novak." }
  ]
}
```

- `title` is optional.
- `lines`: at least one. `speaker` is shown as a label. The app uses a
  slightly different voice pitch for each speaker.

### `repeat`

The app says one sentence. The user says it back.

```json
{
  "type": "repeat",
  "id": "s2",
  "text": "Thank you for inviting me.",
  "minSimilarity": 0.8
}
```

- `minSimilarity` is optional (default `0.8`). It is the share of the
  sentence's words that the user must say, in the right order. `0.8` means
  8 of 10 words.

### `answer`

The app asks a question. The user answers in their own words.

```json
{
  "type": "answer",
  "id": "s6",
  "question": "Can you tell me about yourself?",
  "hint": "Say your name, your job, and how much experience you have.",
  "check": {
    "keywordGroups": [
      { "label": "your name", "anyOf": ["my name is", "i am"] },
      { "label": "your job", "anyOf": ["i work", "my job", "i am a"] },
      { "label": "your experience", "anyOf": ["experience", "year*", "worked"] }
    ],
    "minGroups": 2,
    "minWords": 10
  },
  "modelAnswers": [
    "My name is Lena Novak, and I work as a sales assistant. I have three years of experience in a clothing shop."
  ]
}
```

- `hint` is optional. It is shown under the question.
- `check`: see "How answers are checked" below.
- `modelAnswers`: at least one. The first one is shown and spoken in the
  feedback.

### `miniStory`

The app reads a short story. Then it asks many easy questions about it. The
user answers each question out loud. Each question works like a small
`answer` step.

```json
{
  "type": "miniStory",
  "id": "s5",
  "title": "Lena's interview",
  "story": "Lena is twenty-six years old. She works in a clothing shop.",
  "questions": [
    {
      "id": "q1",
      "question": "How old is Lena?",
      "check": {
        "keywordGroups": [ { "label": "her age", "anyOf": ["twenty six"] } ]
      },
      "modelAnswers": ["She is twenty-six years old."]
    }
  ]
}
```

- `questions`: at least one. Question ids must be unique inside the step.
- A question can also have a `hint`.

## How answers are checked

### The `check` object

| Field | Required | Default | Meaning |
|---|---|---|---|
| `keywordGroups` | yes | | One group for each idea the answer should contain. |
| `minGroups` | no | all groups | How many groups must be found. |
| `minWords` | no | `1` | The answer must have at least this many words. |

A keyword group:

| Field | Meaning |
|---|---|
| `label` | A short name for the idea, shown in feedback ("Missing: your experience"). Write it so it fits after "Good:" and "Missing:". |
| `anyOf` | Words or phrases. The group is found if **any one** of them is in the answer. |

An answer **passes** when:

1. it has at least `minWords` words, **and**
2. at least `minGroups` keyword groups are found.

An answer that is almost the same as one of the `modelAnswers` (same rule as
`repeat`, 0.8) also passes.

### Text clean-up before checking

The speech recognizer writes text in its own way, so the app cleans both the
transcript and your keywords in the same way before it compares them:

- Everything becomes lowercase. Punctuation is removed. `-` becomes a space.
- Short forms are made long: `I'm` -> `i am`, `don't` -> `do not`,
  `I've` -> `i have`, and so on.
- Numbers from 0 to 99 written as digits become words: `26` -> `twenty six`.

So `"I'm 26."` and `"i am twenty-six"` are the same text for the checker.

### Keyword rules

- A keyword matches whole words only. `work` does not match `worked`.
- A phrase (`"my name is"`) must appear with its words together and in order.
- A `*` at the end of a word matches any ending: `help*` matches `help`,
  `helps`, `helped`, `helping`.
- There is no grammar check. The checker only looks for words.

### Writing good checks

- One group = one idea. Put all the ways to say the idea in `anyOf`.
- Be generous. A B1 learner should pass with a simple, correct answer.
- Every model answer must pass its own check. A unit test checks this for
  every lesson file.

## Attempts

The user must speak to continue. **Continue** unlocks when the answer passes,
or after 3 failed attempts. The number 3 is a rule of the app, not part of
the lesson files.

## Rules the app checks when it loads a lesson

A unit test runs these rules on every file in `assets/courses/`, so a broken
file is found before the app is built.

- `formatVersion` is `1`.
- Ids are unique (steps in a lesson, questions in a mini-story).
- The lesson id matches the file name. Every lesson listed in `course.json`
  has a file, and every file is listed.
- Texts are not empty. `lines`, `questions`, `keywordGroups`, `anyOf` and
  `modelAnswers` are not empty.
- `minGroups` is not larger than the number of groups.
- Every model answer passes its own check.

## Full example lesson

File: `courses/b1-job-interview/lessons/u01-l01-tell-me-about-yourself.json`

```json
{
  "formatVersion": 1,
  "id": "u01-l01-tell-me-about-yourself",
  "title": "Tell me about yourself",
  "summary": "Introduce yourself at the start of an interview.",
  "steps": [
    {
      "type": "listen",
      "id": "s1",
      "title": "At the start of the interview",
      "lines": [
        { "speaker": "Interviewer", "text": "Good morning, Lena. Thank you for coming in today." },
        { "speaker": "Lena", "text": "Good morning. Thank you for inviting me." },
        { "speaker": "Interviewer", "text": "Let's start with a simple question. Can you tell me about yourself?" },
        { "speaker": "Lena", "text": "Of course. My name is Lena Novak, and I work as a sales assistant. I have three years of experience in a busy clothing shop." },
        { "speaker": "Interviewer", "text": "What do you enjoy most about your job?" },
        { "speaker": "Lena", "text": "I really enjoy helping customers. I am also good at solving problems quickly." },
        { "speaker": "Interviewer", "text": "And why are you looking for a new job?" },
        { "speaker": "Lena", "text": "I am looking for a new challenge, and I would like to grow in a bigger company." }
      ]
    },
    {
      "type": "repeat",
      "id": "s2",
      "text": "Thank you for inviting me."
    },
    {
      "type": "repeat",
      "id": "s3",
      "text": "I have three years of experience in a busy clothing shop."
    },
    {
      "type": "repeat",
      "id": "s4",
      "text": "I am looking for a new challenge."
    },
    {
      "type": "miniStory",
      "id": "s5",
      "title": "Lena's interview",
      "story": "Lena is twenty-six years old. She works as a sales assistant in a clothing shop. She has worked there for three years. Lena likes her job because she enjoys helping customers. But the shop is small, and she wants a new challenge. Last week, she applied for a job at a big department store. Today she has an interview at ten o'clock. She feels a little nervous, but she is well prepared.",
      "questions": [
        {
          "id": "q1",
          "question": "How old is Lena?",
          "check": { "keywordGroups": [ { "label": "her age", "anyOf": ["twenty six"] } ] },
          "modelAnswers": ["She is twenty-six years old."]
        },
        {
          "id": "q2",
          "question": "Where does Lena work?",
          "check": { "keywordGroups": [ { "label": "the place", "anyOf": ["shop", "store"] } ] },
          "modelAnswers": ["She works in a clothing shop."]
        },
        {
          "id": "q3",
          "question": "What is her job?",
          "check": { "keywordGroups": [ { "label": "her job", "anyOf": ["sales assistant"] } ] },
          "modelAnswers": ["She is a sales assistant."]
        },
        {
          "id": "q4",
          "question": "How long has she worked there?",
          "check": { "keywordGroups": [ { "label": "the time", "anyOf": ["three years"] } ] },
          "modelAnswers": ["She has worked there for three years."]
        },
        {
          "id": "q5",
          "question": "Why does Lena like her job?",
          "check": {
            "keywordGroups": [
              { "label": "helping", "anyOf": ["help*"] },
              { "label": "customers", "anyOf": ["customer*", "people"] }
            ]
          },
          "modelAnswers": ["Because she enjoys helping customers."]
        },
        {
          "id": "q6",
          "question": "Is the shop big or small?",
          "check": { "keywordGroups": [ { "label": "the size", "anyOf": ["small"] } ] },
          "modelAnswers": ["It is small."]
        },
        {
          "id": "q7",
          "question": "What does Lena want?",
          "check": { "keywordGroups": [ { "label": "what she wants", "anyOf": ["challenge", "new job"] } ] },
          "modelAnswers": ["She wants a new challenge."]
        },
        {
          "id": "q8",
          "question": "Where did she apply for a job?",
          "check": { "keywordGroups": [ { "label": "the place", "anyOf": ["department store"] } ] },
          "modelAnswers": ["She applied at a big department store."]
        },
        {
          "id": "q9",
          "question": "What time is her interview?",
          "check": { "keywordGroups": [ { "label": "the time", "anyOf": ["ten"] } ] },
          "modelAnswers": ["It is at ten o'clock."]
        },
        {
          "id": "q10",
          "question": "How does Lena feel?",
          "check": { "keywordGroups": [ { "label": "her feeling", "anyOf": ["nervous"] } ] },
          "modelAnswers": ["She feels a little nervous."]
        }
      ]
    },
    {
      "type": "answer",
      "id": "s6",
      "question": "Can you tell me about yourself?",
      "hint": "Say your name, your job, and how much experience you have.",
      "check": {
        "keywordGroups": [
          { "label": "your name", "anyOf": ["my name is", "i am"] },
          { "label": "your job", "anyOf": ["i work", "i am working", "my job", "i am a", "i am an", "i study", "student"] },
          { "label": "your experience", "anyOf": ["experience", "year*", "month*", "worked", "have been working"] }
        ],
        "minGroups": 2,
        "minWords": 10
      },
      "modelAnswers": [
        "My name is Lena Novak, and I work as a sales assistant. I have three years of experience in a clothing shop.",
        "I am a customer service agent with two years of experience. I enjoy helping people and solving problems."
      ]
    },
    {
      "type": "answer",
      "id": "s7",
      "question": "Why are you looking for a new job?",
      "hint": "Give one or two reasons. Stay positive.",
      "check": {
        "keywordGroups": [
          { "label": "what you want", "anyOf": ["i want", "i would like", "i am looking for", "i hope"] },
          { "label": "a reason", "anyOf": ["challenge", "grow", "learn*", "develop*", "career", "opportunit*", "skills"] }
        ],
        "minWords": 8
      },
      "modelAnswers": [
        "I am looking for a new challenge, and I would like to grow in a bigger company.",
        "I want to learn new skills and develop my career."
      ]
    }
  ]
}
```
