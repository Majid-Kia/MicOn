package com.micon.app.data.progress

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Room is Android's library for a local SQLite database. It needs three
 * things: an entity (one table row), a DAO (the queries), and the database
 * class. Room writes the real code for the DAO when the app is built.
 */

/** One row for each completed lesson. */
@Entity(tableName = "lesson_progress", primaryKeys = ["courseId", "lessonId"])
data class LessonProgressEntity(
    val courseId: String,
    val lessonId: String,
    /** Time of the first completion, in milliseconds since 1970. */
    val completedAt: Long,
)

@Dao
interface LessonProgressDao {
    /** Sends a new list every time the table changes. */
    @Query("SELECT lessonId FROM lesson_progress WHERE courseId = :courseId")
    fun completedLessonIds(courseId: String): Flow<List<String>>

    /** IGNORE: a lesson that is already in the table keeps its first row. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(progress: LessonProgressEntity)
}

@Database(entities = [LessonProgressEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun lessonProgressDao(): LessonProgressDao
}
