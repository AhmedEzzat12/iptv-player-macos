package app.tuner.tv.designsystem

import kotlin.test.Test
import kotlin.test.assertEquals

class WordingTest {
    @Test fun timeLeftReadsAsMinutesAndHours() {
        assertEquals(listOf("1 min left", "1 min left", "38 min left", "1 h left", "1 h 12 min left"),
            listOf(0.0, 19.0, 38 * 60.0, 3600.0, 72 * 60.0).map(::timeLeft))
    }
}
