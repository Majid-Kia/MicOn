package com.micon.app

import android.content.Context
import androidx.room.Room
import com.micon.app.data.content.AssetCourseRepository
import com.micon.app.data.progress.AppDatabase
import com.micon.app.data.progress.RoomProgressRepository
import com.micon.app.data.settings.PrefsSettingsRepository
import com.micon.app.data.speech.AndroidSpeechToText
import com.micon.app.data.speech.AndroidTextSpeaker
import com.micon.domain.checker.AnswerChecker
import com.micon.domain.checker.KeywordAnswerChecker
import com.micon.domain.repo.CourseRepository
import com.micon.domain.repo.ProgressRepository
import com.micon.domain.repo.SettingsRepository
import com.micon.domain.speech.SpeechToText
import com.micon.domain.speech.TextSpeaker

/**
 * Manual dependency injection: the one place that decides which class is
 * used for each interface. To replace a part (for example the speech
 * recognizer or the answer checker), change one line here.
 */
class AppContainer(context: Context) {
    private val database: AppDatabase =
        Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "micon.db").build()

    val textSpeaker: TextSpeaker = AndroidTextSpeaker(context)
    val speechToText: SpeechToText = AndroidSpeechToText(context)
    val answerChecker: AnswerChecker = KeywordAnswerChecker()
    val courseRepository: CourseRepository = AssetCourseRepository(context.assets)
    val progressRepository: ProgressRepository = RoomProgressRepository(database.lessonProgressDao())
    val settingsRepository: SettingsRepository = PrefsSettingsRepository(context)
}
