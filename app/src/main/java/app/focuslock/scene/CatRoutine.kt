package app.focuslock.scene

import kotlin.math.sqrt

enum class Act { SIT, STRETCH, WALK, PLAY, CLIMB, PERCH, RUN, SLEEP }

/** 고양이가 한 동작을 하는 구간. [thing]은 쓰는 가구. */
class Step(val act: Act, val from: Spot, val to: Spot, val start: Float, val length: Float, val thing: String? = null) {
    fun progress(t: Float): Float = ((t - start) / length).coerceIn(0f, 1f)
    fun at(t: Float): Spot { val u = progress(t); return Spot(from.x + (to.x - from.x) * u, from.y + (to.y - from.y) * u) }
}

/** 놓인 가구를 차례로 찾아다니는 하루. 가구를 옮기면 그 자리로 찾아간다. */
// ponytail: 가구를 피해 가지 않고 곧게 걷는다. 겹치는 게 거슬리면 길 찾기를 넣는다.
class CatRoutine(placed: Map<String, Spot>) {
    val steps = mutableListOf<Step>()
    private var now = 0f
    private var here = Spot(206f, 240f)

    init {
        stay(Act.SIT, 4f); go(Spot(150f, 246f)); stay(Act.STRETCH, 3f)
        placed["cat_ball"]?.let { go(Spot(it.x - 42f, it.y - 2f)); stay(Act.PLAY, 5.5f, "cat_ball") }
        placed["cat_tower"]?.let {
            go(Spot(it.x - 40f, it.y + 8f))
            val floor = here; val seat = Spot(it.x - 10f * scale("cat_tower", it), it.y - 52.5f * scale("cat_tower", it))
            add(Act.CLIMB, floor, seat, 0.6f, "cat_tower"); add(Act.PERCH, seat, seat, 7f, "cat_tower"); add(Act.CLIMB, seat, floor, 0.6f, "cat_tower")
        }
        go(Spot(270f, 250f)); stay(Act.SIT, 5f)
        placed["cat_wheel"]?.let { go(Spot(it.x + 46f, it.y + 8f)); stay(Act.RUN, 7f, "cat_wheel") }
        val bed = placed["cat_cushion"]
        if (bed != null) { go(Spot(bed.x + 4f, bed.y - 7f)); add(Act.SLEEP, bed, bed, 12f, "cat_cushion") } else { go(Spot(120f, 262f)); stay(Act.SLEEP, 9f) }
        go(Spot(206f, 240f))
    }

    val length: Float get() = now
    fun at(t: Float): Step { val u = t % now; return steps.last { it.start <= u } }

    private fun scale(id: String, s: Spot) = Furniture.of(id)!!.scale(s.y)
    private fun stay(act: Act, sec: Float, thing: String? = null) = add(act, here, here, sec, thing)
    private fun add(act: Act, a: Spot, b: Spot, sec: Float, thing: String? = null) { steps += Step(act, a, b, now, sec, thing); now += sec }

    private fun go(to: Spot) {
        val p = Spot(to.x.coerceIn(24f, SCENE_W - 24f), to.y.coerceIn(FLOOR_TOP + 14f, SCENE_H - 14f)); val d = distance(here, p)
        if (d > 1f) add(Act.WALK, here, p, d / 33f); here = p
    }
}

/** 앞뒤로 움직이는 거리는 눌려 보이므로 늘려서 잰다. */
fun distance(a: Spot, b: Spot): Float { val dx = b.x - a.x; val dy = (b.y - a.y) * 1.7f; return sqrt(dx * dx + dy * dy) }
