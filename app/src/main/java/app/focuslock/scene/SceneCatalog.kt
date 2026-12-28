package app.focuslock.scene

/** 잠금 화면에 보이는 장면. 잠금 종류(LockMode)와는 다른 개념이다. */
enum class SceneMode(val id: String, val label: String, val tab: String) {
    RPG("rpg", "RPG", "캐릭터"), CAT("cat", "고양이 방", "고양이"), SNOW("snow", "눈사람 마을", "마을");

    companion object { fun of(id: String?): SceneMode = values().firstOrNull { it.id == id } ?: RPG }
}

/** [pick]: 여러 개 중 하나를 고르는 묶음. 아니면 사는 즉시 장면에 나타난다. */
enum class Group(val mode: SceneMode, val label: String, val pick: Boolean = false) {
    FURNITURE(SceneMode.CAT, "가구"), COAT(SceneMode.CAT, "고양이", true), WALL(SceneMode.CAT, "벽지", true),
    HERO(SceneMode.SNOW, "주인공", true), HOUSE(SceneMode.SNOW, "집"), DECOR(SceneMode.SNOW, "마을"), WEAR(SceneMode.SNOW, "눈사람 옷"),
}

data class SceneItem(val id: String, val group: Group, val name: String, val price: Long, val note: String? = null) {
    /** 처음부터 갖고 있는 것. */
    val basic get() = price == 0L
}

object SceneCatalog {
    val all: List<SceneItem> = listOf(
        SceneItem("cat_cushion", Group.FURNITURE, "방석", 150, "고양이가 여기서 잡니다"),
        SceneItem("cat_ball", Group.FURNITURE, "공", 150, "고양이가 갖고 놉니다"),
        SceneItem("cat_rug", Group.FURNITURE, "러그", 200),
        SceneItem("cat_plant", Group.FURNITURE, "화분", 250),
        SceneItem("cat_lamp", Group.FURNITURE, "스탠드", 300),
        SceneItem("cat_frames", Group.FURNITURE, "액자", 300),
        SceneItem("cat_table", Group.FURNITURE, "탁자", 350),
        SceneItem("cat_shelf", Group.FURNITURE, "책장", 400),
        SceneItem("cat_tent", Group.FURNITURE, "텐트", 700),
        SceneItem("cat_tower", Group.FURNITURE, "캣타워", 800, "고양이가 올라가 쉽니다"),
        SceneItem("cat_sofa", Group.FURNITURE, "소파", 1000),
        SceneItem("cat_wheel", Group.FURNITURE, "캣휠", 1200, "고양이가 달립니다"),

        SceneItem("cat_coat_cheese", Group.COAT, "치즈", 0),
        SceneItem("cat_coat_gray", Group.COAT, "회색 줄무늬", 600),
        SceneItem("cat_coat_black", Group.COAT, "검은 고양이", 900),
        SceneItem("cat_coat_white", Group.COAT, "흰 고양이", 1200),

        SceneItem("cat_wall_violet", Group.WALL, "보라", 0),
        SceneItem("cat_wall_mint", Group.WALL, "민트", 300),
        SceneItem("cat_wall_cream", Group.WALL, "크림", 300),
        SceneItem("cat_wall_rose", Group.WALL, "로즈", 500),

        SceneItem("snow_hero_kid", Group.HERO, "아이", 0),
        SceneItem("snow_hero_penguin", Group.HERO, "펭귄", 1500),
        SceneItem("snow_hero_bear", Group.HERO, "곰", 1500),

        SceneItem("snow_house_1", Group.HOUSE, "첫 번째 집", 0),
        SceneItem("snow_house_2", Group.HOUSE, "보라 집", 300),
        SceneItem("snow_house_3", Group.HOUSE, "청회색 집", 500),
        SceneItem("snow_house_4", Group.HOUSE, "모래색 집", 700),
        SceneItem("snow_house_5", Group.HOUSE, "붉은 집", 1000),
        SceneItem("snow_house_6", Group.HOUSE, "큰 집", 1500),

        SceneItem("snow_trees", Group.DECOR, "뒤쪽 나무", 200),
        SceneItem("snow_lamps", Group.DECOR, "가로등", 300),
        SceneItem("snow_pines", Group.DECOR, "큰 소나무", 400),
        SceneItem("snow_lights", Group.DECOR, "전구", 500),
        SceneItem("snow_pond", Group.DECOR, "언 연못", 600),

        SceneItem("snow_hat_knit", Group.WEAR, "털모자", 0),
        SceneItem("snow_scarf_red", Group.WEAR, "빨간 목도리", 0),
        SceneItem("snow_scarf_green", Group.WEAR, "초록 목도리", 150),
        SceneItem("snow_scarf_violet", Group.WEAR, "보라 목도리", 150),
        SceneItem("snow_scarf_gold", Group.WEAR, "금색 목도리", 250),
        SceneItem("snow_hat_top", Group.WEAR, "실크햇", 350),
        SceneItem("snow_hat_santa", Group.WEAR, "산타 모자", 500),
    )
    private val byId = all.associateBy { it.id }
    fun byId(id: String): SceneItem? = byId[id]
    fun of(g: Group): List<SceneItem> = all.filter { it.group == g }
    val basics: Set<String> = all.filter { it.basic }.map { it.id }.toSet()
    fun default(g: Group): String = all.first { it.group == g && it.basic }.id
}
