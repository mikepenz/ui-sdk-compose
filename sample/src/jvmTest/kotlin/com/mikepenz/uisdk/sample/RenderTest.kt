package com.mikepenz.uisdk.sample

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Renders the full app headlessly (Skia software surface through the Compose UI test harness) and writes PNGs to
 * `<project>/build/sample-screens/` for a human to look at. The assertions only check that something real was drawn.
 */
@OptIn(ExperimentalTestApi::class)
class RenderTest {
    private val outDir: File = File(System.getProperty("user.dir")).parentFile.resolve("build/sample-screens")

    private fun ComposeUiTest.snapshot(name: String): File {
        val bitmap: Bitmap = onRoot().captureToImage().asSkiaBitmap()
        val bytes = Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)!!.bytes
        outDir.mkdirs()
        val file = outDir.resolve("$name.png")
        file.writeBytes(bytes)
        assertEquals(1024, bitmap.width)
        assertTrue(bytes.size > 5_000, "$name: the PNG is not blank (${bytes.size} bytes)")
        // Count distinct colours: a real UI has text, surfaces and accents.
        val colors = HashSet<Int>()
        val pixels = Image.makeFromBitmap(bitmap).peekPixels()!!.buffer.bytes
        var i = 0
        while (i + 3 < pixels.size && colors.size < 50) {
            colors += (pixels[i].toInt() and 0xFF) or ((pixels[i + 1].toInt() and 0xFF) shl 8) or ((pixels[i + 2].toInt() and 0xFF) shl 16)
            i += 4 * 97
        }
        assertTrue(colors.size >= 8, "$name: expected several distinct colours, got ${colors.size}")
        return file
    }

    @Test
    fun rendersTheTasksScreenInLightAndDarkTheUndoToastAndTheCommandPalette() = runComposeUiTest {
        val vm = launch()
        vm.selected = listOf("t2")
        waitForIdle()
        snapshot("1-tasks-light")
        vm.dark = true
        waitForIdle()
        snapshot("2-tasks-dark")
        press(Key.K, ctrl = true)
        typeText("go")
        snapshot("3-command-palette-dark")
        press(Key.Escape)
        vm.dark = false
        vm.selected = listOf("t1", "t3")
        vm.delete(vm.selected)
        waitForIdle()
        snapshot("4-undo-toast-light")
        vm.screen = Screen.Projects
        waitForIdle()
        snapshot("5-projects-light")
        vm.screen = Screen.Settings
        waitForIdle()
        snapshot("6-settings-light")
    }
}
