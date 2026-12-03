package com.micon.domain.repo

import com.micon.domain.settings.SpeechSpeed
import kotlinx.coroutines.flow.StateFlow

/** The user's settings. They are kept between app starts. */
interface SettingsRepository {
    /** The current speech speed. Always has a value. */
    val speechSpeed: StateFlow<SpeechSpeed>

    fun setSpeechSpeed(speed: SpeechSpeed)
}
