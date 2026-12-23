package app.focuslock.character

enum class Pose(val suffix: String) {
    IDLE("idle"), WALK1("walk1"), WALK2("walk2"), WALK3("walk3"), WALK4("walk4"),
    ATK1("atk1"), ATK2("atk2"), ATK3("atk3"),
    /** 맨손 마법(무기 없는 법사만). */
    CAST1("cast1"), CAST2("cast2"), CAST3("cast3");

    companion object {
        val WALK = listOf(WALK1, WALK2, WALK3, WALK4)
    }
}

enum class MonsterPose(val suffix: String) {
    IDLE("idle"), WALK1("walk1"), WALK2("walk2"), WALK3("walk3"), WALK4("walk4"), DOWN("down");

    companion object {
        val WALK = listOf(WALK1, WALK2, WALK3, WALK4)
    }
}

/** [distance]: 캐릭터 중심에서 떨어진 거리(그림 픽셀). */
data class MonsterView(val index: Long, val distance: Float, val down: Boolean, val alpha: Float)

/** [attackMs]: 공격 시작 뒤 흐른 시간. 걷는 중이면 -1. */
data class BattleFrame(val round: Long, val scroll: Float, val attackMs: Long, val monsters: List<MonsterView>) {
    val attacking get() = attackMs >= 0
}

/**
 * 방치형 전투: 캐릭터는 계속 걷고, 몬스터가 앞에서 다가와 사거리에 닿으면 멈춰서 쓰러뜨린다.
 * 경과 시간만으로 정해지는 순수 계산이라 저장할 상태가 없다. 한 판 길이는 사거리와 무관해서
 * 직업에 따른 유불리가 없다(연출일 뿐, 캐시와도 무관).
 */
object BattleScript {
    const val APPROACH_MS = 2600L
    const val ATTACK_MS = 640L
    const val HIT_MS = 400L
    const val ROUND_MS = APPROACH_MS + ATTACK_MS
    /** 몬스터 사이 간격(그림 픽셀). */
    const val SPACING = 150f
    /** 다가오는 거리 중 캐릭터가 걸어서 좁히는 몫 = 땅이 흐르는 거리. */
    private const val GROUND_PER_ROUND = 96
    /** 원경(4배 느림)까지 256픽셀 타일이 딱 맞아떨어지는 주기. */
    const val SCROLL_WRAP = 1024

    fun frame(ms: Long, range: Int): BattleFrame {
        val round = ms / ROUND_MS
        val t = ms % ROUND_MS
        val walked = (t.coerceAtMost(APPROACH_MS)).toFloat() / APPROACH_MS
        val attackMs = if (t >= APPROACH_MS) t - APPROACH_MS else -1
        val ground = walked * GROUND_PER_ROUND
        val scroll = ((round * GROUND_PER_ROUND) % SCROLL_WRAP + ground) % SCROLL_WRAP
        val monsters = buildList {
            if (round > 0 && walked < 0.6f) add(MonsterView(round - 1, range - ground, true, 1f - walked / 0.6f))
            for (i in 0..2) add(
                MonsterView(round + i, range + SPACING * (i + 1 - walked), i == 0 && attackMs >= HIT_MS, 1f),
            )
        }
        return BattleFrame(round, scroll, attackMs, monsters)
    }

    /** 공격 그림 0~2. */
    fun attackStep(attackMs: Long): Int = if (attackMs < 160) 0 else if (attackMs < HIT_MS) 1 else 2
}

fun attackPose(cls: GameClass, armed: Boolean, step: Int): Pose =
    if (cls == GameClass.MAGE && !armed) listOf(Pose.CAST1, Pose.CAST2, Pose.CAST3)[step]
    else listOf(Pose.ATK1, Pose.ATK2, Pose.ATK3)[step]

/** 공격 이펙트 종류(그림 이름 fx_<종류>1~3). 법사는 지팡이마다 마법이 다르다. */
fun effectFor(cls: GameClass, weaponId: String?): String = when (cls) {
    GameClass.WARRIOR -> "slash"
    GameClass.ROGUE -> "stab"
    GameClass.MAGE -> when (weaponId) {
        null -> "orb"
        "mage_weapon_crystalstaff" -> "ice"
        "mage_weapon_diamondstaff" -> "bolt"
        else -> "fire"
    }
}
