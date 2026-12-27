package com.mikepenz.uisdk.components.imagecropper

import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.geometry.Size
import com.mikepenz.uisdk.core.move.ResizeBox
import com.mikepenz.uisdk.core.move.ResizeEdge
import com.mikepenz.uisdk.core.move.ResizeOptions
import com.mikepenz.uisdk.core.move.ResizeState
import com.mikepenz.uisdk.core.move.createResize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * A crop in image pixels, measured from the top left of the image as it is displayed (after [rotation] and the flips), as
 * ui-sdk's `ImageCrop`. [rotation] is a multiple of 90 degrees clockwise.
 */
public data class ImageCrop(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val rotation: Int = 0,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
)

/** Which way [ImageCropperScope.ImageCropperFlip] mirrors the image. */
public enum class FlipDirection {
    /** Left-right mirror. */
    Horizontal,

    /** Top-bottom mirror. */
    Vertical,
}

/** How the selection and the image relate. */
public enum class ImageCropperMode {
    /** The selection moves and resizes over the whole image; handles are shown. */
    Box,

    /** The selection is fixed at the largest size that fits; dragging pans the image, zoom scales it. */
    Frame,
}

/** The outline of the selection (a circle is still a box crop). */
public enum class ImageCropperShape { Rectangle, Circle }

/** The natural size of the image in pixels, as the host decoded it. */
public data class ImageSize(val width: Int, val height: Int) {
    init {
        require(width > 0 && height > 0) { "an image has a positive size" }
    }
}

/**
 * The geometry of cropping an image of [natural] size turned by [rotation]: everything is in displayed image pixels.
 * Resizing and moving reuse the `core.move` resize math (min size, bounds, aspect).
 */
internal class CropGeometry(
    natural: ImageSize,
    val rotation: Int,
    private val minWidth: Double,
    private val minHeight: Double,
    val aspect: Double?,
    private val maxZoom: Double,
) {
    private val turned = rotation % 180 != 0

    /** Displayed width. */
    val dw: Double = (if (turned) natural.height else natural.width).toDouble()

    /** Displayed height. */
    val dh: Double = (if (turned) natural.width else natural.height).toDouble()

    private val minW: Double = min(max(minWidth, 1.0), dw)
    private val minH: Double = min(max(minHeight, 1.0), dh)

    /** The largest crop at width-over-height [ratio] that fits the image. */
    fun largest(ratio: Double): Size {
        val w = min(dw, dh * ratio)
        return Size(w, w / ratio)
    }

    /** Four fifths of the largest crop (the largest in a frame), centered; at the aspect ratio when there is one. */
    fun defaultCrop(frame: Boolean, flipX: Boolean, flipY: Boolean): ImageCrop {
        val full = if (aspect != null) largest(aspect) else Size(dw, dh)
        val k = if (frame) 1.0 else 0.8
        val w = full.width * k
        val h = full.height * k
        return clamp(ImageCrop((dw - w) / 2.0, (dh - h) / 2.0, w, h, rotation, flipX, flipY))
    }

    private fun box(c: ImageCrop) = ResizeBox(c.x, c.y, c.width, c.height)

    private fun ImageCrop.with(b: ResizeBox) = copy(x = b.x, y = b.y, width = b.width, height = b.height)

    private fun state(ratio: Double?): ResizeState = createResize(
        emptyMap(),
        ResizeOptions(
            set = { _, _ -> true },
            min = { Size(minW, minH) },
            bounds = { Rect(0.0, 0.0, dw, dh) },
            aspect = { ratio },
        ),
    )

    /** Fits [c] to the image: size within min and the image, position inside. */
    fun clamp(c: ImageCrop): ImageCrop {
        val ratio = aspect
        var w = c.width.coerceIn(minW, dw)
        var h = c.height.coerceIn(minH, dh)
        if (ratio != null) {
            val fit = largest(ratio)
            w = min(w, fit.width)
            h = w / ratio
            if (h < minH) {
                h = minH
                w = h * ratio
            }
            if (w < minW) {
                w = minW
                h = w / ratio
            }
        }
        val x = c.x.coerceIn(0.0, max(0.0, dw - w))
        val y = c.y.coerceIn(0.0, max(0.0, dh - h))
        return c.copy(x = x, y = y, width = w, height = h)
    }

    /** The zoom of [c]: 1 when it is as large as allowed at its own ratio. */
    fun zoomOf(c: ImageCrop): Double = largest(c.width / c.height).width / c.width

    /** The most [c] can be zoomed at its ratio (limited by `maxZoom` and the minimum size). */
    fun maxZoomAt(c: ImageCrop): Double {
        val full = largest(c.width / c.height)
        return max(1.0, min(maxZoom, min(full.width / minW, full.height / minH)))
    }

    /** [c] at [zoom] about the image point ([ax], [ay]) (the crop's middle by default). */
    fun withZoom(c: ImageCrop, zoom: Double, ax: Double = c.x + c.width / 2.0, ay: Double = c.y + c.height / 2.0): ImageCrop {
        val z = zoom.coerceIn(1.0, maxZoomAt(c))
        val full = largest(c.width / c.height)
        val w = full.width / z
        val h = full.height / z
        val fx = if (c.width > 0) (ax - c.x) / c.width else 0.5
        val fy = if (c.height > 0) (ay - c.y) / c.height else 0.5
        return clamp(c.copy(x = ax - fx * w, y = ay - fy * h, width = w, height = h))
    }

    /** [c] moved by ([dx], [dy]) image pixels, kept inside the image. */
    fun move(c: ImageCrop, dx: Double, dy: Double): ImageCrop = c.with(state(null).resolve("crop", box(c), ResizeEdge.Move, dx, dy))

    /** [c] with [handle] pulled by ([dx], [dy]); [keepRatio] keeps the current ratio on a corner of a free crop. */
    fun resize(c: ImageCrop, handle: ResizeEdge, dx: Double, dy: Double, keepRatio: Boolean = false): ImageCrop =
        c.with(state(aspect).resolve("crop", box(c), handle, dx, dy, keepRatio))

    /** Turns the image a quarter ([dir] +1 clockwise, -1 counterclockwise) and the crop with it. */
    fun rotate(c: ImageCrop, dir: Int): ImageCrop {
        val moved = if (dir >= 0) {
            c.copy(x = dh - c.y - c.height, y = c.x, width = c.height, height = c.width)
        } else {
            c.copy(x = c.y, y = dw - c.x - c.width, width = c.height, height = c.width)
        }
        val turnedRotation = ((c.rotation + if (dir >= 0) 90 else 270) % 360)
        // A quarter turn exchanges what a horizontal and a vertical mirror do.
        return moved.copy(rotation = turnedRotation, flipX = c.flipY, flipY = c.flipX)
    }

    /** Mirrors the image and the crop with it. */
    fun flip(c: ImageCrop, direction: FlipDirection): ImageCrop = when (direction) {
        FlipDirection.Horizontal -> c.copy(x = dw - c.x - c.width, flipX = !c.flipX)
        FlipDirection.Vertical -> c.copy(y = dh - c.y - c.height, flipY = !c.flipY)
    }

    /** Refits [c] to [ratio] about its middle: keeps the width where the image allows, else the largest that fits. */
    fun refit(c: ImageCrop, ratio: Double): ImageCrop {
        val full = largest(ratio)
        val w = min(c.width, full.width)
        val h = w / ratio
        val cx = c.x + c.width / 2.0
        val cy = c.y + c.height / 2.0
        return clamp(c.copy(x = cx - w / 2.0, y = cy - h / 2.0, width = w, height = h))
    }

    /** Whether two crops are the same up to float noise. */
    fun same(a: ImageCrop, b: ImageCrop): Boolean =
        abs(a.x - b.x) < 1e-6 &&
            abs(a.y - b.y) < 1e-6 &&
            abs(a.width - b.width) < 1e-6 &&
            abs(a.height - b.height) < 1e-6 &&
            a.rotation == b.rotation &&
            a.flipX == b.flipX &&
        a.flipY == b.flipY
}
