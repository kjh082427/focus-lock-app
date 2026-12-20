package app.focuslock.ui

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import app.focuslock.character.SpriteLayers

private val warnedSprites = HashSet<String>()

/** 이름 목록을 그림 ID로 바꾼다. 찾지 못한 이름은 건너뛴다. */
fun resolveIds(names: List<String>, lookup: (String) -> Int): List<Int> =
    names.map(lookup).filter { it != 0 }

/** 층별 그림을 아래에서 위로 겹쳐 그린다. 그림이 없는 층은 건너뛴다. */
@Composable
fun Sprite(names: List<String>, scale: Int = 2, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val ids = remember(names) {
        resolveIds(names) { name ->
            context.resources.getIdentifier(name, "drawable", context.packageName).also {
                if (it == 0 && warnedSprites.add(name)) Log.w("Sprite", "drawable 없음: $name")
            }
        }
    }
    Box(modifier.size((SpriteLayers.SPRITE_PX * scale).dp)) {
        ids.forEach { id ->
            Image(
                bitmap = ImageBitmap.imageResource(id),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.None,
            )
        }
    }
}
