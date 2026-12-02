package com.micon.domain.content

import com.micon.domain.checker.KeywordAnswerChecker
import com.micon.domain.checker.TextNormalizer
import com.micon.domain.model.AnswerCheck
import com.micon.domain.model.AnswerStep
import com.micon.domain.model.Course
import com.micon.domain.model.Lesson
import com.micon.domain.model.ListenStep
import com.micon.domain.model.MiniStoryStep
import com.micon.domain.model.RepeatStep
import com.micon.domain.model.SpokenQuestion

/**
 * Checks the rules of docs/LESSON_FORMAT.md that the JSON parser cannot
 * check. Every function returns a list of problems; an empty list means
 * the content is valid.
 */
object LessonValidator {

    const val FORMAT_VERSION = 1

    private val ID_PATTERN = Regex("[a-z0-9]+(-[a-z0-9]+)*")
    private val LEVELS = setOf("A1", "A2", "B1", "B2", "C1", "C2")
    private val checker = KeywordAnswerChecker()

    /**
     * @param folderName the course folder; must be the same as the course id.
     * @param lessonFileIds the lesson files in the folder, without ".json".
     */
    fun validateCourse(course: Course, folderName: String, lessonFileIds: Set<String>): List<String> {
        val problems = mutableListOf<String>()
        checkVersion(course.formatVersion, problems)
        checkId("course id", course.id, problems)
        if (course.id != folderName) problems += "course id \"${course.id}\" is not the folder name \"$folderName\""
        if (course.title.isBlank()) problems += "course title is empty"
        if (course.level !in LEVELS) problems += "level \"${course.level}\" is not one of $LEVELS"
        if (course.topic.isBlank()) problems += "topic is empty"
        if (course.language.isBlank()) problems += "language is empty"
        if (course.units.isEmpty()) problems += "course has no units"
        reportDuplicates("unit id", course.units.map { it.id }, problems)

        for (unit in course.units) {
            checkId("unit id", unit.id, problems)
            if (unit.title.isBlank()) problems += "unit ${unit.id}: title is empty"
            if (unit.lessons.isEmpty()) problems += "unit ${unit.id}: has no lessons"
        }

        val listed = course.units.flatMap { it.lessons }
        reportDuplicates("lesson id in course.json", listed, problems)
        for (id in listed.distinct()) {
            if (id !in lessonFileIds) problems += "lesson \"$id\" is listed in course.json but has no file"
        }
        for (id in lessonFileIds.sorted()) {
            if (id !in listed) problems += "lesson file \"$id.json\" is not listed in course.json"
        }
        return problems
    }

    /** @param expectedId the file name without ".json", if known. */
    fun validateLesson(lesson: Lesson, expectedId: String? = null): List<String> {
        val problems = mutableListOf<String>()
        checkVersion(lesson.formatVersion, problems)
        checkId("lesson id", lesson.id, problems)
        if (expectedId != null && lesson.id != expectedId) {
            problems += "lesson id \"${lesson.id}\" is not the file name \"$expectedId\""
        }
        if (lesson.title.isBlank()) problems += "lesson title is empty"
        if (lesson.steps.isEmpty()) problems += "lesson has no steps"
        reportDuplicates("step id", lesson.steps.map { it.id }, problems)

        for (step in lesson.steps) {
            val where = "step ${step.id}"
            checkId("step id", step.id, problems)
            when (step) {
                is ListenStep -> {
                    if (step.lines.isEmpty()) problems += "$where: has no lines"
                    step.lines.forEachIndexed { index, line ->
                        if (line.speaker.isBlank()) problems += "$where: line ${index + 1} has no speaker"
                        if (line.text.isBlank()) problems += "$where: line ${index + 1} has no text"
                    }
                }
                is RepeatStep -> {
                    if (TextNormalizer.words(step.text).isEmpty()) problems += "$where: text has no words"
                    if (step.minSimilarity <= 0.0 || step.minSimilarity > 1.0) {
                        problems += "$where: minSimilarity must be more than 0 and at most 1"
                    }
                }
                is AnswerStep -> checkQuestion(where, step, problems)
                is MiniStoryStep -> {
                    if (step.story.isBlank()) problems += "$where: story is empty"
                    if (step.questions.isEmpty()) problems += "$where: has no questions"
                    reportDuplicates("$where: question id", step.questions.map { it.id }, problems)
                    for (question in step.questions) {
                        checkId("question id", question.id, problems)
                        checkQuestion("$where, question ${question.id}", question, problems)
                    }
                }
            }
        }
        return problems
    }

    private fun checkQuestion(where: String, question: SpokenQuestion, problems: MutableList<String>) {
        if (question.question.isBlank()) problems += "$where: question is empty"
        if (question.hint?.isBlank() == true) problems += "$where: hint is empty"

        val checkIsValid = checkAnswerCheck(where, question.check, problems)

        if (question.modelAnswers.isEmpty()) problems += "$where: has no model answers"
        question.modelAnswers.forEachIndexed { index, answer ->
            when {
                answer.isBlank() -> problems += "$where: model answer ${index + 1} is empty"
                checkIsValid && !checker.passesKeywordRule(answer, question.check) ->
                    problems += "$where: model answer ${index + 1} does not pass its own check"
            }
        }
    }

    /** Returns true if the check itself is well-formed. */
    private fun checkAnswerCheck(where: String, check: AnswerCheck, problems: MutableList<String>): Boolean {
        val before = problems.size
        if (check.keywordGroups.isEmpty()) problems += "$where: check has no keyword groups"
        if (check.minWords < 1) problems += "$where: minWords must be at least 1"
        check.minGroups?.let {
            if (it < 1 || it > check.keywordGroups.size) {
                problems += "$where: minGroups is $it but there are ${check.keywordGroups.size} groups"
            }
        }
        for (group in check.keywordGroups) {
            val label = group.label.ifBlank { "(no label)" }
            if (group.label.isBlank()) problems += "$where: a keyword group has no label"
            if (group.anyOf.isEmpty()) problems += "$where: group \"$label\" has no keywords"
            for (keyword in group.anyOf) {
                val words = TextNormalizer.pattern(keyword)
                when {
                    words.isEmpty() -> problems += "$where: group \"$label\" has an empty keyword"
                    words.any { it == "*" || it.dropLast(1).contains('*') } ->
                        problems += "$where: keyword \"$keyword\": * is only allowed at the end of a word"
                }
            }
        }
        return problems.size == before
    }

    private fun checkVersion(version: Int, problems: MutableList<String>) {
        if (version != FORMAT_VERSION) problems += "formatVersion is $version, expected $FORMAT_VERSION"
    }

    private fun checkId(what: String, id: String, problems: MutableList<String>) {
        if (!ID_PATTERN.matches(id)) {
            problems += "$what \"$id\": use only lowercase letters, digits and - between them"
        }
    }

    private fun reportDuplicates(what: String, ids: List<String>, problems: MutableList<String>) {
        ids.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.forEach {
            problems += "$what \"$it\" is used more than once"
        }
    }
}
