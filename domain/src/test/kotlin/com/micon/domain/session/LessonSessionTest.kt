package com.micon.domain.session

import com.micon.domain.checker.CheckResult
import com.micon.domain.model.AnswerCheck
import com.micon.domain.model.AnswerStep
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
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LessonSessionTest {

    private val check = AnswerCheck(listOf(KeywordGroup("the place", listOf("shop"))))
    private val listen = ListenStep("s1", null, listOf(DialogueLine("A", "Hello.")))
    private val repeatStep = RepeatStep("s2", "Hello.")
    private val story = MiniStoryStep(
        "s3", null, "Lena works in a shop.",
        listOf(
            StoryQuestion("q1", "Where does Lena work?", null, check, listOf("In a shop.")),
            StoryQuestion("q2", "Who works in a shop?", null, check, listOf("Lena works in a shop.")),
        ),
    )
    private val answer = AnswerStep("s4", "Where do you work?", null, check, listOf("I work in a shop."))

    private fun session(vararg steps: Step) = LessonSession(Lesson(1, "demo", "Demo", null, steps.toList()))

    private fun result(passed: Boolean, transcript: String = "something") =
        CheckResult(passed, transcript, emptyList(), emptyList(), "model")

    @Test
    fun miniStoryBecomesStoryPlusOneItemForEachQuestion() {
        val session = session(listen, repeatStep, story, answer)
        val items = mutableListOf<SessionItem>()
        while (!session.state.finished) {
            val item = session.state.item!!
            items += item
            if (item.needsSpeech) session.recordAttempt(result(passed = true)) else session.markListened()
            session.next()
        }

        assertEquals(6, items.size)
        assertIs<SessionItem.Listen>(items[0])
        assertIs<SessionItem.Repeat>(items[1])
        assertIs<SessionItem.Story>(items[2])
        assertSame(story, assertIs<SessionItem.Question>(items[3]).story)
        assertEquals("q2", assertIs<SessionItem.Question>(items[4]).question.id)
        assertNull(assertIs<SessionItem.Question>(items[5]).story)
    }

    @Test
    fun positionAndTotalCountItems() {
        val session = session(listen, story)
        assertEquals(1, session.state.position)
        assertEquals(4, session.state.total)
    }

    @Test
    fun listenUnlocksAfterTheAudioHasPlayed() {
        val session = session(listen, repeatStep)
        assertFalse(session.state.canContinue)
        session.markListened()
        assertTrue(session.state.canContinue)
    }

    @Test
    fun continueIsLockedBeforeTheUserSpeaks() {
        val session = session(repeatStep, answer)
        assertFalse(session.state.canContinue)
        assertFailsWith<IllegalStateException> { session.next() }
    }

    @Test
    fun passedAnswerUnlocksContinue() {
        val session = session(repeatStep, answer)
        session.recordAttempt(result(passed = true))
        assertTrue(session.state.canContinue)
        assertEquals(1, session.state.attempts)
    }

    @Test
    fun threeFailedAttemptsUnlockContinue() {
        val session = session(answer)
        session.recordAttempt(result(passed = false))
        session.recordAttempt(result(passed = false))
        assertFalse(session.state.canContinue)
        assertEquals(2, session.state.attempts)

        session.recordAttempt(result(passed = false))
        assertTrue(session.state.canContinue)
        assertEquals(3, session.state.attempts)
    }

    @Test
    fun nothingHeardIsNotAnAttempt() {
        val session = session(answer)
        repeat(5) { session.recordAttempt(result(passed = false, transcript = "")) }
        assertEquals(0, session.state.attempts)
        assertFalse(session.state.canContinue)
        assertNull(session.state.lastResult)
    }

    @Test
    fun continueStaysUnlockedWhenTheUserTriesAgain() {
        val session = session(answer)
        session.recordAttempt(result(passed = true))
        session.recordAttempt(result(passed = false))
        assertTrue(session.state.canContinue)
    }

    @Test
    fun nextResetsAttemptsAndLocksAgain() {
        val session = session(repeatStep, answer)
        val first = result(passed = true)
        session.recordAttempt(first)
        assertSame(first, session.state.lastResult)

        session.next()
        assertEquals(2, session.state.position)
        assertEquals(0, session.state.attempts)
        assertNull(session.state.lastResult)
        assertFalse(session.state.canContinue)
    }

    @Test
    fun lessonFinishesAfterTheLastItem() {
        val session = session(repeatStep)
        session.recordAttempt(result(passed = true))
        session.next()
        assertTrue(session.state.finished)
        assertFailsWith<IllegalStateException> { session.next() }
    }

    @Test
    fun wrongCallForTheItemTypeIsAnError() {
        assertFailsWith<IllegalStateException> { session(listen).recordAttempt(result(passed = true)) }
        assertFailsWith<IllegalStateException> { session(repeatStep).markListened() }
    }
}
