package app.focuslock.character

enum class GameClass(val id: String, val label: String) {
    WARRIOR("warrior", "전사"),
    ROGUE("rogue", "도적"),
    MAGE("mage", "법사");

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
