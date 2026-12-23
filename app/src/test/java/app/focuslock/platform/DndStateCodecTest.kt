package app.focuslock.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DndStateCodecTest {
    @Test fun roundTrip() {
        val s = DndState(2, 12, 1, 2, 31)
        assertEquals("2,12,1,2,31", DndStateCodec.encode(s))
        assertEquals(s, DndStateCodec.decode(DndStateCodec.encode(s)))
    }

    @Test fun invalidInputsGiveNull() {
        listOf(null, "", "  ", "abc", "1,2,3,4", "1,2,3,4,5,6", "1,2,x,4,5").forEach {
            assertNull(it, DndStateCodec.decode(it))
        }
    }
}
