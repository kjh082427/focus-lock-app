package app.focuslock.character

/** [range]: 전투 연출의 공격 사거리(그림 픽셀). 보이는 모습만 다르고 결과는 같다. */
enum class GameClass(val id: String, val label: String, val range: Int) {
    WARRIOR("warrior", "전사", 36),
    ROGUE("rogue", "도적", 64),
    MAGE("mage", "법사", 140);

    companion object {
        fun of(id: String?): GameClass? = values().firstOrNull { it.id == id }
    }
}

enum class Gender(val id: String, val label: String) {
    MALE("male", "남"),
    FEMALE("female", "여");

    companion object {
        fun of(id: String?): Gender? = values().firstOrNull { it.id == id }
    }
}

enum class Slot(val id: String, val label: String, val clearable: Boolean) {
    HEAD("head", "머리", true),
    BODY("body", "몸", false),
    WEAPON("weapon", "무기", true),
    FEET("feet", "신발", false),
}
