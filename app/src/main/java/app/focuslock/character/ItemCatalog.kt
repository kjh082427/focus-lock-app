package app.focuslock.character

data class Item(
    val id: String,
    val cls: GameClass,
    val slot: Slot,
    val name: String,
    val price: Long,
    val basic: Boolean = false,
)

object ItemCatalog {
    private val W = GameClass.WARRIOR
    private val R = GameClass.ROGUE
    private val M = GameClass.MAGE

    val all: List<Item> = listOf(
        Item("warrior_body_basic", W, Slot.BODY, "기본 옷", 0, basic = true),
        Item("warrior_feet_basic", W, Slot.FEET, "기본 신발", 0, basic = true),
        Item("rogue_body_basic", R, Slot.BODY, "기본 옷", 0, basic = true),
        Item("rogue_feet_basic", R, Slot.FEET, "기본 신발", 0, basic = true),
        Item("mage_body_basic", M, Slot.BODY, "기본 옷", 0, basic = true),
        Item("mage_feet_basic", M, Slot.FEET, "기본 신발", 0, basic = true),

        Item("warrior_head_mailcoif", W, Slot.HEAD, "사슬 두건", 200),
        Item("warrior_head_nasal", W, Slot.HEAD, "코가리개 투구", 500),
        Item("warrior_head_greathelm", W, Slot.HEAD, "그레이트 헬름", 1000),
        Item("warrior_body_leather", W, Slot.BODY, "가죽 갑옷", 300),
        Item("warrior_body_chainmail", W, Slot.BODY, "사슬 갑옷", 800),
        Item("warrior_body_plate", W, Slot.BODY, "판금 갑옷", 1500),
        Item("warrior_weapon_ironsword", W, Slot.WEAPON, "철검", 250),
        Item("warrior_weapon_scimitar", W, Slot.WEAPON, "시미터", 700),
        Item("warrior_weapon_longsword", W, Slot.WEAPON, "장검", 1500),
        Item("warrior_feet_boots", W, Slot.FEET, "가죽 장화", 150),
        Item("warrior_feet_foldboots", W, Slot.FEET, "접은 장화", 400),
        Item("warrior_feet_plate", W, Slot.FEET, "판금 신발", 800),

        Item("rogue_head_bandana", R, Slot.HEAD, "두건", 200),
        Item("rogue_head_leathercap", R, Slot.HEAD, "가죽 모자", 500),
        Item("rogue_head_hood", R, Slot.HEAD, "천 후드", 1000),
        Item("rogue_body_vest", R, Slot.BODY, "민소매 조끼", 300),
        Item("rogue_body_cardigan", R, Slot.BODY, "가디건 차림", 800),
        Item("rogue_body_cloak", R, Slot.BODY, "낡은 망토", 1500),
        Item("rogue_weapon_dagger", R, Slot.WEAPON, "단검", 250),
        Item("rogue_weapon_spear", R, Slot.WEAPON, "창", 700),
        Item("rogue_weapon_longsword", R, Slot.WEAPON, "찌르기 장검", 1500),
        Item("rogue_feet_ghillies", R, Slot.FEET, "끈 신발", 150),
        Item("rogue_feet_rimboots", R, Slot.FEET, "테두리 장화", 400),
        Item("rogue_feet_tabi", R, Slot.FEET, "닌자 버선", 800),

        Item("mage_head_runeband", M, Slot.HEAD, "룬 머리띠", 200),
        Item("mage_head_wizardhat", M, Slot.HEAD, "마법사 모자", 500),
        Item("mage_head_celestialhat", M, Slot.HEAD, "별빛 모자", 1000),
        Item("mage_body_tunic", M, Slot.BODY, "긴팔 튜닉", 300),
        Item("mage_body_robe", M, Slot.BODY, "로브", 800),
        Item("mage_body_cape", M, Slot.BODY, "마법 망토", 1500),
        Item("mage_weapon_gnarledstaff", M, Slot.WEAPON, "나무 지팡이", 250),
        Item("mage_weapon_crystalstaff", M, Slot.WEAPON, "수정 지팡이", 700),
        Item("mage_weapon_diamondstaff", M, Slot.WEAPON, "다이아 지팡이", 1500),
        Item("mage_feet_slippers", M, Slot.FEET, "슬리퍼", 150),
        Item("mage_feet_sandals", M, Slot.FEET, "샌들", 400),
        Item("mage_feet_boots", M, Slot.FEET, "마법사 장화", 800),
    )

    private val byIdMap: Map<String, Item> = all.associateBy { it.id }

    fun byId(id: String): Item? = byIdMap[id]

    fun forClass(cls: GameClass, slot: Slot): List<Item> =
        all.filter { it.cls == cls && it.slot == slot && !it.basic }.sortedBy { it.price }

    fun basic(cls: GameClass, slot: Slot): Item? =
        all.firstOrNull { it.cls == cls && it.slot == slot && it.basic }
}
