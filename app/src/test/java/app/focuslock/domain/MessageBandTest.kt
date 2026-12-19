package app.focuslock.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MessageBandTest {
    private val min = 60_000L
    private val h = 60 * min

    @Test fun bands() {
        assertEquals("뭐해? 폰 부셔줘?", messageFor(0))
        assertEquals("뭐해? 폰 부셔줘?", messageFor(9 * min + 59_000))
        assertEquals("이럴거면 걍 앱 삭제해라", messageFor(10 * min))
        assertEquals("이럴거면 걍 앱 삭제해라", messageFor(30 * min - 1))
        assertEquals("진짜 안되겠다. 니 복지관 육교로 올라오셈 걍", messageFor(30 * min))
        assertEquals("진짜 안되겠다. 니 복지관 육교로 올라오셈 걍", messageFor(h - 1))
        assertEquals("애매하다 걍", messageFor(h))
        assertEquals("애매하다 걍", messageFor(2 * h - 1))
        assertEquals("특별히 오늘 브롤 허락해줄게", messageFor(2 * h))
        assertEquals("특별히 오늘 브롤 허락해줄게", messageFor(3 * h - 1))
        assertEquals("집중력 거의 노찬우 급이네", messageFor(3 * h))
        assertEquals("집중력 거의 노찬우 급이네", messageFor(20 * h))
    }
}
