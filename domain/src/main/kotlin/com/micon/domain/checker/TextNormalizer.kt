package com.micon.domain.checker

import java.util.Locale

/**
 * Cleans text before it is compared. The transcript and the keywords go
 * through the same clean-up, so "I'm 26." and "i am twenty-six" become the
 * same list of words.
 */
object TextNormalizer {

    /** The words of a transcript or a sentence. */
    fun words(text: String): List<String> = tokenize(text, keepWildcard = false)

    /** The words of a keyword. A `*` at the end of a word is kept ("help*"). */
    fun pattern(keyword: String): List<String> = tokenize(keyword, keepWildcard = true)

    private fun tokenize(text: String, keepWildcard: Boolean): List<String> {
        val cleaned = buildString(text.length) {
            for (ch in text.lowercase(Locale.ROOT)) {
                append(
                    when {
                        ch.isLetterOrDigit() -> ch
                        ch == '\'' || ch == '’' || ch == '‘' || ch == '`' -> '\''
                        ch == '*' && keepWildcard -> ch
                        else -> ' ' // punctuation and hyphens separate words
                    },
                )
            }
        }
        return cleaned.split(' ').filter { it.isNotEmpty() }.flatMap(::expand)
    }

    /** Turns one raw token into one or more clean words. */
    private fun expand(rawToken: String): List<String> {
        val token = rawToken.trim('\'')
        if (token.isEmpty()) return emptyList()
        if (token == "cannot") return listOf("can", "not")
        if ('\'' !in token) return numberWords(token) ?: listOf(token)

        IRREGULAR[token]?.let { return it }
        for ((suffix, word) in SUFFIXES) {
            if (token.endsWith(suffix) && token.length > suffix.length) {
                return listOf(stripApostrophes(token.removeSuffix(suffix)), word)
            }
        }
        if (token.endsWith("'s")) {
            val stem = stripApostrophes(token.removeSuffix("'s"))
            // "she's" = "she is", but "Lena's" is a possessive: keep only the name.
            return if (stem in IS_WORDS) listOf(stem, "is") else listOf(stem)
        }
        return listOf(stripApostrophes(token)) // for example "o'clock" -> "oclock"
    }

    private fun stripApostrophes(text: String) = text.replace("'", "")

    /** "26" -> [twenty, six]. Only whole numbers from 0 to 99. */
    private fun numberWords(token: String): List<String>? {
        if (token.length > 2 || !token.all { it in '0'..'9' }) return null
        val value = token.toInt()
        return when {
            value < 20 -> listOf(ONES[value])
            value % 10 == 0 -> listOf(TENS[value / 10])
            else -> listOf(TENS[value / 10], ONES[value % 10])
        }
    }

    private val IRREGULAR = mapOf(
        "won't" to listOf("will", "not"),
        "can't" to listOf("can", "not"),
        "shan't" to listOf("shall", "not"),
        "let's" to listOf("let", "us"),
    )

    private val SUFFIXES = listOf(
        "n't" to "not",
        "'m" to "am",
        "'re" to "are",
        "'ve" to "have",
        "'ll" to "will",
        "'d" to "would",
    )

    private val IS_WORDS = setOf(
        "he", "she", "it", "that", "there", "what", "who", "where", "here", "how", "when",
    )

    private val ONES = listOf(
        "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen",
    )

    private val TENS = listOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety",
    )
}
