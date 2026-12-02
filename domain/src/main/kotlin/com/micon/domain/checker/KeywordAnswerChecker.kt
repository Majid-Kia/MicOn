package com.micon.domain.checker

import com.micon.domain.model.AnswerCheck
import com.micon.domain.model.KeywordGroup
import com.micon.domain.model.SpokenQuestion

/**
 * The version 1 checker: keywords and word overlap. No network, no waiting.
 * The rules are described in docs/LESSON_FORMAT.md, "How answers are checked".
 */
class KeywordAnswerChecker : AnswerChecker {

    override suspend fun checkRepeat(
        alternatives: List<String>,
        target: String,
        minSimilarity: Double,
    ): CheckResult = repeatResult(alternatives, target, minSimilarity)

    override suspend fun checkAnswer(
        alternatives: List<String>,
        question: SpokenQuestion,
    ): CheckResult = answerResult(alternatives, question)

    /** Repeat: how many words of the target sentence were said, in order. */
    fun repeatResult(alternatives: List<String>, target: String, minSimilarity: Double): CheckResult {
        val targetWords = TextNormalizer.words(target)

        var bestTranscript = ""
        var bestMatched = BooleanArray(targetWords.size)
        var bestCount = -1
        for (alternative in alternatives.filter { it.isNotBlank() }) {
            val matched = WordMatching.matchedTargetWords(targetWords, TextNormalizer.words(alternative))
            val count = matched.count { it }
            if (count > bestCount) {
                bestTranscript = alternative
                bestMatched = matched
                bestCount = count
            }
        }

        val similarity = if (targetWords.isEmpty()) 0.0 else maxOf(bestCount, 0).toDouble() / targetWords.size
        return CheckResult(
            passed = similarity + EPSILON >= minSimilarity,
            transcript = bestTranscript,
            good = emptyList(),
            missing = targetWords.filterIndexed { index, _ -> !bestMatched[index] },
            modelAnswer = target,
        )
    }

    /** Answer and mini-story: keyword groups, or very close to a model answer. */
    fun answerResult(alternatives: List<String>, question: SpokenQuestion): CheckResult {
        val modelAnswer = question.modelAnswers.firstOrNull().orEmpty()
        val modelWordLists = question.modelAnswers.map(TextNormalizer::words)

        val best = alternatives
            .filter { it.isNotBlank() }
            .map { evaluate(it, question.check, modelWordLists) }
            .maxWithOrNull(compareBy<Evaluation>({ it.passed }, { it.found.size }, { it.wordCount }))
            ?: return CheckResult(
                passed = false,
                transcript = "",
                good = emptyList(),
                missing = question.check.keywordGroups.map { it.label },
                modelAnswer = modelAnswer,
            )

        return CheckResult(
            passed = best.passed,
            transcript = best.transcript,
            good = best.found.map { it.label },
            missing = question.check.keywordGroups.filter { it !in best.found }.map { it.label },
            modelAnswer = modelAnswer,
            tooShort = !best.passed && best.wordCount < question.check.minWords,
        )
    }

    /**
     * The keyword rule alone, without the "close to a model answer" shortcut.
     * The lesson validator uses it to make sure every model answer passes
     * its own check.
     */
    fun passesKeywordRule(text: String, check: AnswerCheck): Boolean {
        val words = TextNormalizer.words(text)
        return words.size >= check.minWords && foundGroups(words, check).size >= check.requiredGroups
    }

    private fun evaluate(transcript: String, check: AnswerCheck, modelWordLists: List<List<String>>): Evaluation {
        val words = TextNormalizer.words(transcript)
        val found = foundGroups(words, check)
        val keywordPass = words.size >= check.minWords && found.size >= check.requiredGroups
        val modelPass = modelWordLists.any {
            WordMatching.similarity(it, words) + EPSILON >= MODEL_ANSWER_SIMILARITY
        }
        return Evaluation(transcript, words.size, found, keywordPass || modelPass)
    }

    private fun foundGroups(words: List<String>, check: AnswerCheck): List<KeywordGroup> =
        check.keywordGroups.filter { group ->
            group.anyOf.any { keyword -> WordMatching.containsPhrase(words, TextNormalizer.pattern(keyword)) }
        }

    private class Evaluation(
        val transcript: String,
        val wordCount: Int,
        val found: List<KeywordGroup>,
        val passed: Boolean,
    )

    companion object {
        /** An answer this close to a model answer passes without keywords. */
        const val MODEL_ANSWER_SIMILARITY = 0.8

        /** Guards against rounding, so that 4 of 5 words counts as 0.8. */
        private const val EPSILON = 1e-9
    }
}
