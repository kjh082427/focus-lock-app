package app.focuslock.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.focuslock.character.*
import app.focuslock.platform.AppGraph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val FAR_H = 84
private const val SCENE_H = 112
/** 128 그림에서 발이 닿는 높이(94)가 풀 위에 오도록 하는 위치. */
private const val SPRITE_TOP = FAR_H + 3 - 94
private const val HERO_X = 66
private const val FRAME_MS = 33L

private class Art(
    val far: ImageBitmap?, val ground: ImageBitmap?,
    val hero: Map<Pose, ImageBitmap>, val monsters: List<Map<MonsterPose, ImageBitmap>>,
    val attack: List<ImageBitmap?>, val hit: List<ImageBitmap?>,
)

private fun loadArt(c: Context, cls: GameClass, gender: Gender, equipped: Map<Slot, String>): Art {
    fun fx(kind: String) = (1..3).map { loadImage(c, "fx_$kind$it") }
    val armed = equipped[Slot.WEAPON] != null
    val poses = listOf(Pose.IDLE) + Pose.WALK + (0..2).map { attackPose(cls, armed, it) }
    return Art(
        loadImage(c, "bg_far"), loadImage(c, "bg_ground"),
        poses.associateWith { composeSprite(c, SpriteLayers.character(cls, gender, equipped, it)) },
        SpriteLayers.MONSTER_NAMES.indices.map { i ->
            MonsterPose.values().associateWith { composeSprite(c, listOf(SpriteLayers.monster(i.toLong(), it))) }
        },
        fx(effectFor(cls, equipped[Slot.WEAPON])), fx("hit"),
    )
}

/**
 * 걷는 전투 장면. 화면이 그려지는 동안만 진행하고(프레임 기반) 터치는 받지 않는다.
 * [animate]가 false면 캐릭터가 서 있는 정지 그림.
 */
@Composable
fun BattleScene(modifier: Modifier = Modifier, animate: Boolean = true) {
    val st by remember { AppGraph.character.state() }.collectAsState(null)
    val cls = st?.cls
    val gender = st?.gender
    val equipped = st?.equipped.orEmpty()
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val k = density.roundToInt().coerceAtLeast(1)
    val art by produceState<Art?>(null, cls, gender, equipped) {
        value = if (cls == null || gender == null) null else withContext(Dispatchers.Default) { loadArt(context, cls, gender, equipped) }
    }
    var ms by remember { mutableLongStateOf(0) }
    if (animate) LaunchedEffect(Unit) {
        var start = -1L
        // 30fps면 픽셀 그림에 충분하다 — 같은 값이면 다시 그리지 않는다.
        while (true) withFrameMillis { now -> if (start < 0) start = now; ms = (now - start) / FRAME_MS * FRAME_MS }
    }
    Canvas(modifier.fillMaxWidth().height(with(LocalDensity.current) { (SCENE_H * k).toDp() })) {
        val a = art ?: return@Canvas
        val c = cls ?: return@Canvas
        if (animate) drawBattle(a, c, equipped[Slot.WEAPON] != null, BattleScript.frame(ms, c.range), ms, k)
        else {
            tile(a.far, 0f, 0, k); tile(a.ground, 0f, FAR_H, k)
            art(a.hero[Pose.IDLE], size.width / k / 2f, SPRITE_TOP, k)
        }
    }
}

/** 가로 가운데가 [cx]에 오게 그린다(그림 픽셀 단위). */
private fun DrawScope.art(img: ImageBitmap?, cx: Float, top: Int, k: Int, alpha: Float = 1f) {
    img ?: return
    drawImage(
        img, dstOffset = IntOffset(((cx - img.width / 2f) * k).roundToInt(), top * k),
        dstSize = IntSize(img.width * k, img.height * k), alpha = alpha, filterQuality = FilterQuality.None,
    )
}

private fun DrawScope.tile(img: ImageBitmap?, scroll: Float, top: Int, k: Int) {
    img ?: return
    var x = -((scroll % img.width) * k).roundToInt()
    while (x < size.width) {
        drawImage(img, dstOffset = IntOffset(x, top * k), dstSize = IntSize(img.width * k, img.height * k), filterQuality = FilterQuality.None)
        x += img.width * k
    }
}

private fun DrawScope.drawBattle(a: Art, cls: GameClass, armed: Boolean, f: BattleFrame, ms: Long, k: Int) {
    tile(a.far, f.scroll / 4, 0, k)
    tile(a.ground, f.scroll, FAR_H, k)
    val walk = (ms / 150 % 4).toInt()
    f.monsters.forEach { m ->
        val set = a.monsters[Math.floorMod(m.index, a.monsters.size.toLong()).toInt()]
        val pose = when { m.down -> MonsterPose.DOWN; f.attacking -> MonsterPose.IDLE; else -> MonsterPose.WALK[walk] }
        art(set[pose], HERO_X + m.distance, SPRITE_TOP, k, m.alpha)
    }
    if (!f.attacking) { art(a.hero[Pose.WALK[walk]], HERO_X.toFloat(), SPRITE_TOP, k); return }

    val t = f.attackMs
    val step = BattleScript.attackStep(t)
    val lunge = if (cls == GameClass.ROGUE && step > 0) 14f else 0f // 도적은 살짝 뛰어든다
    art(a.hero[attackPose(cls, armed, step)], HERO_X + lunge, SPRITE_TOP, k)
    val fxTop = FAR_H - 46
    val fly = (t - 160f) / (BattleScript.HIT_MS - 160f)
    when (cls) {
        GameClass.WARRIOR -> if (t in 160..459) art(a.attack[((t - 160) / 100).toInt()], HERO_X + 22f, fxTop, k)
        GameClass.ROGUE -> if (t in 160..459) art(a.attack[((t - 160) / 100).toInt()], HERO_X + 46f, fxTop, k)
        GameClass.MAGE -> if (fly in 0f..1f) art(a.attack[(t / 60 % 3).toInt()], HERO_X + 26 + fly * (cls.range - 36), fxTop, k)
    }
    val h = t - BattleScript.HIT_MS
    if (h in 0..209) art(a.hit[(h / 70).toInt()], HERO_X + cls.range.toFloat(), fxTop, k)
}
