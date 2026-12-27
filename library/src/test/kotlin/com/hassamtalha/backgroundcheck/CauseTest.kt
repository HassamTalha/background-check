package com.hassamtalha.backgroundcheck

import org.junit.Assert.assertEquals
import org.junit.Test

class CauseTest {
    // The numbers from android.app.ApplicationExitInfo.
    @Test
    fun `turns the numbers of Android into a cause`() {
        val expected = mapOf(
            0 to Cause.KILLED_WITHOUT_REASON,
            1 to Cause.ITSELF,
            2 to Cause.KILLED_WITHOUT_REASON,
            3 to Cause.LOW_MEMORY,
            4 to Cause.CRASH,
            5 to Cause.CRASH,
            6 to Cause.FROZE,
            7 to Cause.CRASH,
            8 to Cause.CHANGED,
            9 to Cause.USED_TOO_MUCH,
            10 to Cause.PERSON,
            11 to Cause.PERSON,
            12 to Cause.SYSTEM,
            13 to Cause.SYSTEM,
            14 to Cause.SYSTEM,
            15 to Cause.CHANGED,
            16 to Cause.CHANGED,
        )
        assertEquals(expected, expected.mapValues { causeOf(it.key) })
    }

    @Test
    fun `takes a number from a later Android as the system`() {
        assertEquals(Cause.SYSTEM, causeOf(99))
    }
}
