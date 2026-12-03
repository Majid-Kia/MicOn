package com.micon.app.data.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.micon.domain.speech.SpeechError
import com.micon.domain.speech.SpeechEvent
import com.micon.domain.speech.SpeechToText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.channels.awaitClose

/**
 * [SpeechToText] with Android's built-in speech recognizer.
 *
 * The recognizer is asked to work offline (on the phone). If that fails
 * before the user has spoken, for example because the offline language
 * pack is not installed, it starts again without that wish and uses the
 * internet. Android only allows the recognizer on the main thread.
 */
class AndroidSpeechToText(context: Context) : SpeechToText {

    private val appContext = context.applicationContext

    // Set to false after offline recognition has failed once.
    private var preferOffline = true

    // Closes the flow of the listening that is active now.
    private var closeActive: (() -> Unit)? = null

    override fun listen(languageTag: String): Flow<SpeechEvent> = callbackFlow {
        val problem = when {
            appContext.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED ->
                SpeechError.NO_PERMISSION
            !SpeechRecognizer.isRecognitionAvailable(appContext) -> SpeechError.UNAVAILABLE
            else -> null
        }
        if (problem != null) {
            trySend(SpeechEvent.Error(problem))
            close()
            awaitClose { }
            return@callbackFlow
        }

        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        var usingOffline = preferOffline
        var speechBegan = false

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                trySend(SpeechEvent.Ready)
            }

            override fun onBeginningOfSpeech() {
                speechBegan = true
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val text = transcripts(partialResults).firstOrNull() ?: return
                trySend(SpeechEvent.Partial(text))
            }

            override fun onResults(results: Bundle?) {
                val alternatives = transcripts(results)
                trySend(
                    if (alternatives.isEmpty()) {
                        SpeechEvent.Error(SpeechError.NOTHING_HEARD, "empty result")
                    } else {
                        SpeechEvent.Final(alternatives)
                    },
                )
                close()
            }

            override fun onError(error: Int) {
                if (usingOffline && !speechBegan && error in OFFLINE_FALLBACK_ERRORS) {
                    // Offline recognition does not work on this phone. Try once more with the internet.
                    preferOffline = false
                    usingOffline = false
                    launch {
                        delay(RETRY_DELAY_MS)
                        recognizer.startListening(recognizerIntent(languageTag, offline = false))
                    }
                    return
                }
                val mode = if (usingOffline) "offline preferred" else "online allowed"
                trySend(SpeechEvent.Error(mapError(error), "code $error, $mode"))
                close()
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        closeActive = { close() }
        recognizer.startListening(recognizerIntent(languageTag, offline = usingOffline))

        awaitClose {
            closeActive = null
            recognizer.destroy()
        }
    }.flowOn(Dispatchers.Main.immediate)

    override fun stop() {
        closeActive?.invoke()
    }

    private fun recognizerIntent(languageTag: String, offline: Boolean): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_ALTERNATIVES)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            if (offline) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }

    private fun transcripts(bundle: Bundle?): List<String> =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().filter { it.isNotBlank() }

    private fun mapError(error: Int): SpeechError = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechError.NOTHING_HEARD
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechError.NO_PERMISSION
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> SpeechError.NO_NETWORK
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> SpeechError.BUSY
        ERROR_LANGUAGE_NOT_SUPPORTED, ERROR_LANGUAGE_UNAVAILABLE -> SpeechError.UNAVAILABLE
        else -> SpeechError.OTHER
    }

    private companion object {
        const val MAX_ALTERNATIVES = 5
        const val RETRY_DELAY_MS = 200L

        // These two codes exist since Android 12. The numbers are used
        // directly because the app also runs on older versions.
        const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        const val ERROR_LANGUAGE_UNAVAILABLE = 13

        val OFFLINE_FALLBACK_ERRORS = setOf(
            SpeechRecognizer.ERROR_SERVER,
            SpeechRecognizer.ERROR_CLIENT,
            ERROR_LANGUAGE_NOT_SUPPORTED,
            ERROR_LANGUAGE_UNAVAILABLE,
        )
    }
}
