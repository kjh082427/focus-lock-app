package app.focuslock.character

enum class Pose(val suffix: String) { IDLE("idle"), ATK1("atk1"), ATK2("atk2"), ATK3("atk3") }

enum class MonsterPose(val suffix: String) { IDLE("idle"), DOWN("down") }

data class BattleFrame(val pose: Pose, val monster: Int, val monsterPose: MonsterPose)

object BattleTimeline {
    const val TICK_MS = 400L
    const val TICKS_PER_ROUND = 7
    const val MONSTERS = 3

    private val roundPoses = listOf(
        Pose.IDLE, Pose.IDLE, Pose.ATK1, Pose.ATK2, Pose.ATK3, Pose.IDLE, Pose.IDLE,
    )

    fun frame(tick: Long): BattleFrame {
        val round = tick / TICKS_PER_ROUND
        val step = (tick % TICKS_PER_ROUND).toInt()
        val monsterPose = if (step >= 5) MonsterPose.DOWN else MonsterPose.IDLE
        return BattleFrame(roundPoses[step], (round % MONSTERS).toInt(), monsterPose)
    }
}
