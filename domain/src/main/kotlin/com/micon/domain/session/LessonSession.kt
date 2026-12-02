package com.micon.domain.session

import com.micon.domain.checker.CheckResult
import com.micon.domain.model.AnswerStep
import com.micon.domain.model.Lesson
import com.micon.domain.model.ListenStep
import com.micon.domain.model.MiniStoryStep
import com.micon.domain.model.RepeatStep
import com.micon.domain.model.SpokenQuestion

/**
 * One screen of a lesson. A mini-story step becomes several items: first
 * the story, then one item for each question.
 */
sealed interface SessionItem {
    data class Listen(val step: ListenStep) : SessionItem
    data class Repeat(val step: RepeatStep) : SessionItem
    data class Story(val step: MiniStoryStep) : SessionItem

    /** [story] is set when the question belongs to a mini-story. */
    data class Question(val question: SpokenQuestion, val story: MiniStoryStep? = null) : SessionItem

    /** True if the user must answer by voice on this item. */
    val needsSpeech: Boolean get() = this is Repeat || this is Question
}

data class SessionState(
    /** 1 for the first item. `total + 1` when the lesson is finished. */
    val position: Int,
    val total: Int,
    /** The current item, or `null` when the lesson is finished. */
    val item: SessionItem?,
    /** Spoken attempts on the current item. */
    val attempts: Int,
    /** The result of the last attempt on the current item. */
    val lastResult: CheckResult?,
    val canContinue: Boolean,
) {
    val finished: Boolean get() = item == null
}

/**
 * The rules of one run through a lesson: which item is next, how many
 * attempts were made, and when the user may continue.
 *
 * Continue rule:
 * - Listen and Story: after the audio has played once.
 * - Repeat and Question: when an answer passes, or after [maxAttempts]
 *   spoken attempts.
 *
 * Not thread-safe. Use it from one thread (the ViewModel's main thread).
 */
class LessonSession(lesson: Lesson, private val maxAttempts: Int = MAX_ATTEMPTS) {

    private val items: List<SessionItem> = lesson.steps.flatMap { step ->
        when (step) {
            is ListenStep -> listOf(SessionItem.Listen(step))
            is RepeatStep -> listOf(SessionItem.Repeat(step))
            is AnswerStep -> listOf(SessionItem.Question(step))
            is MiniStoryStep ->
                listOf(SessionItem.Story(step)) + step.questions.map { SessionItem.Question(it, story = step) }
        }
    }

    private var index = 0
    private var attempts = 0
    private var lastResult: CheckResult? = null
    private var unlocked = false

    private val current: SessionItem? get() = items.getOrNull(index)

    val state: SessionState
        get() = SessionState(
            position = index + 1,
            total = items.size,
            item = current,
            attempts = attempts,
            lastResult = lastResult,
            canContinue = unlocked,
        )

    /** Call when the audio of a Listen or Story item has played to the end. */
    fun markListened() {
        val item = current
        check(item is SessionItem.Listen || item is SessionItem.Story) { "The current item is not a listening item" }
        unlocked = true
    }

    /**
     * Call with the result of a spoken answer. A result without a
     * transcript (nothing was heard) is not an attempt and is ignored.
     */
    fun recordAttempt(result: CheckResult) {
        check(current?.needsSpeech == true) { "The current item does not take a spoken answer" }
        if (result.transcript.isBlank()) return
        attempts++
        lastResult = result
        if (result.passed || attempts >= maxAttempts) unlocked = true
    }

    /** Moves to the next item. Only allowed when `state.canContinue` is true. */
    fun next() {
        check(current != null) { "The lesson is already finished" }
        check(unlocked) { "Continue is locked: the user must speak first" }
        index++
        attempts = 0
        lastResult = null
        unlocked = false
    }

    companion object {
        const val MAX_ATTEMPTS = 3
    }
}
