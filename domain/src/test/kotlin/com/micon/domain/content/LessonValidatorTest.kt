package com.micon.domain.content

import com.micon.domain.model.AnswerCheck
import com.micon.domain.model.AnswerStep
import com.micon.domain.model.Course
import com.micon.domain.model.CourseUnit
import com.micon.domain.model.DialogueLine
import com.micon.domain.model.KeywordGroup
import com.micon.domain.model.Lesson
import com.micon.domain.model.ListenStep
import com.micon.domain.model.MiniStoryStep
import com.micon.domain.model.RepeatStep
import com.micon.domain.model.Step
import com.micon.domain.model.StoryQuestion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LessonValidatorTest {

    private val goodCheck = AnswerCheck(listOf(KeywordGroup("the place", listOf("shop", "store"))))
    private val goodAnswer = AnswerStep("s3", "Where does she work?", null, goodCheck, listOf("She works in a shop."))

    private fun lesson(vararg steps: Step, id: String = "demo", version: Int = 1) =
        Lesson(formatVersion = version, id = id, title = "Demo", steps = steps.toList())

    private fun problems(vararg steps: Step) = LessonValidator.validateLesson(lesson(*steps))

    private fun assertOneProblem(problems: List<String>, vararg parts: String) {
        assertEquals(1, problems.size, "expected one problem, got $problems")
        for (part in parts) assertTrue(part in problems[0], "\"$part\" not in \"${problems[0]}\"")
    }

    @Test
    fun validLessonHasNoProblems() {
        val result = problems(
            ListenStep("s1", null, listOf(DialogueLine("A", "Hello."))),
            RepeatStep("s2", "Hello."),
            goodAnswer,
            MiniStoryStep("s4", null, "Lena works in a shop.", listOf(StoryQuestion("q1", "Where?", null, goodCheck, listOf("In a shop.")))),
        )
        assertEquals(emptyList(), result)
    }

    @Test
    fun wrongFormatVersion() {
        assertOneProblem(LessonValidator.validateLesson(lesson(goodAnswer, version = 2)), "formatVersion")
    }

    @Test
    fun lessonIdMustMatchTheFileName() {
        assertOneProblem(LessonValidator.validateLesson(lesson(goodAnswer), expectedId = "other"), "file name")
    }

    @Test
    fun idsUseLowercaseLettersDigitsAndHyphens() {
        assertOneProblem(LessonValidator.validateLesson(lesson(goodAnswer, id = "My Lesson")), "lesson id")
    }

    @Test
    fun lessonNeedsSteps() {
        assertOneProblem(problems(), "no steps")
    }

    @Test
    fun stepIdsMustBeUnique() {
        assertOneProblem(problems(RepeatStep("s1", "Hello."), RepeatStep("s1", "Goodbye.")), "s1", "more than once")
    }

    @Test
    fun listenNeedsLinesWithText() {
        assertOneProblem(problems(ListenStep("s1", null, emptyList())), "no lines")
        assertOneProblem(problems(ListenStep("s1", null, listOf(DialogueLine("A", " ")))), "line 1", "no text")
    }

    @Test
    fun repeatNeedsWordsAndASensibleLimit() {
        assertOneProblem(problems(RepeatStep("s1", "...")), "no words")
        assertOneProblem(problems(RepeatStep("s1", "Hello.", minSimilarity = 1.5)), "minSimilarity")
    }

    @Test
    fun questionNeedsKeywordGroupsAndModelAnswers() {
        assertOneProblem(problems(goodAnswer.copy(check = AnswerCheck(emptyList()))), "no keyword groups")
        assertOneProblem(problems(goodAnswer.copy(modelAnswers = emptyList())), "no model answers")
    }

    @Test
    fun minGroupsCannotBeLargerThanTheNumberOfGroups() {
        assertOneProblem(problems(goodAnswer.copy(check = goodCheck.copy(minGroups = 2))), "minGroups")
    }

    @Test
    fun wildcardOnlyAtTheEndOfAWord() {
        val check = AnswerCheck(listOf(KeywordGroup("the place", listOf("*shop", "shop"))))
        assertOneProblem(problems(goodAnswer.copy(check = check)), "*shop")
    }

    @Test
    fun modelAnswerMustPassItsOwnCheck() {
        val step = goodAnswer.copy(modelAnswers = listOf("She works in a shop.", "She works in a bank."))
        assertOneProblem(problems(step), "model answer 2", "does not pass")
    }

    @Test
    fun modelAnswerMustBeLongEnoughForMinWords() {
        val step = goodAnswer.copy(check = goodCheck.copy(minWords = 10))
        assertOneProblem(problems(step), "model answer 1", "does not pass")
    }

    @Test
    fun miniStoryQuestionsAreChecked() {
        val question = StoryQuestion("q1", "Where?", null, goodCheck, listOf("In a shop."))
        assertOneProblem(problems(MiniStoryStep("s1", null, "Story.", listOf(question, question))), "q1", "more than once")
        assertOneProblem(problems(MiniStoryStep("s1", null, "Story.", emptyList())), "no questions")
    }

    // ---- Course ----

    private val course = Course(
        formatVersion = 1,
        id = "b1-demo",
        title = "Demo",
        level = "B1",
        topic = "demo",
        language = "en-US",
        units = listOf(CourseUnit("u01", "Unit 1", listOf("l1", "l2"))),
    )

    @Test
    fun validCourseHasNoProblems() {
        assertEquals(emptyList(), LessonValidator.validateCourse(course, "b1-demo", setOf("l1", "l2")))
    }

    @Test
    fun courseIdMustMatchTheFolder() {
        assertOneProblem(LessonValidator.validateCourse(course, "other", setOf("l1", "l2")), "folder name")
    }

    @Test
    fun listedLessonNeedsAFile() {
        assertOneProblem(LessonValidator.validateCourse(course, "b1-demo", setOf("l1")), "l2", "no file")
    }

    @Test
    fun lessonFileMustBeListed() {
        assertOneProblem(LessonValidator.validateCourse(course, "b1-demo", setOf("l1", "l2", "l3")), "l3", "not listed")
    }

    @Test
    fun levelMustBeACefrLevel() {
        assertOneProblem(LessonValidator.validateCourse(course.copy(level = "B3"), "b1-demo", setOf("l1", "l2")), "level")
    }
}
