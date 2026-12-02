package com.micon.domain.checker

import kotlin.test.Test
import kotlin.test.assertEquals

class TextNormalizerTest {

    private fun words(text: String) = TextNormalizer.words(text).joinToString(" ")

    @Test
    fun lowercaseAndPunctuation() {
        assertEquals("good morning thank you for coming", words("Good morning! Thank you, for coming."))
    }

    @Test
    fun shortFormAndDigitsMatchTheLongForm() {
        assertEquals("i am twenty six", words("I'm 26."))
        assertEquals("i am twenty six", words("i am twenty-six"))
    }

    @Test
    fun shortFormsBecomeLong() {
        assertEquals("do not worry it is fine", words("Don't worry, it's fine!"))
        assertEquals("let us go we have finished they will come i would like", words("Let's go, we've finished, they'll come, I'd like"))
        assertEquals("you are right she is not here", words("You're right, she isn't here"))
    }

    @Test
    fun irregularNegatives() {
        assertEquals("i can not i will not and i can not", words("I can't, I won't and I cannot"))
    }

    @Test
    fun possessiveKeepsOnlyTheName() {
        assertEquals("lena shop", words("Lena's shop"))
        assertEquals("the customers questions", words("the customers' questions"))
    }

    @Test
    fun curlyApostropheWorksLikeTheStraightOne() {
        assertEquals("i am ready", words("I’m ready"))
    }

    @Test
    fun otherApostrophesAreRemoved() {
        assertEquals("it is at ten oclock", words("It is at ten o'clock."))
    }

    @Test
    fun numbersFromZeroToNinetyNineBecomeWords() {
        assertEquals("zero ten nineteen forty ninety nine", words("0 10 19 40 99"))
        assertEquals("i have three years and 120 days", words("I have 3 years and 120 days"))
    }

    @Test
    fun emptyTextHasNoWords() {
        assertEquals(emptyList(), TextNormalizer.words("  ... "))
    }

    @Test
    fun wildcardIsKeptOnlyInPatterns() {
        assertEquals(listOf("help*", "customers"), TextNormalizer.pattern("Help* customers"))
        assertEquals(listOf("help"), TextNormalizer.words("help*"))
    }
}
