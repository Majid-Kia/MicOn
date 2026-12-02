package com.micon.domain.content

import com.micon.domain.model.AnswerStep
import com.micon.domain.model.ListenStep
import com.micon.domain.model.MiniStoryStep
import com.micon.domain.model.RepeatStep
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class LessonParserTest {

    private val lessonJson = """
        {
          "formatVersion": 1,
          "id": "demo",
          "title": "Demo",
          "steps": [
            { "type": "listen", "id": "s1", "lines": [ { "speaker": "A", "text": "Hello." } ] },
            { "type": "repeat", "id": "s2", "text": "Hello." },
            { "type": "repeat", "id": "s3", "text": "Good morning.", "minSimilarity": 1.0 },
            {
              "type": "miniStory", "id": "s4", "story": "Lena works in a shop.",
              "questions": [
                {
                  "id": "q1", "question": "Where does Lena work?",
                  "check": { "keywordGroups": [ { "label": "the place", "anyOf": ["shop"] } ] },
                  "modelAnswers": ["She works in a shop."]
                }
              ]
            },
            {
              "type": "answer", "id": "s5", "question": "Where do you work?", "hint": "Name the place.",
              "check": {
                "keywordGroups": [ { "label": "the place", "anyOf": ["i work"] } ],
                "minGroups": 1, "minWords": 4
              },
              "modelAnswers": ["I work in a bank."]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun parsesAllFourStepTypes() {
        val lesson = LessonParser.parseLesson(lessonJson)

        assertEquals("demo", lesson.id)
        assertNull(lesson.summary)
        assertEquals(5, lesson.steps.size)

        val listen = assertIs<ListenStep>(lesson.steps[0])
        assertEquals("Hello.", listen.lines.single().text)

        assertEquals(0.8, assertIs<RepeatStep>(lesson.steps[1]).minSimilarity)
        assertEquals(1.0, assertIs<RepeatStep>(lesson.steps[2]).minSimilarity)

        val story = assertIs<MiniStoryStep>(lesson.steps[3])
        val storyCheck = story.questions.single().check
        assertEquals(1, storyCheck.requiredGroups) // default: all groups
        assertEquals(1, storyCheck.minWords)

        val answer = assertIs<AnswerStep>(lesson.steps[4])
        assertEquals("Name the place.", answer.hint)
        assertEquals(4, answer.check.minWords)
    }

    @Test
    fun parsesCourse() {
        val course = LessonParser.parseCourse(
            """
            {
              "formatVersion": 1, "id": "c1", "title": "Course", "level": "B1",
              "topic": "t", "language": "en-US",
              "units": [ { "id": "u01", "title": "Unit", "lessons": ["a", "b"] } ]
            }
            """.trimIndent(),
        )
        assertEquals(listOf("a", "b"), course.units.single().lessons)
    }

    @Test
    fun unknownStepTypeIsAnError() {
        val text = lessonJson.replace("\"type\": \"repeat\", \"id\": \"s2\"", "\"type\": \"sing\", \"id\": \"s2\"")
        assertFailsWith<LessonFormatException> { LessonParser.parseLesson(text) }
    }

    @Test
    fun unknownFieldIsAnError() {
        val text = lessonJson.replace("\"title\": \"Demo\"", "\"title\": \"Demo\", \"titel\": \"typo\"")
        assertFailsWith<LessonFormatException> { LessonParser.parseLesson(text) }
    }

    @Test
    fun missingFieldIsAnError() {
        val text = lessonJson.replace("\"title\": \"Demo\",", "")
        assertFailsWith<LessonFormatException> { LessonParser.parseLesson(text) }
    }

    @Test
    fun brokenJsonIsAnError() {
        assertFailsWith<LessonFormatException> { LessonParser.parseLesson("{ not json") }
    }
}
