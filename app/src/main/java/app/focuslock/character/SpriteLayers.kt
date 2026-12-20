package app.focuslock.character

object SpriteLayers {
    /** 그림 한 장의 원본 크기(px). 앱에서 scale배로 키운다. */
    const val SPRITE_PX = 128

    /** 아래에서 위 순서로 겹친다. */
    val ORDER = listOf(Slot.FEET, Slot.BODY, Slot.HEAD, Slot.WEAPON)

    val MONSTER_NAMES = listOf("skeleton", "zombie", "orc")

    const val BACKGROUND = "bg_field"

    /** 몸 → 장착 슬롯 순서의 그림 이름. 장착 안 된 슬롯은 건너뛴다. */
    fun character(cls: GameClass, gender: Gender, equipped: Map<Slot, String>, pose: Pose): List<String> =
        listOf("${cls.id}_${gender.id}_base_${pose.suffix}") +
            ORDER.mapNotNull { slot -> equipped[slot]?.let { "${it}_${gender.id}_${pose.suffix}" } }

    fun monster(index: Int, pose: MonsterPose): String =
        "monster_${MONSTER_NAMES[Math.floorMod(index, MONSTER_NAMES.size)]}_${pose.suffix}"
}
