package com.micon.domain.checker

import com.micon.domain.model.SpokenQuestion

/**
 * Checks what the user said. The UI uses only this interface, so the
 * checker can be replaced later (for example by an AI service).
 *
 * `alternatives` are the possible transcripts from the speech recognizer,
 * best guess first. The checker uses the one that scores best.
 *
 * The functions are `suspend` so that a checker that calls a network
 * service fits the same interface.
 */
interface AnswerChecker {
    suspend fun checkRepeat(alternatives: List<String>, target: String, minSimilarity: Double): CheckResult
    suspend fun checkAnswer(alternatives: List<String>, question: SpokenQuestion): CheckResult
}

data class CheckResult(
    val passed: Boolean,
    /** The transcript that was checked. Empty if nothing was heard. */
    val transcript: String,
    /** What was good: labels of the keyword groups that were found. */
    val good: List<String>,
    /** What was missing: group labels (Answer) or words (Repeat). */
    val missing: List<String>,
    /** The answer to show and speak in the feedback. */
    val modelAnswer: String,
    /** The answer failed because it had fewer words than the question asks for. */
    val tooShort: Boolean = false,
)
