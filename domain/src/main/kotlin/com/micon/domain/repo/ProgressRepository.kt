package com.micon.domain.repo

import kotlinx.coroutines.flow.Flow

/** Saves which lessons the user has completed. The app module stores it in a database. */
interface ProgressRepository {
    /** The ids of the completed lessons of a course. Sends a new set after every change. */
    fun completedLessons(courseId: String): Flow<Set<String>>

    /** Marks a lesson as completed. Doing it again changes nothing. */
    suspend fun markCompleted(courseId: String, lessonId: String)
}
