package com.micon.domain.repo

import com.micon.domain.model.Course
import com.micon.domain.model.Lesson

/** Loads the lesson content. The app module reads it from the assets. */
interface CourseRepository {
    /** All courses that are packed into the app. */
    suspend fun courses(): List<Course>

    suspend fun lesson(courseId: String, lessonId: String): Lesson
}
