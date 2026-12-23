package app.focuslock.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.focuslock.character.SpriteLayers

/** 이름 목록을 그림 ID로 바꾼다. 찾지 못한 이름은 건너뛴다. */
fun resolveIds(names: List<String>, lookup: (String) -> Int): List<Int> =
    names.map(lookup).filter { it != 0 }

private fun ids(c: Context, names: List<String>) = resolveIds(names) { name ->
    c.resources.getIdentifier(name, "drawable", c.packageName).also { if (it == 0) Log.w("Sprite", "drawable 없음: $name") }
}

private fun decode(c: Context, id: Int): Bitmap? =
    BitmapFactory.decodeResource(c.resources, id, BitmapFactory.Options().apply { inScaled = false })

fun loadImage(c: Context, name: String): ImageBitmap? = ids(c, listOf(name)).firstOrNull()?.let { decode(c, it) }?.asImageBitmap()

/** 층별 그림을 아래에서 위로 한 장으로 합친다. 그림이 없는 층은 건너뛴다. */
fun composeSprite(c: Context, names: List<String>): ImageBitmap {
    val out = Bitmap.createBitmap(SpriteLayers.SPRITE_PX, SpriteLayers.SPRITE_PX, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    ids(c, names).forEach { id -> decode(c, id)?.let { canvas.drawBitmap(it, 0f, 0f, null) } }
    return out.asImageBitmap()
}

/** 합친 그림의 가운데 [crop]픽셀만 [size] 크기로, 픽셀이 번지지 않게 정수배로 그린다. */
@Composable
fun Sprite(names: List<String>, size: Dp, modifier: Modifier = Modifier, crop: Int = 72) {
    val c = LocalContext.current
    val img = remember(names) { composeSprite(c, names) }
    Canvas(modifier.size(size)) {
        val k = (this.size.minDimension / crop).toInt().coerceAtLeast(1)
        val off = (SpriteLayers.SPRITE_PX - crop) / 2
        val pad = ((this.size.minDimension - crop * k) / 2).toInt()
        drawImage(
            img, IntOffset(off, off), IntSize(crop, crop), IntOffset(pad, pad), IntSize(crop * k, crop * k),
            filterQuality = FilterQuality.None,
        )
    }
}
