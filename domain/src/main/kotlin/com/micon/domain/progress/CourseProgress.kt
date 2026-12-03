package com.micon.domain.progress

import com.micon.domain.model.Course
import com.micon.domain.model.Lesson

enum class LessonStatus { LOCKED, OPEN, COMPLETED }

/** One lesson as the home screen shows it. */
data class LessonOverview(
    val id: String,
    val title: String,
    val summary: String?,
    val status: LessonStatus,
)

data class UnitOverview(
    val id: String,
    val title: String,
    val lessons: List<LessonOverview>,
)

data class CourseOverview(
    val id: String,
    val title: String,
    val level: String,
    val units: List<UnitOverview>,
) {
    val lessonCount: Int get() = units.sumOf { it.lessons.size }
    val completedCount: Int get() = units.sumOf { unit -> unit.lessons.count { it.status == LessonStatus.COMPLETED } }
}

/**
 * The lock rule. It is calculated from the list of completed lessons and
 * is not stored:
 * - The first lesson of a course is open.
 * - Every other lesson opens when the lesson before it is completed.
 * - The order is the order in `course.json`, across all units.
 */
object CourseProgress {

    /**
     * @param lessons the lesson files of the course by id, for titles and
     * summaries. A lesson that is not in the map is shown with its id.
     * @param completed the ids of the completed lessons.
     */
    fun overview(course: Course, lessons: Map<String, Lesson>, completed: Set<String>): CourseOverview {
        var previousCompleted = true // so that the first lesson is open
        val units = course.units.map { unit ->
            UnitOverview(
                id = unit.id,
                title = unit.title,
                lessons = unit.lessons.map { lessonId ->
                    val isCompleted = lessonId in completed
                    val status = when {
                        isCompleted -> LessonStatus.COMPLETED
                        previousCompleted -> LessonStatus.OPEN
                        else -> LessonStatus.LOCKED
                    }
                    previousCompleted = isCompleted
                    LessonOverview(
                        id = lessonId,
                        title = lessons[lessonId]?.title ?: lessonId,
                        summary = lessons[lessonId]?.summary,
                        status = status,
                    )
                },
            )
        }
        return CourseOverview(course.id, course.title, course.level, units)
    }
}
