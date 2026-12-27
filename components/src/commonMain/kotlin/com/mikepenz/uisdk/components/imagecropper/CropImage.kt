package com.mikepenz.uisdk.components.imagecropper

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import kotlin.math.roundToInt

/**
 * The pixels of [crop] as a new image (ui-sdk `cropImage`): [image] turned by the crop's rotation, mirrored by its flips
 * and cut to its box. [width] and [height] scale the result: with one of them the other follows the ratio of the crop,
 * with none the result has the size of the crop. [ImageCropperShape.Circle] keeps the ellipse inside the box and leaves
 * the corners transparent. [encodeImage] turns the result into PNG, JPEG or WebP bytes.
 *
 * @param image the decoded image the crop was made on, at the [ImageSize] the cropper was given.
 */
public fun cropImage(
    image: ImageBitmap,
    crop: ImageCrop,
    width: Int? = null,
    height: Int? = null,
    shape: ImageCropperShape = ImageCropperShape.Rectangle,
): ImageBitmap {
    val outWidth = (width ?: height?.let { (it * crop.width / crop.height).roundToInt() } ?: crop.width.roundToInt()).coerceAtLeast(1)
    val outHeight = (height ?: width?.let { (it * crop.height / crop.width).roundToInt() } ?: crop.height.roundToInt()).coerceAtLeast(1)
    val turned = crop.rotation % 180 != 0
    val displayedWidth = if (turned) image.height else image.width
    val displayedHeight = if (turned) image.width else image.height
    val result = ImageBitmap(outWidth, outHeight)
    val canvas = Canvas(result)
    if (shape == ImageCropperShape.Circle) {
        canvas.clipPath(Path().apply { addOval(Rect(0f, 0f, outWidth.toFloat(), outHeight.toFloat())) })
    }
    canvas.scale((outWidth / crop.width).toFloat(), (outHeight / crop.height).toFloat())
    canvas.translate((displayedWidth / 2.0 - crop.x).toFloat(), (displayedHeight / 2.0 - crop.y).toFloat())
    // As ImageCropperImage shows it: turned first, then mirrored.
    canvas.scale(if (crop.flipX) -1f else 1f, if (crop.flipY) -1f else 1f)
    canvas.rotate(crop.rotation.toFloat())
    canvas.drawImage(image, Offset(-image.width / 2f, -image.height / 2f), Paint().apply { filterQuality = FilterQuality.Medium })
    return result
}

/** The bytes of an encoded image and their MIME [type]. */
public class EncodedImage(public val bytes: ByteArray, public val type: String)

/**
 * Encodes [image] as [type]: `image/png`, `image/jpeg` or `image/webp`. A type the platform can't write gives PNG, which
 * [EncodedImage.type] then says. [quality] (0 to 1) applies to JPEG and WebP. JPEG has no transparency, so a round crop
 * gets black corners.
 */
public fun encodeImage(image: ImageBitmap, type: String = "image/png", quality: Double = 0.92): EncodedImage {
    val percent = (quality.coerceIn(0.0, 1.0) * 100).roundToInt()
    val written = if (type == "image/png") null else platformEncode(image, type, percent)
    if (written != null) return EncodedImage(written, type)
    return EncodedImage(checkNotNull(platformEncode(image, "image/png", 100)) { "PNG encoding failed" }, "image/png")
}

/** `null` when [type] can't be written. */
internal expect fun platformEncode(image: ImageBitmap, type: String, quality: Int): ByteArray?
