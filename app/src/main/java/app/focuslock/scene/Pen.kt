package app.focuslock.scene

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

const val pi = PI.toFloat()
/** 두 장면의 좌표 크기. */
const val SCENE_W = 412f
const val SCENE_H = 300f

fun ease(q: Float): Float { val c = q.coerceIn(0f, 1f); return c * c * (3 - 2 * c) }

/** 움직이지 않는 고른 난수(0~1). 눈송이 자리에 쓴다. */
fun rnd(i: Int): Float { val v = sin(i * 127.1 + 3) * 43758.5453; return (v - kotlin.math.floor(v)).toFloat() }

/** 도형을 이어 그리는 얇은 도우미. 경로를 만들고 [fill]·[stroke]하면 비워진다. 색은 0xRRGGBB. */
class Pen(private val c: Canvas) {
    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val box = RectF()

    fun move(x: Float, y: Float) = path.moveTo(x, y)
    fun line(x: Float, y: Float) = path.lineTo(x, y)
    fun curve(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) = path.cubicTo(a, b, c, d, e, f)
    fun close() = path.close()
    fun rect(x: Float, y: Float, w: Float, h: Float) = path.addRect(x, y, x + w, y + h, Path.Direction.CW)
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float) = path.addRoundRect(x, y, x + w, y + h, r, r, Path.Direction.CW)
    fun ell(x: Float, y: Float, rx: Float, ry: Float) = path.addOval(x - rx, y - ry, x + rx, y + ry, Path.Direction.CW)
    /** 라디안 [from]에서 [to]까지의 호. */
    fun arc(x: Float, y: Float, r: Float, from: Float, to: Float) {
        box.set(x - r, y - r, x + r, y + r); path.addArc(box, from * 180 / pi, (to - from) * 180 / pi)
    }

    private fun color(col: Int, a: Float) { paint.shader = null; paint.color = col or (0xFF shl 24); paint.alpha = (a * 255).toInt().coerceIn(0, 255) }

    fun fill(col: Int, a: Float = 1f) { color(col, a); paint.style = Paint.Style.FILL; c.drawPath(path, paint); path.rewind() }

    fun stroke(w: Float, col: Int, a: Float = 1f) {
        color(col, a); paint.style = Paint.Style.STROKE; paint.strokeWidth = w
        paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
        c.drawPath(path, paint); path.rewind()
    }

    /** 경로를 칠하고, [block]은 그 안쪽에만 그린다. */
    inline fun fillIn(col: Int, block: Pen.() -> Unit) { clipFill(col); block(); restore() }
    fun clipFill(col: Int) { color(col, 1f); paint.style = Paint.Style.FILL; c.drawPath(path, paint); c.save(); c.clipPath(path); path.rewind() }
    fun restore() = c.restore()

    fun gradient(y0: Float, y1: Float, top: Int, bottom: Int) {
        paint.style = Paint.Style.FILL; paint.color = 0xFF shl 24
        paint.shader = LinearGradient(0f, y0, 0f, y1, top or (0xFF shl 24), bottom or (0xFF shl 24), Shader.TileMode.CLAMP)
        c.drawPath(path, paint); path.rewind()
    }

    fun glow(x: Float, y: Float, r: Float) {
        paint.style = Paint.Style.FILL; paint.color = 0xFF shl 24
        paint.shader = RadialGradient(x, y, r, 0x57FFDB8C, 0x00FFDB8C, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, paint)
    }

    fun poly(col: Int, a: Float, vararg p: Float) {
        path.moveTo(p[0], p[1]); for (i in 2 until p.size step 2) path.lineTo(p[i], p[i + 1]); path.close(); fill(col, a)
    }

    /** 점 4개면 곡선, 아니면 꺾은선. */
    fun limb(w: Float, col: Int, vararg p: Float) {
        path.moveTo(p[0], p[1])
        if (p.size == 8) path.cubicTo(p[2], p[3], p[4], p[5], p[6], p[7])
        else for (i in 2 until p.size step 2) path.lineTo(p[i], p[i + 1])
        stroke(w, col)
    }

    /** 굵기가 변하는 팔다리 한 마디. */
    fun taper(x0: Float, y0: Float, x1: Float, y1: Float, w0: Float, w1: Float, col: Int) {
        val a = atan2(y1 - y0, x1 - x0); val nx = -sin(a) / 2; val ny = cos(a) / 2
        path.moveTo(x0 + nx * w0, y0 + ny * w0); path.lineTo(x1 + nx * w1, y1 + ny * w1)
        path.lineTo(x1 - nx * w1, y1 - ny * w1); path.lineTo(x0 - nx * w0, y0 - ny * w0); path.close(); fill(col)
        ell(x0, y0, w0 / 2, w0 / 2); fill(col); ell(x1, y1, w1 / 2, w1 / 2); fill(col)
    }

    inline fun at(x: Float, y: Float, sx: Float = 1f, sy: Float = abs(sx), rot: Float = 0f, block: Pen.() -> Unit) { push(x, y, sx, sy, rot); block(); restore() }
    fun push(x: Float, y: Float, sx: Float, sy: Float, rot: Float) {
        c.save(); c.translate(x, y); if (rot != 0f) c.rotate(rot * 180 / pi); if (sx != 1f || sy != 1f) c.scale(sx, sy)
    }
}
