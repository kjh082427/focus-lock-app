package app.focuslock.scene

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** 눈덩이를 미는 주인공. 원점은 발밑, 오른쪽을 본다. [ph] 걸음 주기, [push] 0이면 서 있음, [cheer] 두 팔 들기. */
fun Pen.hero(id: String, ph: Float, t: Float, push: Float, cheer: Boolean) = when (id) {
    "snow_hero_penguin" -> penguin(ph, t, push, cheer)
    "snow_hero_bear" -> bear(ph, t, push, cheer)
    else -> kid(ph, t, push, cheer)
}

private fun Pen.kid(ph: Float, t: Float, push: Float, cheer: Boolean) {
    val a = 2f * pi * ph; val bob = -2f * abs(sin(a)) * push
    for (far in booleanArrayOf(true, false)) {
        val o = if (far) pi else 0f; val x = sin(a + o) * push * 12f + if (push > 0f) 0f else if (far) -9f else 8f; val y = -5f - max(0f, cos(a + o)) * push * 7f
        limb(13f, if (far) 0x3F4C78 else 0x4C5B8E, -1f, -32f + bob, x * 0.7f, -20f + bob, x - 1f, y); rr(x - 9f, y - 5f, 21f, 11f, 5f); fill(if (far) 0x6B4436 else 0x855544)
    }
    val lean = 0.16f * push
    at(0f, -28f + bob, rot = lean) {
        if (!cheer) { limb(12f, 0xC9963C, 6f, -28f, 24f, -26f, 42f, -30f); ell(45f, -30f, 7f, 7f); fill(0xD9605F) }
        move(-21f, 2f); curve(-25f, -26f, -17f, -46f, 2f, -46f); curve(21f, -46f, 25f, -26f, 22f, 2f); curve(10f, 7f, -10f, 7f, -21f, 2f); close(); fill(0xEDB64F); rr(-22f, -4f, 45f, 8f, 4f); fill(0xFFF3DC)
        if (cheer) for (s in floatArrayOf(-1f, 1f)) { val y = -62f - 5f * abs(sin(t * 6f)); limb(12f, if (s > 0f) 0xEDB64F else 0xC9963C, s * 13f, -34f, s * 28f, -40f, s * 34f, y); ell(s * 34f, y, 7f, 7f); fill(0xD9605F) }
        else { limb(13f, 0xEDB64F, 2f, -28f, 20f, -22f, 42f, -22f); ell(45f, -22f, 7.5f, 7.5f); fill(0xE8716F) }
        at(5f, -60f, rot = -lean * 0.8f) {
            ell(0f, 0f, 23f, 22f); fill(0xF8D3B4); for (x in floatArrayOf(3f, 15f)) { ell(x, 3.5f, 2.6f, if (t % 3.1f > 0.12f) 3.6f else 0.7f); fill(0x3A2A33) }
            ell(-3f, 10f, 4.4f, 3f); fill(0xF08A7A, 0.5f); ell(20f, 10f, 3.4f, 3f); fill(0xF08A7A, 0.5f); arc(10f, 9f, 4f, 0.1f * pi, 0.9f * pi); stroke(2f, 0x8A4B40)
            move(-24f, -8f); curve(-26f, -38f, 24f, -40f, 24f, -10f); close(); fill(0x4F9E93); rr(-26f, -14f, 52f, 10f, 5f); fill(0xDDF1EA); ell(-3f, -34f, 7f, 7f); fill(0xDDF1EA)
            limb(9f, 0xD9605F, -16f, 18f, 2f, 23f, 17f, 17f)
        }
    }
}

private fun Pen.penguin(ph: Float, t: Float, push: Float, cheer: Boolean) {
    val a = 2f * pi * ph
    for (far in booleanArrayOf(true, false)) {
        val o = if (far) pi else 0f; val x = sin(a + o) * push * 9f + if (push > 0f) 0f else if (far) -9f else 9f; ell(x + 4f, -4f - max(0f, cos(a + o)) * push * 6f, 13f, 5.5f); fill(if (far) 0xD9822F else 0xF2A03D)
    }
    at(0f, -6f - 2f * abs(sin(a)) * push, rot = (0.13f + 0.07f * sin(a)) * push) {
        if (!cheer) limb(12f, 0x232B45, 8f, -44f, 26f, -38f, 40f, -34f)
        move(-28f, 0f); curve(-34f, -40f, -28f, -92f, 2f, -92f); curve(32f, -92f, 36f, -40f, 28f, 0f); curve(12f, 8f, -12f, 8f, -28f, 0f); close()
        fillIn(0x34406B) { ell(10f, -24f, 21f, 33f); fill(0xFFFFFF); ell(12f, -68f, 18f, 17f); fill(0xFFFFFF) }
        for (x in floatArrayOf(6f, 21f)) { ell(x, -70f, 2.6f, if (t % 3.3f > 0.12f) 3.7f else 0.7f); fill(0x26223A) }
        move(9f, -63f); curve(16f, -66f, 26f, -63f, 29f, -59f); curve(24f, -55f, 13f, -55f, 9f, -63f); close(); fill(0xF2A03D); ell(2f, -60f, 4f, 2.8f); fill(0xF08A7A, 0.55f)
        limb(9f, 0x8A84C9, -24f, -50f, 4f, -43f, 28f, -50f); limb(9f, 0x8A84C9, -18f, -47f, -24f, -28f)
        if (cheer) for (s in floatArrayOf(-1f, 1f)) limb(12f, 0x34406B, s * 24f, -44f, s * 42f, -62f - 6f * abs(sin(t * 6f))) else limb(13f, 0x2B3559, -4f, -40f, 16f, -32f, 40f, -28f)
    }
}

private fun Pen.bear(ph: Float, t: Float, push: Float, cheer: Boolean) {
    val a = 2f * pi * ph; val bob = -2f * abs(sin(a)) * push; val b = 0xB9855C; val d = 0x946544; val l = 0xF0D9BC
    for (far in booleanArrayOf(true, false)) {
        val o = if (far) pi else 0f; val x = sin(a + o) * push * 12f + if (push > 0f) 0f else if (far) -12f else 12f; val y = max(0f, cos(a + o)) * push * 7f
        limb(20f, if (far) d else b, x * 0.5f, -24f + bob, x, -8f - y); ell(x + 4f, -5f - y, 13f, 6.5f); fill(if (far) d else b)
    }
    at(0f, -18f + bob, rot = 0.15f * push) {
        if (!cheer) limb(15f, d, 8f, -38f, 26f, -34f, 44f, -32f)
        move(-29f, 2f); curve(-35f, -30f, -24f, -56f, 2f, -56f); curve(28f, -56f, 35f, -28f, 29f, 2f); curve(12f, 12f, -12f, 12f, -29f, 2f); close(); fillIn(b) { ell(12f, -14f, 18f, 23f); fill(l) }
        if (cheer) for (s in floatArrayOf(-1f, 1f)) limb(15f, b, s * 20f, -40f, s * 36f, -46f, s * 40f, -70f - 6f * abs(sin(t * 6f))) else { limb(16f, b, 0f, -34f, 20f, -26f, 44f, -24f); ell(46f, -24f, 8.5f, 8.5f); fill(l) }
        at(5f, -72f, rot = -0.1f * push) {
            for (x in floatArrayOf(-19f, 19f)) { ell(x, -19f, 9.5f, 9.5f); fill(b); ell(x, -18f, 5.4f, 5.4f); fill(0xE3A98C) }
            ell(0f, 0f, 28f, 25f); fill(b); ell(8f, 9f, 13.5f, 10f); fill(l); ell(9f, 4f, 4.6f, 3.4f); fill(0x4A3230)
            for (x in floatArrayOf(-3f, 18f)) { ell(x, -3f, 2.7f, if (t % 2.9f > 0.12f) 3.7f else 0.7f); fill(0x33252A) }
            move(9f, 7f); line(9f, 10f); stroke(2f, 0x4A3230); arc(9f, 9f, 4.5f, 0.1f * pi, 0.9f * pi); stroke(2f, 0x4A3230)
            limb(10f, 0x4F9E93, -20f, 21f, 2f, 27f, 21f, 20f); limb(10f, 0x4F9E93, -15f, 24f, -21f, 42f)
        }
    }
}
