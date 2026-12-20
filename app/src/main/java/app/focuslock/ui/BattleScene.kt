package app.focuslock.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import app.focuslock.character.*
import app.focuslock.platform.AppGraph

/** 화면이 그려지는 동안만 진행한다(프레임 기반). 터치 없음. */
@Composable
fun BattleScene() {
    val st by remember { AppGraph.character.state() }.collectAsState(null)
    val cls = st?.cls ?: return
    val gender = st?.gender ?: return
    val equipped = st?.equipped ?: emptyMap()
    var tick by remember { mutableLongStateOf(0) }
    LaunchedEffect(Unit) {
        var start = -1L
        while (true) withFrameMillis { now ->
            if (start < 0) start = now
            tick = ((now - start) / BattleTimeline.TICK_MS).coerceAtLeast(0)
        }
    }
    val f = BattleTimeline.frame(tick)
    val context = LocalContext.current
    val bg = remember { context.resources.getIdentifier(SpriteLayers.BACKGROUND, "drawable", context.packageName) }
    Box(Modifier.fillMaxWidth().height(256.dp).clipToBounds()) {
        if (bg != 0) Image(
            ImageBitmap.imageResource(bg), null, Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop, filterQuality = FilterQuality.None,
        )
        Sprite(SpriteLayers.character(cls, gender, equipped, f.pose), 2, Modifier.align(Alignment.BottomStart).offset(x = (-40).dp))
        Sprite(listOf(SpriteLayers.monster(f.monster, f.monsterPose)), 2, Modifier.align(Alignment.BottomEnd).offset(x = 40.dp))
    }
}
