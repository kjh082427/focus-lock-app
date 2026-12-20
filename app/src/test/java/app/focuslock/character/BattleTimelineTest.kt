package app.focuslock.character

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleTimelineTest {
    @Test fun roundShape() {
        val expected = listOf(
            BattleFrame(Pose.IDLE, 0, MonsterPose.IDLE),
            BattleFrame(Pose.IDLE, 0, MonsterPose.IDLE),
            BattleFrame(Pose.ATK1, 0, MonsterPose.IDLE),
            BattleFrame(Pose.ATK2, 0, MonsterPose.IDLE),
            BattleFrame(Pose.ATK3, 0, MonsterPose.IDLE),
            BattleFrame(Pose.IDLE, 0, MonsterPose.DOWN),
            BattleFrame(Pose.IDLE, 0, MonsterPose.DOWN),
        )
        for (tick in 0L until 7L) {
            assertEquals("tick $tick", expected[tick.toInt()], BattleTimeline.frame(tick))
        }
    }

    @Test fun monstersCycle() {
        assertEquals(1, BattleTimeline.frame(7).monster)
        assertEquals(2, BattleTimeline.frame(14).monster)
        assertEquals(0, BattleTimeline.frame(21).monster)
    }

    @Test fun largeTickNoOverflow() {
        val f = BattleTimeline.frame(Long.MAX_VALUE)
        assertTrue(f.monster in 0..2)
    }
}
