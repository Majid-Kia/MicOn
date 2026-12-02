package com.micon.domain.content

import com.micon.domain.model.AnswerStep
import com.micon.domain.model.ListenStep
import com.micon.domain.model.MiniStoryStep
import com.micon.domain.model.RepeatStep
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Reads the real lesson files from the app's assets and checks every one.
 * A broken lesson file fails this test before the app is built.
 */
class CourseContentTest {

    private val coursesDir = File(
        checkNotNull(System.getProperty("micon.coursesDir")) { "micon.coursesDir is not set (see domain/build.gradle.kts)" },
    )

    private fun courseDirs(): List<File> =
        coursesDir.listFiles { file -> File(file, "course.json").isFile }.orEmpty().sortedBy { it.name }

    @Test
    fun thereIsAtLeastOneCourse() {
        assertTrue(courseDirs().isNotEmpty(), "no course found in $coursesDir")
    }

    @Test
    fun everyCourseAndLessonFileIsValid() {
        val problems = mutableListOf<String>()

        for (dir in courseDirs()) {
            val lessonFiles = File(dir, "lessons").listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }

            try {
                val course = LessonParser.parseCourse(File(dir, "course.json").readText())
                val fileIds = lessonFiles.map { it.nameWithoutExtension }.toSet()
                problems += LessonValidator.validateCourse(course, dir.name, fileIds).map { "${dir.name}/course.json: $it" }
            } catch (e: LessonFormatException) {
                problems += "${dir.name}/course.json: ${e.message}"
            }

            for (file in lessonFiles) {
                val name = "${dir.name}/lessons/${file.name}"
                try {
                    val lesson = LessonParser.parseLesson(file.readText())
                    problems += LessonValidator.validateLesson(lesson, file.nameWithoutExtension).map { "$name: $it" }
                } catch (e: LessonFormatException) {
                    problems += "$name: ${e.message}"
                }
            }
        }

        assertEquals(emptyList(), problems, problems.joinToString("\n", prefix = "\n"))
    }

    @Test
    fun exampleLessonHasAllFourStepTypes() {
        val file = File(coursesDir, "b1-job-interview/lessons/u01-l01-tell-me-about-yourself.json")
        val lesson = LessonParser.parseLesson(file.readText())

        assertEquals(7, lesson.steps.size)
        assertEquals(1, lesson.steps.count { it is ListenStep })
        assertEquals(3, lesson.steps.count { it is RepeatStep })
        assertEquals(2, lesson.steps.count { it is AnswerStep })
        assertEquals(10, lesson.steps.filterIsInstance<MiniStoryStep>().single().questions.size)
    }
}
