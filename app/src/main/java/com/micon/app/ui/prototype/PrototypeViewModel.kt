package com.micon.app.ui.prototype

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.micon.app.AppContainer
import com.micon.domain.speech.SpeechError
import com.micon.domain.speech.SpeechEvent
import com.micon.domain.speech.SpeechToText
import com.micon.domain.speech.TextSpeaker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PrototypePhase { IDLE, SPEAKING, OPENING_MIC, LISTENING }

/** Everything the Phase 1 test screen shows. */
data class PrototypeUiState(
    val phase: PrototypePhase = PrototypePhase.IDLE,
    /** Live text while the user is speaking. */
    val partial: String = "",
    /** The final transcript: the recognizer's best guess. */
    val transcript: String? = null,
    /** The recognizer's other guesses. */
    val otherGuesses: List<String> = emptyList(),
    /** True if the question could not be spoken. */
    val speakFailed: Boolean = false,
    val error: SpeechError? = null,
    val errorDetail: String? = null,
)

/**
 * Phase 1 prototype: speak one fixed question, listen, show the transcript.
 * It only knows the interfaces [TextSpeaker] and [SpeechToText].
 */
class PrototypeViewModel(
    private val textSpeaker: TextSpeaker,
    private val speechToText: SpeechToText,
) : ViewModel() {

    private val _state = MutableStateFlow(PrototypeUiState())
    val state: StateFlow<PrototypeUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun start() {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = PrototypeUiState(phase = PrototypePhase.SPEAKING)
            val spoken = textSpeaker.speak(QUESTION)

            // The microphone opens only now, so the app does not record its own voice.
            _state.update { it.copy(phase = PrototypePhase.OPENING_MIC, speakFailed = !spoken) }
            speechToText.listen(LANGUAGE).collect { event ->
                _state.update { current ->
                    when (event) {
                        SpeechEvent.Ready -> current.copy(phase = PrototypePhase.LISTENING)
                        is SpeechEvent.Partial -> current.copy(partial = event.text)
                        is SpeechEvent.Final -> current.copy(
                            phase = PrototypePhase.IDLE,
                            partial = "",
                            transcript = event.alternatives.first(),
                            otherGuesses = event.alternatives.drop(1),
                        )
                        is SpeechEvent.Error -> current.copy(
                            phase = PrototypePhase.IDLE,
                            partial = "",
                            error = event.error,
                            errorDetail = event.detail,
                        )
                    }
                }
            }
            _state.update { it.copy(phase = PrototypePhase.IDLE) }
        }
    }

    fun stop() {
        job?.cancel()
        textSpeaker.stop()
        speechToText.stop()
        _state.update { it.copy(phase = PrototypePhase.IDLE, partial = "") }
    }

    fun onPermissionDenied() {
        _state.value = PrototypeUiState(error = SpeechError.NO_PERMISSION)
    }

    override fun onCleared() {
        textSpeaker.stop()
        speechToText.stop()
    }

    companion object {
        const val QUESTION = "Can you tell me about yourself?"
        const val LANGUAGE = "en-US"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { PrototypeViewModel(container.textSpeaker, container.speechToText) }
        }
    }
}
