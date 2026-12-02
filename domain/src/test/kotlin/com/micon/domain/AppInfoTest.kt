package com.micon.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class AppInfoTest {
    @Test
    fun appNameIsMicOn() {
        assertEquals("MicOn", AppInfo.NAME)
    }
}
