package com.micon.domain.speech

import kotlinx.coroutines.flow.Flow

/**
 * Speaks text out loud. The UI uses only this interface; the Android
 * implementation is in the app module.
 */
interface TextSpeaker {
    /**
     * Speaks [text] and waits until the speech is finished.
     *
     * @return true if the text was spoken to the end; false if it could not
     * be spoken (no voice on the phone) or was stopped.
     */
    suspend fun speak(text: String, options: SpeakOptions = SpeakOptions()): Boolean

    /** Stops the speech at once. */
    fun stop()
}

/** 1.0 is the normal speed and the normal voice pitch. */
data class SpeakOptions(
    val rate: Float = 1.0f,
    val pitch: Float = 1.0f,
)

/** Listens to the user and turns speech into text. */
interface SpeechToText {
    /**
     * Opens the microphone when the flow is collected. The flow ends after
     * [SpeechEvent.Final] or [SpeechEvent.Error].
     *
     * @param languageTag for example "en-US".
     */
    fun listen(languageTag: String): Flow<SpeechEvent>

    /** Closes the microphone at once. */
    fun stop()
}

sealed interface SpeechEvent {
    /** The microphone is open and the user can speak. */
    data object Ready : SpeechEvent

    /** Live text while the user is speaking. It can still change. */
    data class Partial(val text: String) : SpeechEvent

    /** The possible transcripts, best guess first. */
    data class Final(val alternatives: List<String>) : SpeechEvent

    /** [detail] is technical information for finding problems, for example an error code. */
    data class Error(val error: SpeechError, val detail: String? = null) : SpeechEvent
}

enum class SpeechError {
    /** The user said nothing, or nothing could be understood. */
    NOTHING_HEARD,

    /** The app may not use the microphone. */
    NO_PERMISSION,

    /** Recognition needs the internet and there is no connection. */
    NO_NETWORK,

    /** The phone has no speech recognizer. */
    UNAVAILABLE,

    /** The recognizer is still busy with the last request. */
    BUSY,

    OTHER,
}
