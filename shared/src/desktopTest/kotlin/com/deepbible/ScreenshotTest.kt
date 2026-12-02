package com.deepbible

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.deepbible.ui.AppState
import com.deepbible.ui.Screen
import com.deepbible.ui.Sheet
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test

/** Renders real app screens to PNG files in shared/build/screens for visual checks. */
class ScreenshotTest {
    private val out = File("build/screens").apply { mkdirs() }

    private fun ImageComposeScene.settle(ms: Long = 1500) {
        val end = System.currentTimeMillis() + ms
        var t = 0L
        while (System.currentTimeMillis() < end) {
            render(t); t += 16_000_000; Thread.sleep(16)
        }
    }

    private fun ImageComposeScene.shot(name: String) {
        settle()
        val img = render(System.nanoTime())
        File(out, "$name.png").writeBytes(img.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    @Test
    fun screens() = render(dark = false, prefix = "")

    @Test
    fun darkHome() {
        var state: AppState? = null
        val scene = ImageComposeScene(width = 1080, height = 2200, density = Density(2.75f)) {
            AppRoot(forceDark = true) { state = it }
        }
        val deadline = System.currentTimeMillis() + 30_000
        while (state == null && System.currentTimeMillis() < deadline) scene.settle(200)
        scene.shot("0-home-dark")
        scene.close()
    }

    private fun render(dark: Boolean, prefix: String) {
        var state: AppState? = null
        val scene = ImageComposeScene(width = 1080, height = 2200, density = Density(2.75f)) {
            AppRoot(forceDark = dark) { state = it }
        }
        val deadline = System.currentTimeMillis() + 30_000
        while (state == null && System.currentTimeMillis() < deadline) scene.settle(200)
        val s = state!!

        scene.shot("0-home")
        runBlocking { s.open(s.books.first { it.id == "JHN" }, 3) }
        s.navigate(Screen.Reader)
        scene.shot("1-reader-kjv")

        s.sheet = Sheet.Word("loved", listOf("G25"))
        scene.shot("2-word-sheet")

        s.sheet = Sheet.VerseWords("GEN", "Genesis", 1, 1)
        scene.shot("3-verse-words")

        s.sheet = Sheet.Occurrences("G26")
        scene.shot("4-occurrences")

        s.sheet = null
        s.navigate(Screen.Books)
        scene.shot("5-books")

        s.navigate(Screen.Translations)
        scene.shot("6-translations")

        s.navigate(Screen.Catalog)
        scene.settle(4000)
        scene.shot("7-catalog")

        s.navigate(Screen.Reader)
        s.toggleBookmark(16); s.setHighlight(16, 0); s.setHighlight(17, 1)
        scene.settle(800)
        s.sheet = Sheet.VerseWords("JHN", "John", 3, 16)
        scene.shot("8-verse-actions")
        s.sheet = null
        runBlocking { s.open(s.books.first { it.id == "JHN" }, 3, 16) }
        scene.shot("9-highlighted")

        s.navigate(Screen.Search)
        s.searchQuery = "born again"
        s.search()
        scene.shot("10-search")

        s.navigate(Screen.Bookmarks)
        scene.shot("11-bookmarks")

        s.navigate(Screen.Settings)
        scene.shot("12-settings")
        s.navigate(Screen.Home)
        scene.shot("13-home-with-saved")
        // leave no test marks behind
        s.toggleBookmark(16); s.setHighlight(16, null); s.setHighlight(17, null)
        scene.settle(800)
        scene.close()
    }
}
