package app.focuslock.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Dp
import app.focuslock.platform.AppGraph
import app.focuslock.scene.*

private const val FRAME_MS = 33L

/** 지금 모드의 장면. [extraMs]: 아직 정산되지 않은 이번 잠금의 집중 시간(눈사람 진행에 더한다). */
@Composable
fun ModeScene(modifier: Modifier = Modifier, animate: Boolean = true, extraMs: Long = 0) {
    val st by remember { AppGraph.scenes.state() }.collectAsState(null)
    val s = st ?: return
    when (s.mode) {
        SceneMode.RPG -> BattleScene(modifier, animate)
        SceneMode.CAT -> CatScene(s, modifier, animate)
        SceneMode.SNOW -> SnowScene(s, modifier, animate, extraMs)
    }
}

/** [placed]·[lift]: 배치 중에 손가락을 따라다니는 자리와 가구. */
@Composable
fun CatScene(s: SceneState, modifier: Modifier = Modifier, animate: Boolean = true, placed: Map<String, Spot> = s.placed, lift: String? = null) {
    val wall = s.picked(Group.WALL)
    val coat = Coat.of(s.picked(Group.COAT))
    val routine = remember(placed) { CatRoutine(placed) }
    VectorScene(wall, modifier, animate, { hall(wall) }) { t -> house(placed, routine, coat, t, lift) }
}

@Composable
fun SnowScene(s: SceneState, modifier: Modifier = Modifier, animate: Boolean = true, extraMs: Long = 0) {
    val ms = s.villageMs + extraMs
    val total = snowmenAt(ms)
    VectorScene(s.owned to total, modifier, animate, { field(s.owned, total) }) { t -> village(s.owned, s.picked(Group.HERO), total, buildMinutes(ms), t) }
}

/** 움직이지 않는 [back]은 한 번만 그려 두고, [front]만 30fps로 다시 그린다. 화면이 꺼지면 멈춘다. */
@Composable
private fun VectorScene(key: Any, modifier: Modifier, animate: Boolean, back: Pen.() -> Unit, front: Pen.(Float) -> Unit) {
    var ms by remember { mutableLongStateOf(1000) }
    if (animate) LaunchedEffect(Unit) {
        while (true) withFrameMillis { ms = SystemClock.uptimeMillis() % 3_600_000 / FRAME_MS * FRAME_MS }
    }
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(SCENE_W / SCENE_H).clipToBounds()) {
        val w = constraints.maxWidth
        val k = w / SCENE_W
        val image = remember(key, w) {
            Bitmap.createBitmap(w.coerceAtLeast(1), (SCENE_H * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { b ->
                val c = AndroidCanvas(b); c.scale(k, k); Pen(c).back()
            }.asImageBitmap()
        }
        Canvas(Modifier.fillMaxSize()) {
            val t = ms / 1000f
            drawImage(image)
            drawIntoCanvas { val c = it.nativeCanvas; c.save(); c.scale(k, k); Pen(c).front(t); c.restore() }
        }
    }
}

@Composable
fun ItemThumb(item: SceneItem, size: Dp) = Canvas(Modifier.size(size).clip(MaterialTheme.shapes.medium)) {
    val k = this.size.width / 100
    drawRect(Color(if (item.group.mode == SceneMode.CAT) 0xFFCDAE9B else 0xFFAFC0E0)) // 어느 테마에서도 그림이 보이게
    drawIntoCanvas { val c = it.nativeCanvas; c.save(); c.scale(k, k); Pen(c).thumb(item); c.restore() }
}
