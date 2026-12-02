package com.micon.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One lesson file. See docs/LESSON_FORMAT.md. */
@Serializable
data class Lesson(
    val formatVersion: Int,
    val id: String,
    val title: String,
    val summary: String? = null,
    val steps: List<Step>,
)

/** A lesson step. The JSON field "type" selects the class. */
@Serializable
sealed interface Step {
    val id: String
}

/** Hear a short dialogue. The user does not speak. */
@Serializable
@SerialName("listen")
data class ListenStep(
    override val id: String,
    val title: String? = null,
    val lines: List<DialogueLine>,
) : Step

@Serializable
data class DialogueLine(
    val speaker: String,
    val text: String,
)

/** Hear one sentence and say it back. */
@Serializable
@SerialName("repeat")
data class RepeatStep(
    override val id: String,
    val text: String,
    val minSimilarity: Double = DEFAULT_MIN_SIMILARITY,
) : Step {
    companion object {
        const val DEFAULT_MIN_SIMILARITY = 0.8
    }
}

/** Answer a question in your own words. */
@Serializable
@SerialName("answer")
data class AnswerStep(
    override val id: String,
    override val question: String,
    override val hint: String? = null,
    override val check: AnswerCheck,
    override val modelAnswers: List<String>,
) : Step, SpokenQuestion

/** Hear a short story, then answer questions about it. */
@Serializable
@SerialName("miniStory")
data class MiniStoryStep(
    override val id: String,
    val title: String? = null,
    val story: String,
    val questions: List<StoryQuestion>,
) : Step

@Serializable
data class StoryQuestion(
    override val id: String,
    override val question: String,
    override val hint: String? = null,
    override val check: AnswerCheck,
    override val modelAnswers: List<String>,
) : SpokenQuestion

/** A question the user answers by voice: an Answer step or a mini-story question. */
interface SpokenQuestion {
    val id: String
    val question: String
    val hint: String?
    val check: AnswerCheck
    val modelAnswers: List<String>
}

/** How a spoken answer is checked. */
@Serializable
data class AnswerCheck(
    val keywordGroups: List<KeywordGroup>,
    /** How many groups must be found. `null` means all of them. */
    val minGroups: Int? = null,
    val minWords: Int = 1,
) {
    val requiredGroups: Int get() = minGroups ?: keywordGroups.size
}

/** One idea the answer should contain. Found if any one of [anyOf] is in the answer. */
@Serializable
data class KeywordGroup(
    val label: String,
    val anyOf: List<String>,
)
