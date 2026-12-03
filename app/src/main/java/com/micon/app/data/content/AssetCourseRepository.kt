package com.micon.app.data.content

import android.content.res.AssetManager
import com.micon.domain.content.LessonParser
import com.micon.domain.model.Course
import com.micon.domain.model.Lesson
import com.micon.domain.repo.CourseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Reads courses and lessons from the app's assets (files packed into the
 * APK). Every folder in `courses/` that has a `course.json` is a course.
 * Reading files is done on a background thread (Dispatchers.IO).
 */
class AssetCourseRepository(private val assets: AssetManager) : CourseRepository {

    override suspend fun courses(): List<Course> = withContext(Dispatchers.IO) {
        assets.list(ROOT).orEmpty().sorted().mapNotNull { folder ->
            val text = try {
                read("$ROOT/$folder/course.json")
            } catch (e: IOException) {
                return@mapNotNull null // not a course folder
            }
            LessonParser.parseCourse(text)
        }
    }

    override suspend fun lesson(courseId: String, lessonId: String): Lesson = withContext(Dispatchers.IO) {
        LessonParser.parseLesson(read("$ROOT/$courseId/lessons/$lessonId.json"))
    }

    private fun read(path: String): String = assets.open(path).bufferedReader().use { it.readText() }

    private companion object {
        const val ROOT = "courses"
    }
}
