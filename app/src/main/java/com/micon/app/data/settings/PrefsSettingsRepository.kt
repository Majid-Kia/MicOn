package com.micon.app.data.settings

import android.content.Context
import com.micon.domain.repo.SettingsRepository
import com.micon.domain.settings.SpeechSpeed
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * [SettingsRepository] with SharedPreferences: Android's built-in storage
 * for a few small values. It is a small file in the app's private folder.
 * It stays when the app is closed or updated, and is removed only when the
 * app is uninstalled.
 */
class PrefsSettingsRepository(context: Context) : SettingsRepository {

    private val prefs = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private val _speechSpeed = MutableStateFlow(SpeechSpeed.fromName(prefs.getString(KEY_SPEECH_SPEED, null)))
    override val speechSpeed: StateFlow<SpeechSpeed> = _speechSpeed.asStateFlow()

    override fun setSpeechSpeed(speed: SpeechSpeed) {
        _speechSpeed.value = speed
        // apply() writes the file in the background.
        prefs.edit().putString(KEY_SPEECH_SPEED, speed.name).apply()
    }

    private companion object {
        const val FILE_NAME = "settings"
        const val KEY_SPEECH_SPEED = "speech_speed"
    }
}
