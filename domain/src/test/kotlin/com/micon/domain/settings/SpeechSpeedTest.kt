package com.micon.domain.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeechSpeedTest {

    @Test
    fun savedNameGivesTheSameSpeedBack() {
        for (speed in SpeechSpeed.entries) {
            assertEquals(speed, SpeechSpeed.fromName(speed.name))
        }
    }

    @Test
    fun missingOrUnknownNameGivesNormalSpeed() {
        assertEquals(SpeechSpeed.NORMAL, SpeechSpeed.fromName(null))
        assertEquals(SpeechSpeed.NORMAL, SpeechSpeed.fromName(""))
        assertEquals(SpeechSpeed.NORMAL, SpeechSpeed.fromName("TURBO"))
    }

    @Test
    fun normalIsTheEngineSpeedAndTheListGoesFromSlowToFast() {
        assertEquals(1.0f, SpeechSpeed.NORMAL.rate)
        val rates = SpeechSpeed.entries.map { it.rate }
        assertEquals(rates.sorted(), rates)
        assertTrue(rates.all { it in 0.5f..1.5f })
    }
}
