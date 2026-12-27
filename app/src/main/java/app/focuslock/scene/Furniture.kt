package app.focuslock.scene

import kotlin.math.cos
import kotlin.math.sin

/** 바닥에서 깊이 [y]에 있는 것이 보이는 크기(앞쪽 1.0f). */
fun depth(y: Float): Float = 0.74f + 0.26f * (y - 92f) / 180f

const val FLOOR_TOP = 88f
private const val FLOOR_SIDE = 150f
private const val WALL_L = 30f
private const val WALL_R = 382f

fun Pen.shade(x: Float, y: Float, w: Float, a: Float = 0.26f) { ell(x, y, w, w * 0.34f); fill(0x1E1526, a) }

private fun Pen.disc(x: Float, y: Float, r: Float, h: Float, top: Int, side: Int) {
    ell(x, y, r, r * 0.42f); fill(side); rect(x - r, y - h, 2f * r, h); fill(side); ell(x, y - h, r, r * 0.42f); fill(top)
}

/** 놓을 수 있는 가구. 그림의 원점은 바닥 닿는 점(벽에 거는 것은 왼쪽 위). [w]·[h]는 손가락으로 집는 크기. */
class Furniture(
    val id: String, val home: Spot, private val size: Float, val w: Float, val h: Float,
    val flat: Boolean = false, val wall: Boolean = false, val draw: Pen.() -> Unit,
) {
    fun scale(y: Float): Float = if (wall) size else size * depth(y) / depth(home.y)

    /** 방 안에 들어오도록 자리를 다듬는다. */
    fun clamp(s: Spot): Spot {
        if (wall) return Spot(s.x.coerceIn(WALL_L + 4f, WALL_R - w - 4f), s.y.coerceIn(4f, FLOOR_TOP - h - 6f))
        val y = s.y.coerceIn(FLOOR_TOP + 7f, SCENE_H - 10f); val edge = (WALL_L * (FLOOR_SIDE - y) / (FLOOR_SIDE - FLOOR_TOP)).coerceAtLeast(0f)
        val m = edge + w * scale(y) * 0.42f
        return Spot(s.x.coerceIn(m, SCENE_W - m), y)
    }

    /** 장면 좌표 [x],[y]가 [at]에 놓인 이 가구 위인지. */
    fun hit(at: Spot, x: Float, y: Float): Boolean {
        val k = scale(at.y)
        return if (wall) x in at.x - 6..at.x + w + 6f && y in at.y - 6..at.y + h + 6f
        else x in at.x - w * k / 2f - 6..at.x + w * k / 2f + 6f && y in at.y - h * k - 6..at.y + 12f * k + (if (flat) h * k else 4f)
    }

    companion object {
        val all: List<Furniture> = listOf(
            Furniture("cat_rug", Spot(212f, 204f), 1f, 156f, 26f, flat = true) {
                ell(0f, 0f, 78f, 27f); fill(0xC9796F); ell(0f, 0f, 69f, 23f); stroke(2f, 0xF3CDB8); ell(0f, 0f, 44f, 14f); stroke(2f, 0xF3CDB8)
            },
            Furniture("cat_shelf", Spot(70f, 98f), 0.8f, 72f, 90f) { shelf(-34f, 0f) },
            Furniture("cat_frames", Spot(290f, 16f), 1f, 50f, 30f, wall = true) {
                frame(0f, 0f, 24f, 30f, 0xE8A0A0); frame(30f, 4f, 20f, 20f, 0x9DB9DE)
            },
            Furniture("cat_lamp", Spot(138f, 102f), 0.82f, 40f, 108f) {
                glow(0f, -92f, 66f); shade(0f, 1f, 14f); disc(0f, 0f, 13f, 3f, 0xE3D3BC, 0xC2AF95); limb(3.6f, 0xE3D3BC, 0f, -3f, 0f, -86f)
                poly(0xFFE0A3, 1f, -10f, -106f, 10f, -106f, 19f, -80f, -19f, -80f); ell(0f, -106f, 10f, 3.4f); fill(0xFFF3CF)
            },
            Furniture("cat_sofa", Spot(300f, 118f), 0.86f, 122f, 52f) { sofa() },
            Furniture("cat_plant", Spot(372f, 132f), 0.9f, 60f, 78f) { plant() },
            Furniture("cat_table", Spot(292f, 164f), 0.8f, 54f, 32f) {
                shade(0f, 1f, 28f); limb(3.4f, 0x9A6E50, -11f, -16f, -16f, 0f); limb(3.4f, 0x9A6E50, 11f, -16f, 16f, 0f)
                disc(0f, -16f, 26f, 4f, 0xD8A878, 0xB07E57); rr(-6f, -28f, 10f, 9f, 2.5f); fill(0xF4EAD9); ell(-1f, -28f, 5f, 1.8f); fill(0x8D5B45); rr(7f, -21f, 12f, 3f, 1f); fill(0xE0797A)
            },
            Furniture("cat_tent", Spot(330f, 282f), 0.86f, 80f, 66f) { tent() },
            Furniture("cat_cushion", Spot(118f, 270f), 0.8f, 84f, 20f) {
                shade(0f, 4f, 46f); disc(0f, 4f, 40f, 8f, 0xA9C3E6, 0x7E9CC7); ell(0f, -5f, 28f, 10f); fill(0x93AFD6)
            },
            Furniture("cat_ball", Spot(246f, 212f), 1f, 22f, 16f) { shade(0f, 2f, 6f); ball(0f, -4f, 6.2f, 0f) },
            Furniture("cat_tower", Spot(352f, 206f), 0.8f, 66f, 118f) { tower() },
            Furniture("cat_wheel", Spot(72f, 206f), 0.82f, 104f, 108f) { wheel(0f, false); wheel(0f, true) },
        )
        private val byId = all.associateBy { it.id }
        fun of(id: String): Furniture? = byId[id]
    }
}

private fun Pen.frame(x: Float, y: Float, w: Float, h: Float, col: Int) {
    rr(x, y, w, h, 2f); fill(0xF1E5D3); rect(x + 3f, y + 3f, w - 6f, h - 6f); fill(col); ell(x + w / 2f, y + h * 0.62f, w * 0.2f, w * 0.17f); fill(0xFFF6E8)
}

private fun Pen.shelf(x: Float, y: Float) {
    val books = intArrayOf(0xE0797A, 0x6FA8A0, 0xF0C36B, 0x8A84C9, 0xF2E3CF); val bw = floatArrayOf(6f, 8f, 5f, 7f, 6f, 8f, 5f); val bh = floatArrayOf(17f, 14f, 18f, 15f, 17f, 13f, 16f)
    shade(x + 34f, y + 1f, 40f); poly(0xD8A878, 1f, x, y - 56f, x + 68f, y - 56f, x + 65f, y - 68f, x + 3f, y - 68f); rr(x, y - 56f, 68f, 56f, 2f); fill(0xB07E57)
    for (r in 0..1) {
        val yy = y - 51f + r * 26f; rr(x + 5f, yy, 58f, 21f, 2f); fill(0x7C5642); var bx = x + 8f
        for (i in 0..(if (r == 0) 6 else 3)) { val h = bh[(i + r * 3) % 7]; rr(bx, yy + 21f - h, bw[i], h, 1f); fill(books[(i + r * 2) % 5]); bx += bw[i] + 1.5f }
    }
    ell(x + 52f, y - 9f, 8f, 8f); fill(0xF0C36B); rr(x + 14f, y - 76f, 17f, 15f, 3f); fill(0xD98662)
    for (a in floatArrayOf(-0.9f, -0.35f, 0.2f, 0.75f)) limb(5f, 0x7DB58C, x + 22f, y - 75f, x + 22f + 19f * sin(a), y - 76f - 20f * cos(a))
}

private fun Pen.sofa() {
    shade(0f, 1f, 62f); rr(-52f, -50f, 104f, 40f, 12f); fill(0x5E8F9A); rr(-50f, -30f, 100f, 22f, 7f); fill(0x7FB3BC); rect(-0.8f, -30f, 1.6f, 20f); fill(0x5E8F9A); rr(-46f, -12f, 92f, 11f, 4f); fill(0x5E8F9A)
    for (s in intArrayOf(-1, 1)) { rr(s * 52f - 9f, -38f, 18f, 36f, 8f); fill(0x6FA2AC); rr(s * 40f - 3f, -3f, 6f, 5f, 2f); fill(0x6B4B3D) }
    at(-28f, -34f, rot = -0.2f) { rr(-11f, -11f, 22f, 20f, 5f); fill(0xF0C36B) }
}

private fun Pen.plant() {
    shade(0f, 1f, 20f)
    floatArrayOf(-1.15f, -0.7f, -0.3f, 0.1f, 0.5f, 0.95f, 1.25f).forEachIndexed { i, a ->
        val l = 50f + 8f * (i % 3); val x = l * sin(a) * 0.8f; val y = -20f - l * cos(a) * 0.95f
        limb(2f, 0x4F8A66, 0f, -18f, x * 0.4f, -18f + (y + 18f) * 0.6f, x, y); at(x, y, rot = a) { ell(0f, 0f, 8f, 14f); fill(if (i % 2 == 0) 0x6DB083 else 0x5A9A72) }
    }
    ell(0f, 2f, 11f, 4f); fill(0xE9DCC9); poly(0xE9DCC9, 1f, -15f, -20f, 15f, -20f, 11f, 3f, -11f, 3f); ell(0f, -20f, 15f, 5.5f); fill(0x6B4B3D)
}

private fun Pen.tent() {
    shade(4f, 2f, 44f); poly(0xD9BFA0, 1f, 4f, -58f, 44f, -14f, 38f, 3f, 14f, 4f); poly(0xF4E6D2, 1f, -36f, 4f, 2f, -60f, 34f, 4f)
    move(-14f, 4f); curve(-10f, -18f, -2f, -32f, 0f, -40f); curve(4f, -30f, 12f, -14f, 14f, 4f); close(); fill(0x6E5A78); ell(0f, 1f, 13f, 4.5f); fill(0xE8A0A0); limb(2.4f, 0xA9825F, -4f, -66f, 2f, -60f, 9f, -67f)
}

private fun Pen.tower() {
    shade(0f, 1f, 34f); disc(0f, 0f, 30f, 6f, 0xC8B39A, 0xA08A72); rect(-6f, -54f, 12f, 50f); fill(0xD9BE94)
    for (i in 0..8) { rect(-6f, -52f + i * 5.4f, 12f, 1.6f); fill(0xBC9C70) }
    disc(0f, -52f, 32f, 6f, 0x9DB9DE, 0x7793BD); rect(17f, -114f, 10f, 58f); fill(0xD9BE94)
    for (i in 0..9) { rect(17f, -111f + i * 5.4f, 10f, 1.6f); fill(0xBC9C70) }
    disc(22f, -111f, 19f, 5f, 0xE8A0A0, 0xC67E80)
}

/** 캣휠은 고양이가 안에 들어가므로 뒤쪽과 앞쪽을 나눠 그린다. */
fun Pen.wheel(rot: Float, front: Boolean) {
    val r = 46f; val y = -r - 8f
    if (!front) {
        shade(-4f, 1f, r + 8f)
        for (i in 0..8) at(-16f + i * 2f, y - 6.7f + i * 0.84f, 0.9f, 1f) { ell(0f, 0f, r - 2f, r - 2f); stroke(5f, if (i == 0) 0xC99B70 else 0x7E6888) }
        at(-14f, y - 6f, 0.9f, 1f) { ell(0f, 0f, r - 4f, r - 4f); fill(0x57506F) }
        for (i in 0..13) { val a = rot + i * pi / 7f; val c = 0.9f * (r - 3f) * cos(a); val s = (r - 3f) * sin(a); limb(2.4f, 0xA48DB0, -15f + c, -r - 14.5f + s, c, y + s) }
    } else {
        at(0f, y, 0.9f, 1f) { ell(0f, 0f, r - 2f, r - 2f); stroke(5.5f, 0xEFC79A) }
        for (s in intArrayOf(-1, 1)) limb(7f, 0xB98A62, s * r * 0.55f, -r * 0.32f, s * r * 0.74f, 2f)
        limb(7f, 0xC99B70, -r * 0.86f, 3f, r * 0.86f, 3f)
    }
}

fun Pen.ball(x: Float, y: Float, r: Float, rot: Float) {
    ell(x, y, r, r)
    fillIn(0xE86A6A) { at(x, y, rot = rot) { for (d in floatArrayOf(-8f, -2f, 4f, 10f)) { move(-r, d - 3f); curve(-4f, d - 9f, 5f, d + 5f, r, d - 2f) }; stroke(2.2f, 0xFFC9BD) } }
}

private val WALLS = mapOf("cat_wall_violet" to (0x5F5C87 to 0x4D4A74), "cat_wall_mint" to (0x6C9C90 to 0x568277), "cat_wall_cream" to (0xD0B791 to 0xB79D78), "cat_wall_rose" to (0xA66C82 to 0x8B586C))

/** 가구가 없는 빈방(움직이지 않는 부분). */
fun Pen.hall(wall: String) {
    val (back, side) = WALLS[wall] ?: WALLS.getValue("cat_wall_violet"); val top = FLOOR_TOP; val l = WALL_L; val r = WALL_R; val b = FLOOR_SIDE
    poly(back, 1f, l, 0f, r, 0f, r, top, l, top)
    for (i in 0..13 step 2) { rect(l + i * (r - l) / 14f, 0f, (r - l) / 14f, top); fill(0xFFFFFF, 0.03f) }
    poly(side, 1f, 0f, 0f, l, 0f, l, top, 0f, b); poly(side, 1f, SCENE_W, 0f, r, 0f, r, top, SCENE_W, b)
    move(l, top); line(r, top); line(SCENE_W, b); line(SCENE_W, SCENE_H); line(0f, SCENE_H); line(0f, b); close()
    fillIn(0xB08872) {
        val vy = -330f; fun fx(x: Float, y: Float) = 206f + (x - 206f) * (y - vy) / (top - vy)
        for (i in -20..20) { val x = 206f + i * 17f; move(x, top); line(fx(x, SCENE_H), SCENE_H) }
        for (i in -20..20) for (j in 0..5) {
            val y = top + 212f * Math.pow(((Math.floorMod(i * 37, 19) / 19f + j) / 6f).toDouble(), 1.3.toDouble()).toFloat(); val x = 206f + i * 17f; move(fx(x, y), y); line(fx(x + 17f, y), y)
        }
        stroke(1f, 0x9A7360)
        poly(0xDCE6FF, 0.13f, 172f, top, 206f, top, 172f, 176f, 132f, 176f); poly(0xDCE6FF, 0.13f, 210f, top, 244f, top, 210f, 176f, 170f, 176f)
    }
    move(0f, b); line(l, top); line(r, top); line(SCENE_W, b); stroke(4f, 0xEBDCC8)
    rr(158f, 8f, 100f, 64f, 7f); fill(0xF1E5D3); rr(163f, 13f, 90f, 54f, 4f)
    fillIn(0x1B2145) { ell(232f, 29f, 8f, 8f); fill(0xFFE9A8); ell(228.5f, 26f, 7.2f, 7.2f); fill(0x1B2145); ell(186f, 70f, 32f, 13f); fill(0x3C4A78); ell(238f, 72f, 28f, 15f); fill(0x34406B) }
    rect(206f, 13f, 3.5f, 54f); fill(0xF1E5D3); rr(153f, 70f, 110f, 6f, 3f); fill(0xFFF6E8)
}

/** 창밖에 내리는 눈. */
fun Pen.windowSnow(t: Float) {
    for (i in 0..15) { val x = 166f + rnd(i) * 84f + 2f * sin(t + i); if (x < 204f || x > 211f) { ell(x, 14f + (rnd(i + 50) * 52f + t * 8f * (1f + i % 3 * 0.3f)) % 52f, 1.1f, 1.1f); fill(0xFFFFFF, 0.85f) } }
}
