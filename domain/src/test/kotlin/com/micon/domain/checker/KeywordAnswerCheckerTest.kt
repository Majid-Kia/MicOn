package com.micon.domain.checker

import com.micon.domain.model.AnswerCheck
import com.micon.domain.model.KeywordGroup
import com.micon.domain.model.StoryQuestion
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KeywordAnswerCheckerTest {

    private val checker = KeywordAnswerChecker()

    // ---- Repeat ----

    private val sentence = "I have three years of experience in a busy clothing shop."

    @Test
    fun repeat_exactSentencePasses() {
        val result = checker.repeatResult(listOf("I have three years of experience in a busy clothing shop"), sentence, 0.8)
        assertTrue(result.passed)
        assertEquals(emptyList(), result.missing)
        assertEquals(sentence, result.modelAnswer)
    }

    @Test
    fun repeat_oneMissingWordStillPasses() {
        val result = checker.repeatResult(listOf("I have 3 years of experience in a clothing shop"), sentence, 0.8)
        assertTrue(result.passed)
        assertEquals(listOf("busy"), result.missing)
    }

    @Test
    fun repeat_manyMissingWordsFail() {
        val result = checker.repeatResult(listOf("I have experience in a shop"), sentence, 0.8)
        assertFalse(result.passed)
        assertEquals(listOf("three", "years", "of", "busy", "clothing"), result.missing)
    }

    @Test
    fun repeat_fourOfFiveWordsIsExactlyTheLimit() {
        val result = checker.repeatResult(listOf("thank you for inviting"), "Thank you for inviting me.", 0.8)
        assertTrue(result.passed)
        assertEquals(listOf("me"), result.missing)
    }

    @Test
    fun repeat_wordOrderMatters() {
        val result = checker.repeatResult(listOf("me inviting for you thank"), "Thank you for inviting me.", 0.8)
        assertFalse(result.passed)
    }

    @Test
    fun repeat_usesTheBestAlternative() {
        val result = checker.repeatResult(
            listOf("thank you for the fighting me", "thank you for inviting me"),
            "Thank you for inviting me.",
            0.8,
        )
        assertTrue(result.passed)
        assertEquals("thank you for inviting me", result.transcript)
    }

    @Test
    fun repeat_nothingHeardFails() {
        val result = checker.repeatResult(emptyList(), "Thank you for inviting me.", 0.8)
        assertFalse(result.passed)
        assertEquals("", result.transcript)
        assertEquals(listOf("thank", "you", "for", "inviting", "me"), result.missing)
    }

    // ---- Answer ----

    private val aboutYourself = question(
        check = AnswerCheck(
            keywordGroups = listOf(
                KeywordGroup("your name", listOf("my name is", "i am")),
                KeywordGroup("your job", listOf("i work", "my job", "i am a")),
                KeywordGroup("your experience", listOf("experience", "year*", "worked")),
            ),
            minGroups = 2,
            minWords = 10,
        ),
        modelAnswer = "My name is Lena Novak, and I work as a sales assistant. I have three years of experience.",
    )

    @Test
    fun answer_enoughGroupsAndWordsPasses() {
        val result = checker.answerResult(listOf("My name is Sam and I work in a bank in the city"), aboutYourself)
        assertTrue(result.passed)
        assertEquals(listOf("your name", "your job"), result.good)
        assertEquals(listOf("your experience"), result.missing)
        assertFalse(result.tooShort)
    }

    @Test
    fun answer_tooShortFails() {
        val result = checker.answerResult(listOf("My name is Sam"), aboutYourself)
        assertFalse(result.passed)
        assertTrue(result.tooShort)
        assertEquals(listOf("your name"), result.good)
    }

    @Test
    fun answer_offTopicFailsAndListsEverythingAsMissing() {
        val result = checker.answerResult(listOf("I really like long walks on the beach with my dog"), aboutYourself)
        assertFalse(result.passed)
        assertFalse(result.tooShort)
        assertEquals(emptyList(), result.good)
        assertEquals(listOf("your name", "your job", "your experience"), result.missing)
    }

    @Test
    fun answer_shortFormInTranscriptMatchesLongKeyword() {
        val result = checker.answerResult(listOf("I'm Sam and I've worked in a bank for a long time"), aboutYourself)
        assertTrue(result.passed)
        assertEquals(listOf("your name", "your experience"), result.good)
    }

    @Test
    fun answer_withoutMinGroupsAllGroupsAreNeeded() {
        val q = question(
            check = AnswerCheck(listOf(KeywordGroup("helping", listOf("help*")), KeywordGroup("customers", listOf("customer*")))),
            modelAnswer = "Because she enjoys helping customers.",
        )
        assertFalse(checker.answerResult(listOf("she likes helping"), q).passed)
        assertTrue(checker.answerResult(listOf("she helps the customers"), q).passed)
    }

    @Test
    fun answer_keywordMatchesWholeWordsOnly() {
        val exact = question(AnswerCheck(listOf(KeywordGroup("work", listOf("work")))), "I work.")
        val wildcard = question(AnswerCheck(listOf(KeywordGroup("work", listOf("work*")))), "I work.")
        assertFalse(checker.answerResult(listOf("I worked there"), exact).passed)
        assertTrue(checker.answerResult(listOf("I worked there"), wildcard).passed)
    }

    @Test
    fun answer_phraseWordsMustBeTogether() {
        val q = question(AnswerCheck(listOf(KeywordGroup("your name", listOf("my name is")))), "My name is Lena.")
        assertFalse(checker.answerResult(listOf("my first name is Sam"), q).passed)
        assertTrue(checker.answerResult(listOf("well my name is Sam"), q).passed)
    }

    @Test
    fun answer_digitsMatchNumberWords() {
        val q = question(AnswerCheck(listOf(KeywordGroup("her age", listOf("twenty six")))), "She is twenty-six years old.")
        assertTrue(checker.answerResult(listOf("She is 26"), q).passed)
    }

    @Test
    fun answer_closeToModelAnswerPassesWithoutKeywords() {
        val q = question(AnswerCheck(listOf(KeywordGroup("the animal", listOf("zebra")))), "She works in a clothing shop.")
        val result = checker.answerResult(listOf("she works in a clothing shop"), q)
        assertTrue(result.passed)
        assertEquals(listOf("the animal"), result.missing)
    }

    @Test
    fun answer_usesTheAlternativeThatPasses() {
        val q = question(AnswerCheck(listOf(KeywordGroup("the size", listOf("small")))), "It is small.")
        val result = checker.answerResult(listOf("it is a mall", "it is small"), q)
        assertTrue(result.passed)
        assertEquals("it is small", result.transcript)
    }

    @Test
    fun answer_nothingHeardFails() {
        val result = checker.answerResult(listOf(" "), aboutYourself)
        assertFalse(result.passed)
        assertEquals("", result.transcript)
        assertEquals(listOf("your name", "your job", "your experience"), result.missing)
    }

    @Test
    fun keywordRuleAloneIgnoresTheModelAnswerShortcut() {
        val check = AnswerCheck(listOf(KeywordGroup("the animal", listOf("zebra"))))
        assertFalse(checker.passesKeywordRule("She works in a clothing shop.", check))
        assertTrue(checker.passesKeywordRule("It is a zebra.", check))
    }

    @Test
    fun interfaceFunctionsGiveTheSameResults() = runBlocking {
        val asInterface: AnswerChecker = checker
        assertEquals(
            checker.repeatResult(listOf("thank you"), "Thank you.", 0.8),
            asInterface.checkRepeat(listOf("thank you"), "Thank you.", 0.8),
        )
        assertEquals(
            checker.answerResult(listOf("My name is Sam"), aboutYourself),
            asInterface.checkAnswer(listOf("My name is Sam"), aboutYourself),
        )
    }

    private fun question(check: AnswerCheck, modelAnswer: String) = StoryQuestion(
        id = "q",
        question = "?",
        check = check,
        modelAnswers = listOf(modelAnswer),
    )
}
