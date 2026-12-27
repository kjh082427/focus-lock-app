package app.focuslock.scene

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val HORIZON = 60f
private const val SNOW_SHADE = 0x5C73A8
private val BUILD = Spot(214f, 244f)
private const val BUILD_SIZE = 0.72f

private class House(val id: String, val x: Float, val y: Float, val s: Float, val wall: Int)
private val HOUSES = listOf(
    House("snow_house_1", 70f, 140f, 0.62f, 0xA87358), House("snow_house_2", 236f, 128f, 0.52f, 0x8F7F9E), House("snow_house_3", 352f, 146f, 0.64f, 0x7C98A0),
    House("snow_house_4", 150f, 122f, 0.46f, 0xB58A6A), House("snow_house_5", 312f, 112f, 0.40f, 0xA66E6E), House("snow_house_6", 34f, 204f, 0.74f, 0x8E7A66),
)
private class Seat(val x: Float, val y: Float, val s: Float)
/** 완성한 눈사람이 서는 자리. 다 차면 오래된 자리부터 새 눈사람이 들어온다. */
private val SEATS = listOf(Seat(150f, 178f, 0.5f), Seat(276f, 170f, 0.48f), Seat(386f, 212f, 0.62f), Seat(100f, 212f, 0.58f), Seat(210f, 160f, 0.44f), Seat(330f, 190f, 0.54f), Seat(50f, 272f, 0.76f), Seat(374f, 282f, 0.8f))
const val VILLAGE_SEATS = 8

/** 자리마다 서 있는 눈사람의 번호(0부터). */
fun seated(total: Int): Map<Int, Int> = (maxOf(0, total - VILLAGE_SEATS) until total).associateBy { it % VILLAGE_SEATS }

private val SCARVES = listOf("snow_scarf_red" to 0xD9605F, "snow_scarf_green" to 0x4F9E93, "snow_scarf_violet" to 0x8A84C9, "snow_scarf_gold" to 0xE0A03C)
private val HATS = listOf("snow_hat_knit", "snow_hat_top", "snow_hat_santa")
private fun scarf(owned: Set<String>, n: Int): Int = SCARVES.filter { it.first in owned }.let { it[n % it.size].second }
private fun hat(owned: Set<String>, n: Int): String = HATS.filter { it in owned }.let { it[n % it.size] }

private fun Pen.tree(x: Float, y: Float, s: Float) = at(x, y, s) {
    ell(5f, 0f, 30f, 9f); fill(SNOW_SHADE, 0.3f); rect(-4f, -8f, 8f, 10f); fill(0x6B4B45)
    fun tier(w: Float, t: Float, b: Float) {
        move(-w, b); curve(-w * 0.5f, b + 4f, w * 0.5f, b + 4f, w, b); line(0f, t); close(); fill(0x3F6F73); val h = b - t
        move(-w * 0.42f, t + h * 0.42f); curve(-w * 0.2f, t + h * 0.55f, w * 0.1f, t + h * 0.36f, w * 0.42f, t + h * 0.42f); line(0f, t); close(); fill(0xEAF2FA)
    }
    tier(34f, -44f, -6f); tier(27f, -66f, -32f); tier(19f, -86f, -56f)
}

private fun Pen.cabin(h: House) {
    glow(h.x + 4f, h.y - 14f, 56f * h.s)
    at(h.x, h.y, h.s) {
        ell(14f, 0f, 62f, 16f); fill(SNOW_SHADE, 0.28f); poly(0x805240, 1f, 36f, 0f, 70f, -22f, 70f, -54f, 36f, -32f); poly(h.wall, 1f, -36f, 0f, 36f, 0f, 36f, -32f, 0f, -62f, -36f, -32f)
        for (y in floatArrayOf(-8f, -16f, -24f, -32f)) { rect(-36f, y, 72f, 1.4f); fill(0x7F5443, 0.8f) }
        poly(0xF5F9FE, 1f, 0f, -68f, 34f, -90f, 78f, -52f, 44f, -30f); poly(0xDCE7F6, 1f, 0f, -68f, -44f, -30f, -38f, -26f, 0f, -59f, 38f, -26f, 44f, -30f); poly(0xC3D3EA, 1f, 44f, -30f, 78f, -52f, 77f, -48f, 43f, -26f)
        poly(0x8A5A4E, 1f, 40f, -76f, 50f, -76f, 50f, -56f, 40f, -62f); ell(45f, -77f, 8f, 3.4f); fill(0xFFFFFF); rr(-9f, -24f, 18f, 24f, 3f); fill(0x5D3D38); ell(5f, -11f, 1.4f, 1.4f); fill(0xFFD98A)
        for (x in floatArrayOf(-29f, 16f)) { rr(x, -23f, 13f, 12f, 2f); fill(0xFFD98A); rect(x + 5.7f, -23f, 1.6f, 12f); fill(h.wall) }
        poly(0xFFD98A, 1f, 46f, -12f, 58f, -20f, 58f, -31f, 46f, -23f)
    }
}

private fun Pen.post(x: Float, y: Float, s: Float) = at(x, y, s) {
    ell(0f, 0f, 24f, 10f); fill(0xFFE2A0, 0.35f); limb(3f, 0x3A3350, 0f, 0f, 0f, -46f); glow(0f, -50f, 34f); rr(-5f, -58f, 10f, 13f, 3f); fill(0xFFE7A8); poly(0xF5F9FE, 1f, -8f, -57f, 8f, -57f, 0f, -65f)
}

private fun Pen.lump(y: Float, r: Float) { ell(0f, y, r, r); fillIn(0xFFFFFF) { ell(-r * 0.7f, y + r * 0.45f, r * 1.05f, r * 0.9f); fill(0xC6D6EE, 0.55f) } }

/** [m]분까지 만든 눈사람. 30이면 완성. [drop]: 머리가 얹히는 짧은 순간(0f~1f). */
private fun Pen.snowman(x: Float, y: Float, s: Float, m: Float, scarf: Int, hat: String, drop: Float = 1f) = at(x, y, s) {
    ell(2f, 0f, 34f, 9f); fill(SNOW_SHADE, 0.35f); lump(-24f, 27f)
    if (m >= 20f) lump(-62f - 26f * (1f - drop), 20f)
    if (m >= 22f) for (q in floatArrayOf(-1f, 1f)) { limb(3.4f, 0x6B4B45, q * 22f, -34f, q * 44f, -50f); limb(3f, 0x6B4B45, q * 37f, -45f, q * 40f, -55f) }
    if (m >= 24f) {
        for (q in floatArrayOf(-1f, 1f)) { ell(q * 7f + 2f, -66f, 2.6f, 3.2f); fill(0x2E2230) }
        poly(0xF0924E, 1f, 2f, -61f, 18f, -57f, 2f, -56f); arc(2f, -55f, 6f, 0.25f * pi, 0.8f * pi); stroke(2f, 0x2E2230)
        for (q in floatArrayOf(-30f, -20f)) { ell(3f, q, 2.4f, 2.4f); fill(0x2E2230) }
    }
    if (m >= 25.5f) { limb(8f, scarf, -15f, -46f, -6f, -39f, 8f, -39f, 16f, -46f); limb(8f, scarf, 9f, -42f, 13f, -26f) }
    if (m >= 27f) when (hat) {
        "snow_hat_top" -> { rr(-20f, -83f, 40f, 6f, 3f); fill(0x3A3350); rr(-13f, -105f, 26f, 25f, 3f); fill(0x3A3350); rect(-13f, -90f, 26f, 6f); fill(scarf) }
        "snow_hat_santa" -> { move(-18f, -77f); curve(-14f, -98f, 2f, -108f, 20f, -98f); curve(14f, -94f, 16f, -86f, 18f, -77f); close(); fill(0xD9504F); rr(-21f, -81f, 42f, 9f, 4.5f); fill(0xFFFFFF); ell(21f, -96f, 5.5f, 5.5f); fill(0xFFFFFF) }
        else -> { move(-18f, -76f); curve(-18f, -100f, 18f, -100f, 18f, -76f); close(); fill(scarf); rr(-21f, -80f, 42f, 9f, 4.5f); fill(0xFFFFFF); ell(0f, -97f, 6f, 6f); fill(0xFFFFFF) }
    }
}

/** 하늘, 눈밭, 집, 뒤쪽에 선 눈사람(움직이지 않는 부분). 앞쪽 것은 [village]가 주인공과 함께 그린다. */
fun Pen.field(owned: Set<String>, total: Int) {
    rect(0f, 0f, SCENE_W, 90f); gradient(0f, 84f, 0x2A3463, 0x8C82B4); ell(352f, 22f, 11f, 11f); fill(0xFFF1C4)
    poly(0x7484B8, 1f, 0f, 58f, 50f, 30f, 96f, 54f, 160f, 22f, 222f, 56f, 280f, 34f, 340f, 58f, 412f, 36f, 412f, 84f, 0f, 84f)
    move(0f, 74f); curve(110f, 56f, 250f, 70f, SCENE_W, HORIZON); line(SCENE_W, SCENE_H); line(0f, SCENE_H); close(); gradient(HORIZON, SCENE_H, 0xB4C5E6, 0xF4F8FD)
    for ((x, y, w) in listOf(Triple(330f, 120f, 120f), Triple(60f, 176f, 110f), Triple(250f, 276f, 150f), Triple(180f, 100f, 110f))) { ell(x, y, w, w * 0.17f); fill(0xFFFFFF, 0.28f) }
    val homes = HOUSES.filter { it.id in owned }
    for (pass in 0..1) homes.forEach { h ->
        move(h.x, h.y + 3f); curve(h.x, h.y + 26f, 206f + (h.x - 206f) * 0.5f, 186f, 206f, 190f); if (pass == 0) stroke(12f * h.s + 3f, 0xA9BBDD, 0.7f) else stroke(9f * h.s + 2f, 0xD9E4F4)
    }
    if ("snow_pond" in owned) { ell(258f, 206f, 42f, 11f); fill(0xDCE7F6); ell(258f, 205.5f, 37f, 8.6f); fill(0x9CC3E8); ell(248f, 203f, 18f, 2.6f); fill(0xFFFFFF, 0.35f); limb(1.3f, 0xC9E0F6, 262f, 208f, 276f, 206f) }
    val order = ArrayList<Pair<Float, () -> Unit>>()
    for ((x, y, s) in listOf(Triple(16f, 112f, 0.46f), Triple(196f, 96f, 0.36f))) order += y to { tree(x, y, s) }
    if ("snow_trees" in owned) for ((x, y, s) in listOf(Triple(276f, 94f, 0.36f), Triple(396f, 104f, 0.46f), Triple(110f, 100f, 0.36f), Triple(398f, 184f, 0.66f))) order += y to { tree(x, y, s) }
    if ("snow_lamps" in owned) { order += 198f to { post(168f, 198f, 0.6f) }; order += 176f to { post(302f, 176f, 0.52f) } }
    homes.forEach { h -> order += h.y to { cabin(h) } }
    seated(total).forEach { (i, n) -> val q = SEATS[i]; if (q.y < 214f) order += q.y to { snowman(q.x, q.y, q.s, 30f, scarf(owned, n), hat(owned, n)) } }
    order.sortBy { it.first }; order.forEach { it.second() }
}

private val LOOP = floatArrayOf(108f, 282f, 200f, 290f, 290f, 282f, 328f, 262f, 312f, 238f, 244f, 226f, 160f, 228f, 106f, 250f)

/** 눈덩이를 굴리는 둥근 길. [q] 0f~1이 한 바퀴. */
private fun loop(q: Float): Spot {
    val n = LOOP.size / 2; val u = ((q % 1f + 1f) % 1f) * n; val i = u.toInt() % n; val f = u - u.toInt()
    fun g(o: Int): Float {
        val a = LOOP[(i + n - 1) % n * 2 + o]; val b = LOOP[i * 2 + o]; val d = LOOP[(i + 1) % n * 2 + o]; val e = LOOP[(i + 2) % n * 2 + o]
        return 0.5f * (2f * b + (d - a) * f + (2f * a - 5f * b + 4f * d - e) * f * f + (3f * b - a - 3f * d + e) * f * f * f)
    }
    return Spot(g(0), g(1))
}

/**
 * 마을의 움직이는 부분. [m]: 지금 만드는 눈사람의 진행(0f~30분). 눈덩이 크기와 조립 단계는 실제 집중 시간을 따르고,
 * 주인공이 도는 모습은 [t]초로 움직인다.
 */
fun Pen.village(owned: Set<String>, hero: String, total: Int, m: Float, t: Float) {
    for (i in 0..17) { ell((i * 67 + 15) % 412 + 0f, (i * 13 + 4) % 40 + 0f, 1f, 1f); fill(0xFFFFFF, 0.45f + 0.3f * sin(t * 1.5f + i)) }
    if ("snow_lights" in owned) lights(98f, 100f, 214f, 92f, t)
    val order = ArrayList<Pair<Float, () -> Unit>>(); val size = 0.46f; val scarf = scarf(owned, total); val hat = hat(owned, total)
    if ("snow_pines" in owned) { order += 262f to { tree(6f, 262f, 0.86f) }; order += 300f to { tree(404f, 300f, 1f) } }
    seated(total).forEach { (i, n) -> val q = SEATS[i]; if (q.y >= 214f) order += q.y to { snowman(q.x, q.y, q.s, 30f, scarf(owned, n), hat(owned, n)) } }
    if (m < 20f) {
        for (i in 0..64) { val s = loop(i / 64f); if (i == 0) move(s.x, s.y) else line(s.x, s.y) }; stroke(9f, 0xC3D2EA, 0.8f)
        val r = if (m < 12f) 5f + 14.5f * sqrt(m / 12f) else 4f + 10.4f * sqrt((m - 12f) / 8f)
        // 한 바퀴 굴리고 잠깐 쉰다
        val lap = 34f; val rest = 4f; val w = t % (lap + rest); val q = minOf(w / lap, 1f); val moving = w < lap
        val s = loop(q); val n = loop(q + 0.01f); val dx = n.x - s.x; val dy = (n.y - s.y) / 0.42f; val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val gap = r + 10f; val hx = s.x - dx / len * gap; val hy = s.y - dy / len * gap * 0.42f; val left = dx < 0f; val walked = q * 640f
        if (m >= 12f) order += BUILD.y to { snowman(BUILD.x, BUILD.y, BUILD_SIZE, 12f, scarf, hat) }
        order += s.y to {
            ell(s.x + 2f, s.y, r * 1.1f, r * 0.34f); fill(SNOW_SHADE, 0.32f); ell(s.x, s.y - r, r, r)
            fillIn(0xFFFFFF) {
                ell(s.x - r * 0.7f, s.y - r * 0.45f, r * 1.1f, r); fill(0xC6D6EE, 0.6f)
                at(s.x, s.y - r, rot = (if (left) -1f else 1f) * walked / r) { for (i in 0..4) { val a = i * 1.26f; ell(cos(a) * r * 0.6f, sin(a) * r * 0.6f, r * 0.12f, r * 0.09f); fill(0xAFC3E2, 0.8f) } }
            }
        }
        order += hy + 0.1f to { ell(hx, hy, 14f, 4.8f); fill(0x1E1526, 0.2f); at(hx, hy, if (left) -size else size, size) { hero(hero, walked / 14f % 1f, t, if (moving) 1f else 0f, !moving) } }
    } else {
        order += BUILD.y to { snowman(BUILD.x, BUILD.y, BUILD_SIZE, m, scarf, hat, ease((m - 20f) * 60f / 0.8f)) }
        val right = ((m - 20f) / 2f).toInt() % 2 == 0; val x = BUILD.x + if (right) 48f else -46f; val y = BUILD.y + 2f
        order += y to { ell(x, y, 14f, 4.8f); fill(0x1E1526, 0.2f); at(x, y, if (right) -size else size, size) { hero(hero, 0f, t, 0f, m >= 27f || t % 6f < 1.4f) } }
    }
    order.sortBy { it.first }; order.forEach { it.second() }
    for (i in 0..43) { val y = (t * (12f + i % 5 * 4f) + rnd(i + 90) * 315f) % 315f; val r = 1f + 0.45f * (i % 3) + y / 300f * 0.7f; ell(((rnd(i) * SCENE_W + 8f * sin(t + i)) + SCENE_W) % SCENE_W, y - 8f, r, r); fill(0xFFFFFF, 0.8f) }
}

private fun Pen.lights(x0: Float, y0: Float, x1: Float, y1: Float, t: Float) {
    val mx = (x0 + x1) / 2f; val my = maxOf(y0, y1) + 26f; move(x0, y0); curve(mx - 20f, my, mx + 20f, my, x1, y1); stroke(1.6f, 0x2B3157)
    val cols = intArrayOf(0xFF8A7A, 0xFFD84A, 0x7FD8B4, 0x8FB4FF)
    for (i in 1..8) {
        val q = i / 9f; val v = 1f - q; val x = v * v * v * x0 + 3f * v * v * q * (mx - 20f) + 3f * v * q * q * (mx + 20f) + q * q * q * x1; val y = v * v * v * y0 + 3f * v * q * my + q * q * q * y1
        ell(x, y + 4f, 7f, 7f); fill(cols[i % 4], 0.18f + 0.12f * sin(t * 2f + i)); ell(x, y + 4f, 3f, 3.6f); fill(cols[i % 4])
    }
}

/** 상점 목록의 작은 그림. 100f×100f 안에 그린다. */
fun Pen.thumb(item: SceneItem) {
    val all = SceneCatalog.basics
    when (item.group) {
        Group.FURNITURE -> { val f = Furniture.of(item.id)!!; val k = 78f / maxOf(f.w, f.h); if (f.wall) at(50f - f.w * k / 2f, 50f - f.h * k / 2f, k) { f.draw(this) } else at(50f, 50f + (if (f.flat) 0f else f.h * k / 2f) - 2f, k) { f.draw(this) } }
        Group.COAT -> at(54f, 92f, 1f) { CatArt(this, Coat.of(item.id)).sit(1f) }
        Group.WALL -> at(-10f, 0f, 0.33f) { hall(item.id) }
        Group.HERO -> at(47f, 93f, 0.72f) { hero(item.id, 0f, 1f, 0f, false) }
        Group.HOUSE -> { val h = HOUSES.first { it.id == item.id }; at(38f, 82f, 0.82f) { cabin(House(h.id, 0f, 0f, 1f, h.wall)) } }
        Group.DECOR -> when (item.id) {
            "snow_lamps" -> post(50f, 90f, 1.2f)
            "snow_pond" -> { ell(50f, 56f, 42f, 16f); fill(0xDCE7F6); ell(50f, 55f, 37f, 12.6f); fill(0x9CC3E8); ell(40f, 51f, 18f, 3.6f); fill(0xFFFFFF, 0.35f) }
            "snow_lights" -> lights(6f, 34f, 94f, 34f, 1f)
            "snow_pines" -> tree(50f, 92f, 0.95f)
            else -> { tree(32f, 84f, 0.62f); tree(66f, 90f, 0.74f) }
        }
        Group.WEAR -> snowman(50f, 94f, 0.8f, 30f, SCARVES.firstOrNull { it.first == item.id }?.second ?: scarf(all, 0), if (item.id.startsWith("snow_hat")) item.id else HATS[0])
    }
}
