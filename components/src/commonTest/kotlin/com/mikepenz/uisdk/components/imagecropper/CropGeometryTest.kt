package com.mikepenz.uisdk.components.imagecropper

import com.mikepenz.uisdk.core.move.ResizeEdge
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CropGeometryTest {
    private fun geometry(
        w: Int = 400,
        h: Int = 200,
        rotation: Int = 0,
        aspect: Double? = null,
        minW: Double = 10.0,
        minH: Double = 10.0,
        maxZoom: Double = 4.0,
    ) = CropGeometry(ImageSize(w, h), rotation, minW, minH, aspect, maxZoom)

    private fun near(expected: Double, actual: Double, eps: Double = 1e-6) = assertTrue(abs(expected - actual) <= eps, "expected $expected but was $actual")

    private fun assertCrop(x: Double, y: Double, w: Double, h: Double, c: ImageCrop) {
        near(x, c.x)
        near(y, c.y)
        near(w, c.width)
        near(h, c.height)
    }

    @Test
    fun imageSizeMustBePositive() {
        assertFailsWith<IllegalArgumentException> { ImageSize(0, 10) }
    }

    @Test
    fun defaultCropIsFourFifthsCenteredOrTheWholeFrame() {
        val g = geometry()
        assertCrop(40.0, 20.0, 320.0, 160.0, g.defaultCrop(frame = false, flipX = false, flipY = false))
        assertCrop(0.0, 0.0, 400.0, 200.0, g.defaultCrop(frame = true, flipX = false, flipY = false))
    }

    @Test
    fun defaultCropFollowsTheAspectRatio() {
        val square = geometry(aspect = 1.0)
        // The largest square in 400x200 is 200x200; four fifths is 160, centered.
        assertCrop(120.0, 20.0, 160.0, 160.0, square.defaultCrop(false, false, false))
        val wide = geometry(aspect = 16.0 / 9.0)
        val c = wide.defaultCrop(false, false, false)
        near(16.0 / 9.0, c.width / c.height)
        near(200.0 - c.x - c.width / 2.0, 0.0, 200.0)
    }

    @Test
    fun rotatedImagesSwapTheDisplayedSize() {
        val g = geometry(rotation = 90)
        assertEquals(200.0, g.dw)
        assertEquals(400.0, g.dh)
        assertEquals(90, g.defaultCrop(false, false, false).rotation)
    }

    @Test
    fun zoomIsOneAtTheLargestCropAtItsRatio() {
        val g = geometry()
        near(1.0, g.zoomOf(ImageCrop(0.0, 0.0, 400.0, 200.0)))
        near(2.0, g.zoomOf(ImageCrop(0.0, 0.0, 200.0, 100.0)))
        // A tall free crop: its ratio 0.5 fits 100x200 at most.
        near(2.0, g.zoomOf(ImageCrop(0.0, 0.0, 50.0, 100.0)))
    }

    @Test
    fun withZoomScalesAboutTheMiddleAndClamps() {
        val g = geometry()
        val c = ImageCrop(100.0, 50.0, 200.0, 100.0)
        val zoomed = g.withZoom(c, 2.0)
        near(2.0, g.zoomOf(zoomed))
        near(c.x + c.width / 2, zoomed.x + zoomed.width / 2)
        near(c.y + c.height / 2, zoomed.y + zoomed.height / 2)
        near(1.0, g.zoomOf(g.withZoom(c, 0.2)))
        near(4.0, g.zoomOf(g.withZoom(c, 99.0)))
    }

    @Test
    fun withZoomKeepsTheAnchorPointStill() {
        val g = geometry()
        val c = ImageCrop(0.0, 0.0, 400.0, 200.0)
        val zoomed = g.withZoom(c, 2.0, ax = 100.0, ay = 50.0)
        // The anchor kept its relative place (25%, 25%) in the crop.
        near(0.25, (100.0 - zoomed.x) / zoomed.width)
        near(0.25, (50.0 - zoomed.y) / zoomed.height)
    }

    @Test
    fun minimumSizeLimitsTheZoom() {
        val g = geometry(minW = 200.0, minH = 100.0, maxZoom = 10.0)
        near(2.0, g.maxZoomAt(ImageCrop(0.0, 0.0, 400.0, 200.0)))
        near(2.0, g.zoomOf(g.withZoom(ImageCrop(0.0, 0.0, 400.0, 200.0), 8.0)))
    }

    @Test
    fun clampKeepsTheCropInsideTheImageAndAtTheRatio() {
        val g = geometry(aspect = 2.0)
        val c = g.clamp(ImageCrop(380.0, 190.0, 600.0, 10.0))
        assertTrue(c.x >= 0.0 && c.x + c.width <= 400.0 + 1e-9)
        assertTrue(c.y >= 0.0 && c.y + c.height <= 200.0 + 1e-9)
        near(2.0, c.width / c.height)
    }

    @Test
    fun moveStaysInsideTheImage() {
        val g = geometry()
        val c = ImageCrop(100.0, 50.0, 100.0, 100.0)
        assertCrop(130.0, 70.0, 100.0, 100.0, g.move(c, 30.0, 20.0))
        assertCrop(300.0, 100.0, 100.0, 100.0, g.move(c, 1000.0, 1000.0))
        assertCrop(0.0, 0.0, 100.0, 100.0, g.move(c, -1000.0, -1000.0))
    }

    @Test
    fun resizeFromAHandleRespectsTheMinimumAndTheBounds() {
        val g = geometry(minW = 40.0, minH = 40.0)
        val c = ImageCrop(100.0, 50.0, 100.0, 100.0)
        assertCrop(100.0, 50.0, 130.0, 100.0, g.resize(c, ResizeEdge.E, 30.0, 0.0))
        assertCrop(100.0, 50.0, 40.0, 100.0, g.resize(c, ResizeEdge.E, -500.0, 0.0))
        assertCrop(0.0, 50.0, 200.0, 100.0, g.resize(c, ResizeEdge.W, -500.0, 0.0))
        assertCrop(100.0, 0.0, 100.0, 150.0, g.resize(c, ResizeEdge.N, 0.0, -500.0))
    }

    @Test
    fun resizeKeepsTheAspectRatioWhenFixed() {
        val g = geometry(aspect = 1.0, minW = 10.0, minH = 10.0)
        val c = ImageCrop(100.0, 50.0, 100.0, 100.0)
        val r = g.resize(c, ResizeEdge.SE, 40.0, 10.0)
        near(1.0, r.width / r.height)
        assertTrue(r.width > 100.0)
        val east = g.resize(c, ResizeEdge.E, 30.0, 0.0)
        near(1.0, east.width / east.height)
    }

    @Test
    fun shiftOnACornerOfAFreeCropKeepsTheCurrentRatio() {
        val g = geometry()
        val c = ImageCrop(50.0, 50.0, 100.0, 50.0)
        val r = g.resize(c, ResizeEdge.SE, 40.0, 0.0, keepRatio = true)
        near(2.0, r.width / r.height)
        val free = g.resize(c, ResizeEdge.SE, 40.0, 0.0)
        near(140.0, free.width)
        near(50.0, free.height)
    }

    @Test
    fun rotatingClockwiseMovesTheCropWithTheImage() {
        val g = geometry()
        // Top left 100x50 of a 400x200 image becomes the top right of the 200x400 image.
        val r = g.rotate(ImageCrop(0.0, 0.0, 100.0, 50.0), 1)
        assertCrop(150.0, 0.0, 50.0, 100.0, r)
        assertEquals(90, r.rotation)
    }

    @Test
    fun rotatingCounterclockwiseMovesTheCropTheOtherWay() {
        val g = geometry()
        val r = g.rotate(ImageCrop(0.0, 0.0, 100.0, 50.0), -1)
        assertCrop(0.0, 300.0, 50.0, 100.0, r)
        assertEquals(270, r.rotation)
    }

    @Test
    fun fourQuarterTurnsAreTheIdentity() {
        var c = ImageCrop(30.0, 20.0, 100.0, 60.0)
        var g = geometry()
        repeat(4) {
            c = g.rotate(c, 1)
            g = geometry(rotation = c.rotation)
        }
        assertCrop(30.0, 20.0, 100.0, 60.0, c)
        assertEquals(0, c.rotation)
    }

    @Test
    fun clockwiseThenCounterclockwiseCancels() {
        val g = geometry()
        val c = ImageCrop(30.0, 20.0, 100.0, 60.0)
        val turned = g.rotate(c, 1)
        val back = geometry(rotation = turned.rotation).rotate(turned, -1)
        assertCrop(30.0, 20.0, 100.0, 60.0, back)
        assertEquals(0, back.rotation)
    }

    @Test
    fun flippingMirrorsTheCropAndTogglesTheFlag() {
        val g = geometry()
        val c = ImageCrop(10.0, 20.0, 100.0, 60.0)
        val h = g.flip(c, FlipDirection.Horizontal)
        assertCrop(290.0, 20.0, 100.0, 60.0, h)
        assertTrue(h.flipX)
        assertFalse(h.flipY)
        val v = g.flip(c, FlipDirection.Vertical)
        assertCrop(10.0, 120.0, 100.0, 60.0, v)
        assertTrue(v.flipY)
        assertEquals(c, g.flip(h, FlipDirection.Horizontal))
    }

    @Test
    fun aQuarterTurnExchangesTheMeaningOfTheFlipFlags() {
        val g = geometry()
        val flipped = g.flip(ImageCrop(0.0, 0.0, 100.0, 60.0), FlipDirection.Horizontal)
        val turned = g.rotate(flipped, 1)
        assertFalse(turned.flipX)
        assertTrue(turned.flipY)
    }

    @Test
    fun refitKeepsTheMiddleAndTheWidthWhereTheImageAllows() {
        val g = geometry(aspect = 1.0)
        val c = ImageCrop(100.0, 50.0, 100.0, 50.0)
        val r = g.refit(c, 1.0)
        near(1.0, r.width / r.height)
        near(100.0, r.width)
        near(150.0, r.x + r.width / 2)
        near(75.0, r.y + r.height / 2)
        // Too wide for the image height: limited to the largest that fits.
        val big = g.refit(ImageCrop(0.0, 0.0, 400.0, 100.0), 1.0)
        near(200.0, big.width)
    }

    @Test
    fun sameComparesWithTolerance() {
        val g = geometry()
        assertTrue(g.same(ImageCrop(1.0, 2.0, 3.0, 4.0), ImageCrop(1.0 + 1e-9, 2.0, 3.0, 4.0)))
        assertFalse(g.same(ImageCrop(1.0, 2.0, 3.0, 4.0), ImageCrop(1.0, 2.0, 3.0, 4.0, rotation = 90)))
    }
}
