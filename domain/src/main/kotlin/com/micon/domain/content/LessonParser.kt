package com.micon.domain.content

import com.micon.domain.model.Course
import com.micon.domain.model.Lesson
import kotlinx.serialization.json.Json

/** A lesson or course file that does not follow docs/LESSON_FORMAT.md. */
class LessonFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Turns JSON text into lesson models. Strict on purpose: an unknown field
 * or step type is an error, so a typing mistake in a lesson file is found
 * at once.
 */
object LessonParser {

    private val json = Json { ignoreUnknownKeys = false }

    fun parseCourse(text: String): Course = decode("course") { json.decodeFromString<Course>(text) }

    fun parseLesson(text: String): Lesson = decode("lesson") { json.decodeFromString<Lesson>(text) }

    private inline fun <T> decode(what: String, block: () -> T): T =
        try {
            block()
        } catch (e: IllegalArgumentException) { // includes SerializationException
            throw LessonFormatException("Cannot read $what file: ${e.message}", e)
        }
}
