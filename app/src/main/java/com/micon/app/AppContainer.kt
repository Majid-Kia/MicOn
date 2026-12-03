package com.micon.app

import android.content.Context
import com.micon.app.data.speech.AndroidSpeechToText
import com.micon.app.data.speech.AndroidTextSpeaker
import com.micon.domain.speech.SpeechToText
import com.micon.domain.speech.TextSpeaker

/**
 * Manual dependency injection: the one place that decides which class is
 * used for each interface. To replace a part (for example the speech
 * recognizer), change one line here.
 */
class AppContainer(context: Context) {
    val textSpeaker: TextSpeaker = AndroidTextSpeaker(context)
    val speechToText: SpeechToText = AndroidSpeechToText(context)
}
