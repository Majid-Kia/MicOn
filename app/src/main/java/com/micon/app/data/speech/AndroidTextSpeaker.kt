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

/**
 * [TextSpeaker] with Android's built-in text-to-speech.
 *
 * If the engine does not start or has no English voice, speak() returns
 * false and the engine is dropped. The next speak() starts a new one. So
 * after the user has fixed the phone's text-to-speech settings, the app
 * can speak again without a restart.
 */
class AndroidTextSpeaker(context: Context) : TextSpeaker {

    private val appContext = context.applicationContext

    /** One start of the text-to-speech engine. */
    private inner class Engine {
        // The engine starts in the background. This becomes its start result.
        val initStatus = CompletableDeferred<Int>()
        val tts = TextToSpeech(appContext) { status -> initStatus.complete(status) }
        var configured = false
    }

    // Utterances that are being spoken: id -> what to do when it ends.
    private val pending = ConcurrentHashMap<String, (Boolean) -> Unit>()

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}

        override fun onDone(utteranceId: String?) = finish(utteranceId, spoken = true)

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = finish(utteranceId, spoken = false)

        override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId, spoken = false)

        override fun onStop(utteranceId: String?, interrupted: Boolean) = finish(utteranceId, spoken = false)
    }

    // Started with the app, so it is ready when the first lesson opens.
    @Volatile
    private var engine: Engine? = Engine()

    override suspend fun speak(text: String, options: SpeakOptions): Boolean {
        if (text.isBlank()) return true
        val tts = prepare() ?: return false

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
        engine?.tts?.stop()
        // Do not depend on the engine to report the stop.
        pending.keys.toList().forEach { finish(it, spoken = false) }
    }

    /** Waits for the engine and selects the English voice. Null if that is not possible. */
    private suspend fun prepare(): TextToSpeech? {
        val current = engine ?: Engine().also { engine = it }

        // Null here means: still starting. Keep the engine and try again at the next call.
        val status = withTimeoutOrNull(INIT_TIMEOUT_MS) { current.initStatus.await() } ?: return null
        if (status != TextToSpeech.SUCCESS) return drop(current)

        if (!current.configured) {
            val language = current.tts.setLanguage(Locale.US)
            if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                return drop(current)
            }
            current.tts.setOnUtteranceProgressListener(listener)
            current.configured = true
        }
        return current.tts
    }

    /** Closes an engine that cannot be used, so that the next speak() starts a new one. */
    private fun drop(broken: Engine): TextToSpeech? {
        broken.tts.shutdown()
        if (engine === broken) engine = null
        return null
    }

    private fun finish(utteranceId: String?, spoken: Boolean) {
        if (utteranceId != null) pending.remove(utteranceId)?.invoke(spoken)
    }

    private companion object {
        const val INIT_TIMEOUT_MS = 5_000L
    }
}
