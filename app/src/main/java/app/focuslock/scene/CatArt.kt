package app.focuslock.scene

import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** 고양이 털색. */
class Coat(val base: Int, val dark: Int, val light: Int, val far: Int, val paw: Int, val line: Int, val ear: Int = 0xE8A99B, val nose: Int = 0xC9655F, val eye: Int = 0xCFE08A) {
    companion object {
        private val all = mapOf(
            "cat_coat_cheese" to Coat(0xDE9550, 0xB26A32, 0xF8E4CB, 0xBE7A3E, 0xD8BFA2, 0x4A2F24),
            "cat_coat_gray" to Coat(0x9AA1B0, 0x666E80, 0xF0F2F6, 0x7C8494, 0xC4C9D3, 0x2B2F3A, eye = 0xF0D26A),
            "cat_coat_black" to Coat(0x413F50, 0x302E3C, 0x5D5B70, 0x343242, 0x4B495C, 0x15141B, ear = 0x8C6470, nose = 0x9A6A70, eye = 0xF2D95C),
            "cat_coat_white" to Coat(0xF4EFE8, 0xE0D7CB, 0xFFFFFF, 0xD6CDC2, 0xE8E0D6, 0x5A4A42, eye = 0x8FC4E8),
        )
        fun of(id: String): Coat = all[id] ?: all.getValue("cat_coat_cheese")
    }
}

/** 관절이 있는 옆모습 고양이. 원점은 몸 가운데 발밑, 몸길이 약 80f, 오른쪽을 본다. */
class CatArt(private val p: Pen, private val k: Coat) {
    /** 두 마디(l1, l2) 다리의 가운데 관절 자리. */
    private fun joint(x0: Float, y0: Float, x1: Float, y1: Float, l1: Float, l2: Float, bend: Float, use: (Float, Float) -> Unit) {
        val dx = x1 - x0; val dy = y1 - y0
        val d = sqrt(dx * dx + dy * dy).coerceIn(kotlin.math.abs(l1 - l2) + 0.01f, l1 + l2 - 0.01f)
        val a = atan2(dy, dx) + bend * acos(((l1 * l1 + d * d - l2 * l2) / (2f * l1 * d)).coerceIn(-1f, 1f))
        use(x0 + l1 * cos(a), y0 + l1 * sin(a))
    }

    private fun foreleg(sx: Float, sy: Float, fx: Float, fy: Float, cur: Float, col: Int, paw: Int) {
        val wx = fx - 1.5f - 5f * cur; val wy = fy - 8f + 2f * cur
        joint(sx, sy, wx, wy, 17f, 16f, 1f) { ex, ey -> p.taper(sx, sy, ex, ey, 14f, 9.5f, col); p.taper(ex, ey, wx, wy, 9f, 6.6f, col) }
        p.taper(wx, wy, fx + 0.5f, fy - 3f, 6.6f, 6.4f, col); p.ell(fx + 2.6f, fy - 2.6f, 5.4f, 3.1f); p.fill(paw)
    }

    private fun hindleg(hx: Float, hy: Float, fx: Float, fy: Float, cur: Float, col: Int, paw: Int) {
        val kx = fx - 7.5f - 2f * cur; val ky = fy - 13f - 2f * cur
        joint(hx, hy, kx, ky, 18f, 17f, -1f) { nx, ny -> p.taper(hx, hy, nx, ny, 24f, 14f, col); p.taper(nx, ny, kx, ky, 12.5f, 6.6f, col) }
        p.taper(kx, ky, fx - 1f, fy - 3f, 6.2f, 6f, col); p.ell(fx + 1.8f, fy - 2.6f, 5.8f, 3.1f); p.fill(paw)
    }

    private fun tail(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        fun b(u: Float, a: Float, b: Float, c: Float, d: Float): Float { val v = 1f - u; return v * v * v * a + 3f * v * v * u * b + 3f * v * u * u * c + u * u * u * d }
        for (i in 0 until 18) {
            val u = i / 18f; val n = u + 1f / 18f
            p.limb(8.5f - 2.6f * u, if (u > 0.82f || (u * 13f).toInt() % 3 == 2) k.dark else k.base, b(u, x0, x1, x2, x3), b(u, y0, y1, y2, y3), b(n, x0, x1, x2, x3), b(n, y0, y1, y2, y3))
        }
    }

    private fun ear(dx: Float, col: Int, inner: Boolean) {
        p.move(dx - 6f, -8f); p.curve(dx - 6f, -16f, dx - 3f, -22f, dx - 1f, -24f); p.curve(dx + 3f, -20f, dx + 6f, -14f, dx + 6.5f, -9f); p.close(); p.fill(col)
        if (inner) { p.move(dx - 2.5f, -10f); p.curve(dx - 2.5f, -15f, dx - 1f, -19f, dx, -20.5f); p.curve(dx + 2.5f, -17f, dx + 4f, -13f, dx + 4.4f, -10f); p.close(); p.fill(k.ear) }
    }

    private fun head(x: Float, y: Float, tilt: Float, eye: Float) = p.at(x, y, rot = tilt) {
        ear(6.5f, k.far, false)
        move(-14f, 1f); curve(-15f, -10f, -7f, -15f, 1f, -14.5f); curve(8f, -14f, 12f, -9f, 13.5f, -4f); curve(15.5f, -2f, 18.6f, 0f, 18.6f, 3.4f)
        curve(18.6f, 7.6f, 14f, 9.6f, 9f, 10.4f); curve(0f, 13.4f, -13f, 11f, -14f, 1f); close()
        fillIn(k.base) {
            ell(14f, 6.5f, 8.5f, 5.6f); fill(k.light); ell(4f, 13f, 11f, 4f); fill(k.light)
            limb(2.4f, k.dark, 1f, -15f, 3f, -9f); limb(2.4f, k.dark, -4f, -15f, -3f, -9.5f); limb(2.4f, k.dark, -15f, 0f, -6f, 1.5f); limb(2.4f, k.dark, -15f, 5f, -6f, 5.5f)
        }
        ear(-4f, k.base, true)
        if (eye > 0.3f) {
            at(8f, -2.4f, 1f, eye) { ell(0f, 0f, 3f, 3.1f); fill(k.eye); ell(0.7f, 0f, 1.35f, 2.7f); fill(0x1E1A22); ell(1.3f, -1.1f, 0.7f, 0.7f); fill(0xFFFFFF) }
            arc(8f, -2.2f, 3.3f, 1.05f * pi, 1.95f * pi); stroke(1f, k.line)
        } else { arc(8f, -4f, 3.3f, 0.15f * pi, 0.85f * pi); stroke(1.3f, k.line) }
        ell(18f, 2.2f, 1.9f, 1.5f); fill(k.nose); move(17.6f, 3.8f); curve(16.8f, 6.6f, 14f, 7f, 12.2f, 6f); stroke(0.9f, k.line)
        move(14f, 5f); line(27f, 0.7f); move(14f, 5f); line(27f, 5.3f); move(14f, 5f); line(27f, 9.7f); stroke(0.6f, 0xFFFFFF, 0.8f)
    }

    private fun torso(rx: Float, ry: Float, sx: Float, sy: Float, arch: Float) = with(p) {
        val mx = (rx + sx) / 2f; val my = (ry + sy) / 2f
        move(rx - 13f, ry - 1f); curve(rx - 13f, ry - 14f, rx - 4f, ry - 17f, rx + 8f, ry - 15f); curve(mx - 6f, my - 13f - arch, mx + 8f, my - 13f - arch, sx - 3f, sy - 15f)
        curve(sx + 8f, sy - 17f, sx + 16f, sy - 14f, sx + 17f, sy - 4f); curve(sx + 16f, sy + 8f, sx + 6f, sy + 14f, sx - 6f, sy + 12f)
        curve(mx + 6f, my + 13f, mx - 4f, my + 9f, rx + 10f, ry + 8f); curve(rx - 4f, ry + 13f, rx - 13f, ry + 9f, rx - 13f, ry - 1f); close()
        fillIn(k.base) {
            ell(mx + 6f, my + 16f, 26f, 8f); fill(k.light)
            for (i in 0..5) { val x = rx - 2f + i * (sx - rx) / 5.4f; limb(3.6f, k.dark, x, my - 20f - arch, x - 1.5f, my - 10f, x - 4.5f, my - 1f) }
        }
    }

    private fun haunch(rx: Float, ry: Float) { p.limb(3.2f, k.dark, rx - 7f, ry - 3f, rx + 2f, ry + 1f); p.limb(3.2f, k.dark, rx - 6f, ry + 5f, rx + 3f, ry + 8f) }

    /** 네 박자 걸음: 왼뒤, 왼앞, 오른뒤, 오른앞 순서로 딛는다. [ph] 0f~1이 한 걸음 주기. */
    fun walk(ph: Float, t: Float, eye: Float = 1f, stride: Float = 25f, lift: Float = 7f, duty: Float = 0.62f) {
        val b = 1.1f * sin(4f * pi * ph); val rx = -25f; val ry = -41f + b; val sx = 23f; val sy = -40f - b
        fun step(j: Float, off: Float, use: (Float, Float, Float) -> Unit) {
            val q = (ph + off) % 1f
            if (q < duty) use(j + stride * (0.5f - q / duty), 0f, 0f)
            else { val u = (q - duty) / (1f - duty); val up = sin(u * pi); use(j + stride * (-0.5f + u * u * (3f - 2f * u)), -lift * up, up) }
        }
        val w = 5f * sin(t * 1.7f); tail(rx - 10f, ry - 6f, rx - 26f, ry - 2f, rx - 32f, ry - 14f, rx - 42f + w * 0.4f, ry - 30f + w)
        step(rx + 1f, 0.5f) { x, y, c -> hindleg(rx + 1f, ry + 2f, x, y, c, k.far, k.paw) }
        step(sx + 2f, 0.75f) { x, y, c -> foreleg(sx + 2f, sy + 1f, x, y, c, k.far, k.paw) }
        torso(rx, ry, sx, sy, 0f)
        step(rx, 0f) { x, y, c -> hindleg(rx, ry + 1f, x, y, c, k.base, k.light) }; haunch(rx, ry)
        step(sx, 0.25f) { x, y, c -> foreleg(sx, sy + 1f, x, y, c, k.base, k.light) }
        val hx = sx + 19f + 1.2f * sin(4f * pi * ph + 0.6f); val hy = sy - 19f + b * 0.6f
        p.taper(sx + 4f, sy - 5f, hx - 4f, hy + 2f, 25f, 19f, k.base); head(hx, hy, 0.05f * sin(4f * pi * ph), eye)
    }

    /** [paw] 0f~1f: 앞발을 뻗어 툭 치는 정도. */
    fun sit(t: Float, paw: Float = 0f, look: Float = 0f, eye: Float = 1f) = with(p) {
        val w = 4f * sin(t * 1.6f); tail(-20f, -7f, -38f, -1f, -46f, -6f, -50f, -18f + w); foreleg(12f, -34f, 17f, 0f, 0f, k.far, k.paw)
        move(-26f, -5f); curve(-32f, -22f, -16f, -42f, -2f, -52f); curve(8f, -60f, 21f, -56f, 22f, -42f); curve(23f, -28f, 17f, -16f, 12f, -7f); curve(0f, 0f, -20f, 1f, -26f, -5f); close()
        fillIn(k.base) {
            ell(22f, -34f, 8f, 17f); fill(k.light)
            for (i in 0..4) limb(3.6f, k.dark, -34f + i * 5f, -20f - i * 8f, -21f + i * 5.4f, -13f - i * 8.4f)
        }
        at(-9f, -13f, rot = -0.25f) { ell(0f, 0f, 16.5f, 13f); fill(k.base) }
        limb(3.2f, k.dark, -19f, -19f, -12f, -24f); limb(3.2f, k.dark, -13f, -14f, -6f, -19f); taper(-12f, -4f, 4f, -3.4f, 8f, 6.4f, k.base); ell(6f, -3f, 6.4f, 3.2f); fill(k.light)
        if (paw > 0f) foreleg(13f, -36f, 24f + 15f * paw, -4f - 22f * paw, paw * 0.6f, k.base, k.light) else foreleg(13f, -36f, 19f, 0f, 0f, k.base, k.light)
        taper(10f, -46f, 15f, -60f, 25f, 19f, k.base); head(17f, -66f + 0.5f * sin(t * 2f), look, eye)
    }

    fun sleep(t: Float) = with(p) {
        val b = 1f + 0.03f * sin(t * 1.5f); ell(0f, -13f * b, 34f, 15.5f * b)
        fillIn(k.base) { for (i in 0..5) limb(3.6f, k.dark, -26f + i * 9f, -34f, -27f + i * 9.4f, -24f, -30f + i * 10f, -15f) }
        at(-15f, -9f, rot = 0.15f) { ell(0f, 0f, 16f, 9.5f); fill(k.base) }; limb(3.2f, k.dark, -24f, -14f, -17f, -17f)
        head(17f, -12.5f, 0.45f, 0f); tail(-31f, -7f, -22f, 4f, 4f, 3f, 22f, -2f)
    }

    /** 앞발을 뻗고 엉덩이를 드는 기지개. */
    fun stretch(u: Float) {
        val rx = -22f; val ry = -41f; val sx = 16f - 2f * u; val sy = -39f + 21f * u
        tail(rx - 9f, ry - 6f, rx - 18f, ry - 20f, rx - 12f, ry - 32f, rx - 20f, ry - 42f)
        hindleg(rx + 3f, ry + 2f, rx + 4f, 0f, 0f, k.far, k.paw); foreleg(sx + 3f, sy + 1f, sx + 5f + 27f * u, 0f, 0f, k.far, k.paw); torso(rx, ry, sx, sy, -5f * u)
        hindleg(rx, ry + 1f, rx - 1f, 0f, 0f, k.base, k.light); foreleg(sx, sy + 1f, sx + 2f + 30f * u, 0f, 0f, k.base, k.light)
        val hx = sx + 20f; val hy = sy - 17f + 3f * u; p.taper(sx + 4f, sy - 4f, hx - 4f, hy + 2f, 24f, 19f, k.base); head(hx, hy, -0.12f * u, 1f - u)
    }
}
