package com.micon.app.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.micon.app.AppContainer
import com.micon.domain.checker.AnswerChecker
import com.micon.domain.repo.CourseRepository
import com.micon.domain.repo.ProgressRepository
import com.micon.domain.repo.SettingsRepository
import com.micon.domain.session.LessonPlayer
import com.micon.domain.session.PlayerState
import com.micon.domain.speech.SpeechToText
import com.micon.domain.speech.TextSpeaker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LessonUiState {
    data object Loading : LessonUiState
    data class Failed(val message: String) : LessonUiState
    data class Ready(val lessonTitle: String, val player: PlayerState) : LessonUiState
}

/**
 * Loads a lesson and runs it with a [LessonPlayer]. The rules of the
 * lesson are in the domain module; this class only starts and cancels the
 * player's actions and passes its state to the screen.
 *
 * When the last step is done, the lesson is saved as completed. That
 * unlocks the next lesson on the home screen.
 */
class LessonViewModel(
    private val courseId: String,
    private val lessonId: String,
    private val courseRepository: CourseRepository,
    private val progressRepository: ProgressRepository,
    private val settingsRepository: SettingsRepository,
    private val textSpeaker: TextSpeaker,
    private val speechToText: SpeechToText,
    private val answerChecker: AnswerChecker,
) : ViewModel() {

    private val _state = MutableStateFlow<LessonUiState>(LessonUiState.Loading)
    val state: StateFlow<LessonUiState> = _state.asStateFlow()

    private var player: LessonPlayer? = null
    private var loadJob: Job? = null

    // The player action that is running now (play, model answer, ...).
    private var actionJob: Job? = null

    private var microphoneAllowed = false

    // The step that was already started automatically, so it is not started twice.
    private var autoPlayedPosition = 0

    init {
        load()
    }

    /** The screen calls this when the user has allowed the microphone. */
    fun onMicrophoneAllowed() {
        microphoneAllowed = true
        autoPlay()
    }

    /** Start, Try again, Play again: plays the current step from its beginning. */
    fun play() = runAction { it.play() }

    fun playModelAnswer() = runAction { it.playModelAnswer() }

    /** Continue: moves to the next step and starts it. */
    fun next() = runAction { lessonPlayer ->
        if (lessonPlayer.next() && !lessonPlayer.state.value.session.finished) {
            autoPlayedPosition = lessonPlayer.state.value.session.position
            lessonPlayer.play()
        }
    }

    /** Stops the speech or closes the microphone. */
    fun stop() = runAction { }

    /** Starts the lesson again from its first step. */
    fun restart() = load()

    private fun load() {
        val previousLoad = loadJob
        val previousAction = actionJob
        actionJob = null
        loadJob = viewModelScope.launch {
            previousAction?.cancelAndJoin()
            previousLoad?.cancelAndJoin()
            player = null
            autoPlayedPosition = 0
            _state.value = LessonUiState.Loading
            try {
                val course = courseRepository.courses().firstOrNull { it.id == courseId }
                    ?: error("Course \"$courseId\" was not found.")
                val lesson = courseRepository.lesson(courseId, lessonId)

                val lessonPlayer = LessonPlayer(
                    lesson,
                    course.language,
                    textSpeaker,
                    speechToText,
                    answerChecker,
                    speechRate = { settingsRepository.speechSpeed.value.rate },
                )
                player = lessonPlayer
                autoPlay()
                var saved = false
                lessonPlayer.state.collect { playerState ->
                    if (playerState.session.finished && !saved) {
                        saved = true
                        progressRepository.markCompleted(courseId, lessonId)
                    }
                    _state.value = LessonUiState.Ready(lesson.title, playerState)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = LessonUiState.Failed(e.message ?: e.toString())
            }
        }
    }

    /** Starts the current step by itself, once, when the lesson and the microphone are ready. */
    private fun autoPlay() {
        val session = player?.state?.value?.session ?: return
        if (!microphoneAllowed || session.finished || autoPlayedPosition == session.position) return
        autoPlayedPosition = session.position
        play()
    }

    /**
     * Runs one player action. The action before it is cancelled first, and
     * the new one waits until the old one has really ended. So two actions
     * never speak or listen at the same time.
     */
    private fun runAction(action: suspend (LessonPlayer) -> Unit) {
        val lessonPlayer = player ?: return
        val previous = actionJob
        actionJob = viewModelScope.launch {
            previous?.cancelAndJoin()
            action(lessonPlayer)
        }
    }

    override fun onCleared() {
        textSpeaker.stop()
        speechToText.stop()
    }

    companion object {
        fun factory(
            container: AppContainer,
            courseId: String,
            lessonId: String,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LessonViewModel(
                    courseId,
                    lessonId,
                    container.courseRepository,
                    container.progressRepository,
                    container.settingsRepository,
                    container.textSpeaker,
                    container.speechToText,
                    container.answerChecker,
                )
            }
        }
    }
}
