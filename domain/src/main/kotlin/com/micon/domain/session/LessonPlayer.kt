package com.micon.domain.session

import com.micon.domain.checker.AnswerChecker
import com.micon.domain.checker.CheckResult
import com.micon.domain.model.DialogueLine
import com.micon.domain.model.Lesson
import com.micon.domain.speech.SpeakOptions
import com.micon.domain.speech.SpeechError
import com.micon.domain.speech.SpeechEvent
import com.micon.domain.speech.SpeechToText
import com.micon.domain.speech.TextSpeaker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/** What the player is doing right now. */
enum class PlayerActivity { IDLE, SPEAKING, OPENING_MIC, LISTENING, CHECKING, PLAYING_ANSWER }

data class PlayerState(
    val session: SessionState,
    val activity: PlayerActivity = PlayerActivity.IDLE,
    /** Listen items: the index of the dialogue line that is being spoken. */
    val speakingLine: Int? = null,
    /** Live text while the user is speaking. */
    val partial: String = "",
    /** The microphone or the recognizer failed. This is not an attempt. */
    val speechError: SpeechError? = null,
    val errorDetail: String? = null,
    /** The text could not be spoken (no voice on the phone). */
    val speakFailed: Boolean = false,
)

/**
 * Plays a lesson: speaks each item, listens to the user, checks the answer
 * and counts the attempt. It only knows the three interfaces, so it runs
 * the same way with the Android speech services and with fakes in tests.
 *
 * Call the suspend functions one at a time, from one thread. To interrupt
 * one (for example when the user taps "Try again"), cancel its coroutine
 * and wait for it to end before calling the next.
 */
class LessonPlayer(
    lesson: Lesson,
    private val languageTag: String,
    private val speaker: TextSpeaker,
    private val speechToText: SpeechToText,
    private val checker: AnswerChecker,
    /** How fast the text is spoken (1.0 = normal). Read again before every sentence. */
    private val speechRate: () -> Float = { 1.0f },
) {
    private val session = LessonSession(lesson)

    private val _state = MutableStateFlow(PlayerState(session.state))
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    /**
     * Plays the current item and returns when it is done.
     * - Listen and Story: speaks the text. Continue is then unlocked.
     * - Repeat and Question: speaks the prompt, opens the microphone,
     *   checks the answer and counts the attempt.
     */
    suspend fun play() {
        val item = session.state.item ?: return
        _state.value = PlayerState(session.state, activity = PlayerActivity.SPEAKING)
        try {
            when (item) {
                is SessionItem.Listen -> finishListening(speakDialogue(item.step.lines))
                is SessionItem.Story -> finishListening(say(item.step.story))
                is SessionItem.Repeat -> {
                    noteSpeakResult(say(item.step.text))
                    listenAndCheck { checker.checkRepeat(it, item.step.text, item.step.minSimilarity) }
                }
                is SessionItem.Question -> {
                    noteSpeakResult(say(item.question.question))
                    listenAndCheck { checker.checkAnswer(it, item.question) }
                }
            }
        } finally {
            _state.update {
                it.copy(session = session.state, activity = PlayerActivity.IDLE, speakingLine = null, partial = "")
            }
        }
    }

    /** Speaks the model answer of the last attempt. */
    suspend fun playModelAnswer() {
        val text = session.state.lastResult?.modelAnswer?.takeIf { it.isNotBlank() } ?: return
        _state.update { it.copy(activity = PlayerActivity.PLAYING_ANSWER, speakFailed = false) }
        try {
            noteSpeakResult(say(text))
        } finally {
            _state.update { it.copy(activity = PlayerActivity.IDLE) }
        }
    }

    /**
     * Moves to the next item.
     * @return false if Continue is still locked or the lesson is finished.
     */
    fun next(): Boolean {
        if (session.state.finished || !session.state.canContinue) return false
        session.next()
        _state.value = PlayerState(session.state)
        return true
    }

    private suspend fun speakDialogue(lines: List<DialogueLine>): Boolean {
        val speakers = lines.map { it.speaker }.distinct()
        lines.forEachIndexed { index, line ->
            _state.update { it.copy(speakingLine = index) }
            val pitch = PITCHES[speakers.indexOf(line.speaker) % PITCHES.size]
            if (!say(line.text, pitch)) return false
        }
        return true
    }

    /** Speaks one text at the speed from the settings. */
    private suspend fun say(text: String, pitch: Float = 1.0f): Boolean =
        speaker.speak(text, SpeakOptions(rate = speechRate(), pitch = pitch))

    /** The text is also on the screen, so the user may continue even if it was not spoken. */
    private fun finishListening(spoken: Boolean) {
        session.markListened()
        noteSpeakResult(spoken)
    }

    private fun noteSpeakResult(spoken: Boolean) {
        if (!spoken) _state.update { it.copy(speakFailed = true) }
    }

    private suspend fun listenAndCheck(check: suspend (List<String>) -> CheckResult) {
        // The microphone opens only after the speech, so the app does not record itself.
        _state.update { it.copy(activity = PlayerActivity.OPENING_MIC) }

        val last = speechToText.listen(languageTag)
            .onEach { event ->
                when (event) {
                    SpeechEvent.Ready -> _state.update { it.copy(activity = PlayerActivity.LISTENING) }
                    is SpeechEvent.Partial -> _state.update { it.copy(partial = event.text) }
                    is SpeechEvent.Final, is SpeechEvent.Error -> Unit
                }
            }
            .firstOrNull { it is SpeechEvent.Final || it is SpeechEvent.Error }

        when (last) {
            is SpeechEvent.Final -> {
                _state.update { it.copy(activity = PlayerActivity.CHECKING, partial = "") }
                val result = check(last.alternatives)
                if (result.transcript.isBlank()) {
                    _state.update { it.copy(speechError = SpeechError.NOTHING_HEARD) }
                } else {
                    session.recordAttempt(result)
                }
            }
            is SpeechEvent.Error -> _state.update { it.copy(speechError = last.error, errorDetail = last.detail) }
            else -> Unit // the microphone was closed before a result came
        }
    }

    private companion object {
        /** Voice pitch for the first, second and third speaker of a dialogue. */
        val PITCHES = listOf(1.0f, 1.3f, 0.8f)
    }
}
