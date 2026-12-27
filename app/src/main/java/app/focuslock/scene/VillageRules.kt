package app.focuslock.scene

/** 집중 30분에 눈사람 하나. 못 채운 시간은 다음 잠금으로 이어진다. */
const val SNOWMAN_MS = 30 * 60_000L

fun snowmenAt(villageMs: Long): Int = (villageMs / SNOWMAN_MS).toInt()

/** 지금 만들고 있는 눈사람의 진행(0~30분). */
fun buildMinutes(villageMs: Long): Float = (villageMs % SNOWMAN_MS) / 60_000f
