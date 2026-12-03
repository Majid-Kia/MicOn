package com.micon.app.data.progress

import com.micon.domain.repo.ProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** [ProgressRepository] that keeps the completed lessons in the Room database. */
class RoomProgressRepository(private val dao: LessonProgressDao) : ProgressRepository {

    override fun completedLessons(courseId: String): Flow<Set<String>> =
        dao.completedLessonIds(courseId).map { it.toSet() }

    override suspend fun markCompleted(courseId: String, lessonId: String) {
        dao.insert(LessonProgressEntity(courseId, lessonId, completedAt = System.currentTimeMillis()))
    }
}
