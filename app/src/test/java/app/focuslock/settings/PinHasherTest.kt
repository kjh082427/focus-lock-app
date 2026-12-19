package app.focuslock.settings

import org.junit.Assert.*
import org.junit.Test

class PinHasherTest {
    @Test fun differentSaltDifferentHash() {
        assertNotEquals(PinHasher.hash("1234", "aa"), PinHasher.hash("1234", "bb"))
        assertEquals(PinHasher.hash("1234", "aa"), PinHasher.hash("1234", "aa"))
    }

    @Test fun saltIs16BytesHexAndRandom() {
        val s = PinHasher.newSalt()
        assertTrue(Regex("[0-9a-f]{32}").matches(s))
        assertNotEquals(s, PinHasher.newSalt())
    }
}
