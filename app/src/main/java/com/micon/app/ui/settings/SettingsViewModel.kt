package com.micon.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.micon.app.AppContainer
import com.micon.domain.repo.SettingsRepository
import com.micon.domain.settings.SpeechSpeed
import com.micon.domain.speech.SpeakOptions
import com.micon.domain.speech.TextSpeaker
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class VoiceTest { IDLE, SPEAKING, FAILED }

/** The speech speed, and a test sentence to hear it. */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val textSpeaker: TextSpeaker,
) : ViewModel() {

    val speechSpeed: StateFlow<SpeechSpeed> = settingsRepository.speechSpeed

    private val _voiceTest = MutableStateFlow(VoiceTest.IDLE)
    val voiceTest: StateFlow<VoiceTest> = _voiceTest.asStateFlow()

    private var testJob: Job? = null

    /** Saves the speed and speaks the test sentence, so the user hears the change at once. */
    fun selectSpeed(speed: SpeechSpeed) {
        settingsRepository.setSpeechSpeed(speed)
        testVoice()
    }

    fun testVoice() {
        val previous = testJob
        testJob = viewModelScope.launch {
            previous?.cancelAndJoin() // a test that is still speaking stops first
            _voiceTest.value = VoiceTest.SPEAKING
            val spoken = textSpeaker.speak(SAMPLE, SpeakOptions(rate = settingsRepository.speechSpeed.value.rate))
            _voiceTest.value = if (spoken) VoiceTest.IDLE else VoiceTest.FAILED
        }
    }

    override fun onCleared() {
        textSpeaker.stop()
    }

    companion object {
        private const val SAMPLE = "This is how fast I speak. Can you tell me about yourself?"

        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container.settingsRepository, container.textSpeaker) }
        }
    }
}
