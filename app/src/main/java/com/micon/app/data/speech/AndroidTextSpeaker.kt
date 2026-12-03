package com.micon.app.data.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.micon.domain.speech.SpeakOptions
import com.micon.domain.speech.TextSpeaker
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/** [TextSpeaker] with Android's built-in text-to-speech. */
class AndroidTextSpeaker(context: Context) : TextSpeaker {

    // The engine starts in the background. This becomes its start result.
    private val initStatus = CompletableDeferred<Int>()

    // Utterances that are being spoken: id -> what to do when it ends.
    private val pending = ConcurrentHashMap<String, (Boolean) -> Unit>()

    private val tts = TextToSpeech(context.applicationContext) { status -> initStatus.complete(status) }

    @Volatile
    private var configured = false

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}

        override fun onDone(utteranceId: String?) = finish(utteranceId, spoken = true)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = finish(utteranceId, spoken = false)

        override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId, spoken = false)

        override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId, spoken = false)
    }

    override suspend fun speak(text: String, options: SpeakOptions): Boolean {
        if (text.isBlank()) return true
        if (!prepare()) return false

        val id = UUID.randomUUID().toString()
        return suspendCancellableCoroutine { continuation ->
            pending[id] = { spoken -> if (continuation.isActive) continuation.resume(spoken) }
            continuation.invokeOnCancellation {
                pending.remove(id)
                tts.stop()
            }
            tts.setSpeechRate(options.rate)
            tts.setPitch(options.pitch)
            val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
            if (result != TextToSpeech.SUCCESS) finish(id, spoken = false)
        }
    }

    override fun stop() {
        tts.stop()
        // Do not depend on the engine to report the stop.
        pending.keys.toList().forEach { finish(it, spoken = false) }
    }

    /** Waits for the engine and selects the English voice. False if that is not possible. */
    private suspend fun prepare(): Boolean {
        val status = withTimeoutOrNull(INIT_TIMEOUT_MS) { initStatus.await() } ?: return false
        if (status != TextToSpeech.SUCCESS) return false
        if (!configured) {
            val language = tts.setLanguage(Locale.US)
            if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) return false
            tts.setOnUtteranceProgressListener(listener)
            configured = true
        }
        return true
    }

    private fun finish(utteranceId: String?, spoken: Boolean) {
        if (utteranceId != null) pending.remove(utteranceId)?.invoke(spoken)
    }

    private companion object {
        const val INIT_TIMEOUT_MS = 5_000L
    }
}
