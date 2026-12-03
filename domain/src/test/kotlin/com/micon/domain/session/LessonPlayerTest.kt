package com.micon.domain.session

import com.micon.domain.checker.KeywordAnswerChecker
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
import com.micon.domain.speech.SpeakOptions
import com.micon.domain.speech.SpeechError
import com.micon.domain.speech.SpeechEvent
import com.micon.domain.speech.SpeechToText
import com.micon.domain.speech.TextSpeaker
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessonPlayerTest {

    private class FakeSpeaker : TextSpeaker {
        val spoken = mutableListOf<Pair<String, SpeakOptions>>()
        var works = true
        var hangs = false
        var stops = 0

        override suspend fun speak(text: String, options: SpeakOptions): Boolean {
            if (hangs) awaitCancellation()
            spoken += text to options
            return works
        }

        override fun stop() {
            stops++
        }

        val texts get() = spoken.map { it.first }
    }

    /** Each call of listen() plays the next script. */
    private class FakeSpeechToText : SpeechToText {
        val scripts = ArrayDeque<List<SpeechEvent>>()
        val languages = mutableListOf<String>()

        fun willHear(vararg alternatives: String) {
            scripts += listOf(SpeechEvent.Ready, SpeechEvent.Partial(alternatives[0]), SpeechEvent.Final(alternatives.toList()))
        }

        fun willFail(error: SpeechError, detail: String? = null) {
            scripts += listOf(SpeechEvent.Ready, SpeechEvent.Error(error, detail))
        }

        override fun listen(languageTag: String): Flow<SpeechEvent> = flow {
            languages += languageTag
            scripts.removeFirst().forEach { emit(it) }
        }

        override fun stop() {}
    }

    private val speaker = FakeSpeaker()
    private val stt = FakeSpeechToText()

    private val check = AnswerCheck(listOf(KeywordGroup("the place", listOf("shop"))))
    private val listen = ListenStep(
        "s1", null,
        listOf(DialogueLine("Anna", "Hello."), DialogueLine("Ben", "Hi."), DialogueLine("Anna", "How are you?")),
    )
    private val repeatStep = RepeatStep("s2", "Thank you for inviting me.")
    private val story = MiniStoryStep(
        "s3", null, "Lena works in a shop.",
        listOf(StoryQuestion("q1", "Where does Lena work?", null, check, listOf("She works in a shop."))),
    )
    private val answer = AnswerStep("s4", "Where do you work?", null, check, listOf("I work in a shop."))

    private fun player(vararg steps: Step) =
        LessonPlayer(Lesson(1, "demo", "Demo", null, steps.toList()), "en-GB", speaker, stt, KeywordAnswerChecker())

    @Test
    fun listenSpeaksEveryLineAndUnlocksContinue() = runBlocking {
        val player = player(listen, repeatStep)
        assertFalse(player.state.value.session.canContinue)

        player.play()

        assertEquals(listOf("Hello.", "Hi.", "How are you?"), speaker.texts)
        val state = player.state.value
        assertTrue(state.session.canContinue)
        assertEquals(PlayerActivity.IDLE, state.activity)
        assertNull(state.speakingLine)
        assertFalse(state.speakFailed)
    }

    @Test
    fun dialogueSpeakersGetDifferentVoices() = runBlocking {
        player(listen).play()
        val pitches = speaker.spoken.map { it.second.pitch }
        assertEquals(pitches[0], pitches[2]) // Anna both times
        assertTrue(pitches[0] != pitches[1]) // Ben sounds different
    }

    @Test
    fun repeatSpeaksTheSentenceThenListensAndChecks() = runBlocking {
        val player = player(repeatStep)
        stt.willHear("thank you for inviting me")

        player.play()

        assertEquals(listOf("Thank you for inviting me."), speaker.texts)
        assertEquals(listOf("en-GB"), stt.languages)
        val session = player.state.value.session
        assertEquals(1, session.attempts)
        assertTrue(assertNotNull(session.lastResult).passed)
        assertTrue(session.canContinue)
        assertEquals("", player.state.value.partial)
    }

    @Test
    fun wrongAnswerKeepsContinueLockedUntilTheThirdAttempt() = runBlocking {
        val player = player(answer)
        repeat(3) { stt.willHear("I do not know") }

        player.play()
        player.play()
        assertEquals(2, player.state.value.session.attempts)
        assertFalse(player.state.value.session.canContinue)
        assertFalse(player.next())

        player.play()
        assertEquals(3, player.state.value.session.attempts)
        assertTrue(player.state.value.session.canContinue)
        assertEquals(listOf("the place"), player.state.value.session.lastResult?.missing)
    }

    @Test
    fun bestAlternativeIsUsed() = runBlocking {
        val player = player(answer)
        stt.willHear("I work in a ship", "I work in a shop")

        player.play()

        val result = assertNotNull(player.state.value.session.lastResult)
        assertTrue(result.passed)
        assertEquals("I work in a shop", result.transcript)
    }

    @Test
    fun microphoneErrorIsShownAndIsNotAnAttempt() = runBlocking {
        val player = player(answer)
        stt.willFail(SpeechError.NO_NETWORK, "code 2")
        stt.willHear("I work in a shop")

        player.play()
        var state = player.state.value
        assertEquals(SpeechError.NO_NETWORK, state.speechError)
        assertEquals("code 2", state.errorDetail)
        assertEquals(0, state.session.attempts)
        assertFalse(state.session.canContinue)
        assertEquals(PlayerActivity.IDLE, state.activity)

        player.play() // try again
        state = player.state.value
        assertNull(state.speechError)
        assertNull(state.errorDetail)
        assertEquals(1, state.session.attempts)
        assertTrue(state.session.canContinue)
    }

    @Test
    fun storyIsSpokenThenItsQuestionsFollow() = runBlocking {
        val player = player(story)

        player.play()
        assertEquals(listOf("Lena works in a shop."), speaker.texts)
        assertTrue(player.next())

        val item = assertIs<SessionItem.Question>(player.state.value.session.item)
        assertEquals(story, item.story)
        stt.willHear("in a shop")
        player.play()
        assertEquals("Where does Lena work?", speaker.texts.last())
        assertTrue(player.state.value.session.canContinue)
    }

    @Test
    fun nextMovesOnAndFinishesTheLesson() = runBlocking {
        val player = player(listen, repeatStep)
        assertFalse(player.next()) // locked

        player.play()
        assertTrue(player.next())
        assertEquals(2, player.state.value.session.position)
        assertNull(player.state.value.session.lastResult)

        stt.willHear("thank you for inviting me")
        player.play()
        assertTrue(player.next())
        assertTrue(player.state.value.session.finished)

        assertFalse(player.next())
        player.play() // does nothing after the end
        assertEquals(4, speaker.spoken.size)
    }

    @Test
    fun whenTheTextCannotBeSpokenTheUserIsNotStuck() = runBlocking {
        speaker.works = false
        val player = player(listen, answer)

        player.play()
        assertTrue(player.state.value.speakFailed)
        assertTrue(player.state.value.session.canContinue)
        assertEquals(1, speaker.spoken.size) // stops after the first line that fails

        assertTrue(player.next())
        stt.willHear("I work in a shop")
        player.play() // the question is on the screen, so listening still happens
        assertTrue(player.state.value.speakFailed)
        assertTrue(player.state.value.session.canContinue)
    }

    @Test
    fun modelAnswerOfTheLastAttemptIsSpoken() = runBlocking {
        val player = player(answer)
        player.playModelAnswer() // nothing to say yet
        assertEquals(emptyList(), speaker.texts)

        stt.willHear("I do not know")
        player.play()
        player.playModelAnswer()

        assertEquals("I work in a shop.", speaker.texts.last())
        assertEquals(PlayerActivity.IDLE, player.state.value.activity)
    }

    @Test
    fun everythingIsSpokenAtTheSpeedFromTheSettings() = runBlocking {
        var rate = 0.8f
        val lesson = Lesson(1, "demo", "Demo", null, listOf(listen, story, answer))
        val player = LessonPlayer(lesson, "en-GB", speaker, stt, KeywordAnswerChecker(), speechRate = { rate })

        player.play() // dialogue: three lines
        assertEquals(listOf(0.8f, 0.8f, 0.8f), speaker.spoken.map { it.second.rate })
        assertTrue(speaker.spoken[0].second.pitch != speaker.spoken[1].second.pitch) // voices still differ

        rate = 0.6f // the user changes the setting during the lesson
        player.next()
        player.play() // story
        player.next()
        stt.willHear("I do not know")
        player.play() // story question
        player.playModelAnswer()
        assertEquals(listOf(0.6f, 0.6f, 0.6f), speaker.spoken.drop(3).map { it.second.rate })
    }

    @Test
    fun withoutASettingTheSpeedIsNormal() = runBlocking {
        player(listen).play()
        assertTrue(speaker.spoken.all { it.second.rate == 1.0f })
    }

    @Test
    fun cancellingPlayLeavesThePlayerIdle() = runBlocking {
        speaker.hangs = true
        val player = player(listen)

        val job = launch { player.play() }
        yield()
        assertEquals(PlayerActivity.SPEAKING, player.state.value.activity)
        assertEquals(0, player.state.value.speakingLine)

        job.cancelAndJoin()
        assertEquals(PlayerActivity.IDLE, player.state.value.activity)
        assertNull(player.state.value.speakingLine)
        assertFalse(player.state.value.session.canContinue)
    }
}
