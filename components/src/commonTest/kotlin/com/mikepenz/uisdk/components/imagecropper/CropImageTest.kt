package com.mikepenz.uisdk.components.imagecropper

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CropImageTest {
    /** 4 × 2: red and green on top, blue and white below, each 2 × 1. */
    private fun quadrants(): ImageBitmap = ImageBitmap(4, 2).also { image ->
        val canvas = Canvas(image)
        listOf(Color.Red, Color.Green, Color.Blue, Color.White).forEachIndexed { index, color ->
            val left = index % 2 * 2f
            val top = (index / 2).toFloat()
            canvas.drawRect(Rect(left, top, left + 2f, top + 1f), Paint().apply { this.color = color })
        }
    }

    private fun ImageBitmap.corners(): List<Color> {
        val pixels = toPixelMap()
        return listOf(pixels[0, 0], pixels[width - 1, 0], pixels[0, height - 1], pixels[width - 1, height - 1])
    }

    @Test
    fun cutsTheBox() = runComposeUiTest {
        val result = cropImage(quadrants(), ImageCrop(2.0, 1.0, 2.0, 1.0))
        assertEquals(2 to 1, result.width to result.height)
        assertEquals(List(4) { Color.White }, result.corners())
    }

    @Test
    fun turnsClockwiseThenMirrors() = runComposeUiTest {
        val turned = cropImage(quadrants(), ImageCrop(0.0, 0.0, 2.0, 4.0, rotation = 90))
        assertEquals(listOf(Color.Blue, Color.Red, Color.White, Color.Green), turned.corners())
        val mirrored = cropImage(quadrants(), ImageCrop(0.0, 0.0, 2.0, 4.0, rotation = 90, flipX = true))
        assertEquals(listOf(Color.Red, Color.Blue, Color.Green, Color.White), mirrored.corners())
        val upsideDown = cropImage(quadrants(), ImageCrop(0.0, 0.0, 4.0, 2.0, flipY = true))
        assertEquals(listOf(Color.Blue, Color.White, Color.Red, Color.Green), upsideDown.corners())
    }

    @Test
    fun scalesKeepingTheRatioOfTheCrop() = runComposeUiTest {
        val crop = ImageCrop(0.0, 0.0, 4.0, 2.0)
        assertEquals(40 to 20, cropImage(quadrants(), crop, width = 40).let { it.width to it.height })
        assertEquals(20 to 10, cropImage(quadrants(), crop, height = 10).let { it.width to it.height })
        assertEquals(8 to 8, cropImage(quadrants(), crop, width = 8, height = 8).let { it.width to it.height })
    }

    @Test
    fun aCircleLeavesTheCornersTransparent() = runComposeUiTest {
        val result = cropImage(quadrants(), ImageCrop(0.0, 0.0, 4.0, 2.0), width = 40, shape = ImageCropperShape.Circle)
        assertEquals(List(4) { 0f }, result.corners().map { it.alpha })
        assertEquals(1f, result.toPixelMap()[10, 5].alpha)
    }

    @Test
    fun encodesAndFallsBackToPng() = runComposeUiTest {
        val png = encodeImage(quadrants())
        assertEquals("image/png", png.type)
        assertEquals(listOf<Byte>(-119, 80, 78, 71), png.bytes.take(4))
        val jpeg = encodeImage(quadrants(), "image/jpeg")
        assertEquals("image/jpeg", jpeg.type)
        assertEquals(listOf<Byte>(-1, -40), jpeg.bytes.take(2))
        assertEquals("image/png", encodeImage(quadrants(), "image/tiff").type)
    }
}
