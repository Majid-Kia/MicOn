package com.micon.domain.progress

import com.micon.domain.model.Course
import com.micon.domain.model.CourseUnit
import com.micon.domain.model.Lesson
import com.micon.domain.model.RepeatStep
import com.micon.domain.progress.LessonStatus.COMPLETED
import com.micon.domain.progress.LessonStatus.LOCKED
import com.micon.domain.progress.LessonStatus.OPEN
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CourseProgressTest {

    private val course = Course(
        formatVersion = 1,
        id = "b1-demo",
        title = "Demo course",
        level = "B1",
        topic = "demo",
        language = "en-US",
        units = listOf(
            CourseUnit("u01", "Unit 1", listOf("a", "b")),
            CourseUnit("u02", "Unit 2", listOf("c", "d")),
        ),
    )

    private val lessons = listOf("a", "b", "c").associateWith { id ->
        Lesson(1, id, "Lesson $id", "About $id", listOf(RepeatStep("s1", "Hello.")))
    }

    private fun statuses(vararg completed: String): List<LessonStatus> =
        CourseProgress.overview(course, lessons, completed.toSet()).units.flatMap { it.lessons }.map { it.status }

    @Test
    fun onAFreshInstallOnlyTheFirstLessonIsOpen() {
        assertEquals(listOf(OPEN, LOCKED, LOCKED, LOCKED), statuses())
    }

    @Test
    fun finishingALessonOpensTheNextOne() {
        assertEquals(listOf(COMPLETED, OPEN, LOCKED, LOCKED), statuses("a"))
    }

    @Test
    fun theLastLessonOfAUnitOpensTheFirstLessonOfTheNextUnit() {
        assertEquals(listOf(COMPLETED, COMPLETED, OPEN, LOCKED), statuses("a", "b"))
    }

    @Test
    fun everythingCompleted() {
        assertEquals(listOf(COMPLETED, COMPLETED, COMPLETED, COMPLETED), statuses("a", "b", "c", "d"))
    }

    @Test
    fun aCompletedLessonStaysCompletedEvenIfAnEarlierOneIsNot() {
        // Can happen when lessons are added to a course later.
        assertEquals(listOf(OPEN, LOCKED, COMPLETED, OPEN), statuses("c"))
    }

    @Test
    fun unknownCompletedIdsAreIgnored() {
        assertEquals(listOf(OPEN, LOCKED, LOCKED, LOCKED), statuses("old-lesson"))
    }

    @Test
    fun overviewHasTitlesSummariesAndCounts() {
        val overview = CourseProgress.overview(course, lessons, setOf("a"))

        assertEquals("Demo course", overview.title)
        assertEquals("B1", overview.level)
        assertEquals(listOf("Unit 1", "Unit 2"), overview.units.map { it.title })
        assertEquals(4, overview.lessonCount)
        assertEquals(1, overview.completedCount)

        val first = overview.units[0].lessons[0]
        assertEquals("Lesson a", first.title)
        assertEquals("About a", first.summary)

        // "d" has no lesson file in this test: its id is shown instead of a title.
        val last = overview.units[1].lessons[1]
        assertEquals("d", last.title)
        assertNull(last.summary)
    }
}
