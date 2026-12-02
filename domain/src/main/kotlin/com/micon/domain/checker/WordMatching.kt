package com.micon.domain.checker

/** Word-level comparison of clean word lists (see [TextNormalizer]). */
internal object WordMatching {

    /**
     * True if [pattern] appears in [words] as whole words, together and in
     * order. A pattern word that ends with `*` matches any ending.
     */
    fun containsPhrase(words: List<String>, pattern: List<String>): Boolean {
        if (pattern.isEmpty() || pattern.size > words.size) return false
        for (start in 0..words.size - pattern.size) {
            if (pattern.indices.all { wordMatches(words[start + it], pattern[it]) }) return true
        }
        return false
    }

    private fun wordMatches(word: String, patternWord: String): Boolean =
        if (patternWord.endsWith("*")) word.startsWith(patternWord.dropLast(1)) else word == patternWord

    /**
     * For each word of [target]: was it said, in the right order? Uses the
     * longest common subsequence, so extra or missing words do not shift
     * the rest of the sentence.
     */
    fun matchedTargetWords(target: List<String>, spoken: List<String>): BooleanArray {
        val n = target.size
        val m = spoken.size
        // best[i][j] = longest common subsequence of target[i..] and spoken[j..]
        val best = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                best[i][j] = if (target[i] == spoken[j]) {
                    best[i + 1][j + 1] + 1
                } else {
                    maxOf(best[i + 1][j], best[i][j + 1])
                }
            }
        }
        val matched = BooleanArray(n)
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                target[i] == spoken[j] -> {
                    matched[i] = true
                    i++
                    j++
                }
                best[i + 1][j] >= best[i][j + 1] -> i++
                else -> j++
            }
        }
        return matched
    }

    /** Share of the [target] words that were said in order. 0.0 to 1.0. */
    fun similarity(target: List<String>, spoken: List<String>): Double {
        if (target.isEmpty()) return 0.0
        return matchedTargetWords(target, spoken).count { it }.toDouble() / target.size
    }
}
