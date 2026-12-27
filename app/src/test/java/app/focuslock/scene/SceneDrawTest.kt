package app.focuslock.scene

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 두 장면을 실제로 그려 본다. 결과는 build/scenes 에 남아 눈으로 볼 수 있다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SceneDrawTest {
    private val out = File("build/scenes").apply { mkdirs() }
    private val everything = SceneCatalog.all.map { it.id }.toSet()
    private val full = Furniture.all.associate { it.id to it.home }

    private fun shot(name: String, w: Int = 824, h: Int = 600, k: Float = 2f, draw: Pen.() -> Unit) {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.scale(k, k); Pen(c).draw()
        File(out, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val px = IntArray(w * h).also { b.getPixels(it, 0, w, 0, 0, w, h) }
        assertTrue("$name: 색이 너무 적다", px.toSet().size > 20)
    }

    private fun room(name: String, placed: Map<String, Spot>, act: Act?, coat: String = "cat_coat_cheese", wall: String = "cat_wall_violet") {
        val r = CatRoutine(placed); val s = r.steps.first { act == null || it.act == act }
        shot(name) { hall(wall); house(placed, r, Coat.of(coat), s.start + s.length * .45f) }
    }

    @Test fun catRoom() {
        room("cat_empty", emptyMap(), null); room("cat_walk", full, Act.WALK); room("cat_play", full, Act.PLAY, "cat_coat_gray", "cat_wall_mint")
        room("cat_perch", full, Act.PERCH, "cat_coat_black", "cat_wall_cream"); room("cat_run", full, Act.RUN, "cat_coat_white", "cat_wall_rose"); room("cat_sleep", full, Act.SLEEP); room("cat_stretch", full, Act.STRETCH)
    }

    @Test fun village() {
        val few = SceneCatalog.basics; val some = few + setOf("snow_house_2", "snow_house_3", "snow_trees", "snow_lamps")
        fun v(name: String, owned: Set<String>, hero: String, total: Int, m: Float, t: Float) = shot(name) { field(owned, total); village(owned, hero, total, m, t) }
        v("snow_start", few, "snow_hero_kid", 0, 1f, 3f); v("snow_roll", some, "snow_hero_kid", 2, 10f, 19f); v("snow_head", some, "snow_hero_penguin", 3, 17f, 9f)
        v("snow_build", some, "snow_hero_kid", 3, 23f, 1f); v("snow_full", everything, "snow_hero_bear", 12, 28f, 1f); v("snow_rest", everything, "snow_hero_penguin", 9, 6f, 36f)
    }

    @Test fun thumbs() = shot("thumbs", 8 * 150, 6 * 150, 1.5f) {
        SceneCatalog.all.forEachIndexed { i, item -> at(i % 8 * 100f, i / 8 * 100f) { thumb(item) } }
    }
}
