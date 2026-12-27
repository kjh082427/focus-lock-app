package app.focuslock.scene

import kotlin.math.abs
import kotlin.math.sin

/** 고양이 방의 움직이는 부분: 가구와 고양이를 깊이 순서로 그린다. [lift]: 옮기는 중인 가구. */
fun Pen.house(placed: Map<String, Spot>, routine: CatRoutine, coat: Coat, t: Float, lift: String? = null) {
    windowSnow(t)
    val u = t % routine.length; val step = routine.at(t); val cat = CatArt(this, coat); val eye = if (t % 4.1f < 0.12f) 0f else 1f
    // 깊이가 같은 것은 먼저 넣은 순서대로
    val order = ArrayList<Pair<Float, () -> Unit>>()
    placed.forEach { (id, spot) ->
        val f = Furniture.of(id) ?: return@forEach; val k = f.scale(spot.y); val using = step.thing == id
        order += (if (f.wall) -2f else if (f.flat) -1f else spot.y) to {
            if (id == lift) { ell(spot.x + if (f.wall) f.w / 2f else 0f, spot.y + if (f.wall) f.h / 2f else 0f, f.w * k * 0.62f, (f.w * k * 0.24f).coerceAtLeast(9f)); fill(0xFFFFFF, 0.35f) }
            when {
                id == "cat_wheel" && using -> {
                    val s = u - step.start; val go = minOf(1f, s, step.length - s).coerceAtLeast(0f)
                    at(spot.x, spot.y, k) { wheel(-s * 2.6f, false); at(-3.6f, -12f, 0.44f) { cat.walk(s * 1.7f % 1f, t, eye, 34f * go + 2f, 9f, 0.5f) }; wheel(-s * 2.6f, true) }
                }
                id == "cat_ball" && using -> {
                    val q = step.progress(u) * 3f % 1f; val x = -16f + 27f * sin(pi * minOf(1f, q * 1.3f))
                    at(spot.x, spot.y, k) { shade(x, 2f, 6f); ball(x, -4f - 8f * abs(sin(2f * pi * q)) * (1f - q), 6.2f, x / 6f) }
                }
                else -> at(spot.x, spot.y, k) { f.draw(this) }
            }
        }
    }
    if (step.act != Act.RUN) {
        val s = step.at(u); val g = 0.46f * depth(s.y)
        order += when (step.act) {
            Act.WALK -> s.y to { shade(s.x, s.y, 32f * g); val left = step.to.x < step.from.x; at(s.x, s.y, if (left) -g else g, g) { cat.walk(distance(step.from, s) / (40f * g) % 1f, t, eye) } }
            Act.SIT -> s.y to { shade(s.x, s.y, 32f * g); at(s.x, s.y, g) { cat.sit(t, look = 0.12f * sin(t * 1.3f), eye = eye) } }
            Act.STRETCH -> s.y to { shade(s.x, s.y, 36f * g); val w = u - step.start; at(s.x, s.y, g) { cat.stretch(ease(minOf(w / 0.8f, (step.length - w) / 0.8f))) } }
            Act.PLAY -> s.y to { val q = step.progress(u) * 3f % 1f; shade(s.x, s.y, 30f * g); at(s.x, s.y, g) { cat.sit(t, maxOf(0f, 1f - abs(q - 0.05f) * 7f, 1f - abs(q - 1f) * 7f), 0.18f, eye) } }
            Act.CLIMB -> maxOf(step.from.y, step.to.y) + 1f to { val e = step.progress(u); val left = step.to.x < step.from.x; at(s.x, s.y - 22f * sin(e * pi), if (left) -0.4f else 0.4f, 0.4f) { cat.walk(0.3f, t, eye, 34f, 2f) } }
            Act.PERCH -> { val f = Furniture.of("cat_tower")!!; val home = placed.getValue("cat_tower"); home.y + 0.5f to { at(s.x, s.y, 0.49f * f.scale(home.y)) { cat.sit(t, look = 0.2f * sin(t * 0.9f), eye = eye) } } }
            else -> { // SLEEP
                val bed = step.thing?.let { Furniture.of(it) }; val k = if (bed != null) 0.575f * bed.scale(s.y) else g
                s.y + 1f to { if (bed == null) shade(s.x, s.y, 36f * g); at(s.x, s.y - (if (bed != null) 3f else 0f), k) { cat.sleep(t) }; zzz(s.x + 16f, s.y - 26f, t) }
            }
        }
    }
    order.sortBy { it.first }
    order.forEach { it.second() }
}

private fun Pen.zzz(x: Float, y: Float, t: Float) {
    for (i in 0..2) { val u = (t * 0.3f + i / 3f) % 1f; at(x + u * 16f + 3f * sin(u * 6f), y - u * 38f, 0.4f + u * 0.5f) { move(-5f, -6f); line(5f, -6f); line(-5f, 6f); line(5f, 6f); stroke(3f, 0xFFFFFF, 0.8f * sin(u * pi)) } }
}
