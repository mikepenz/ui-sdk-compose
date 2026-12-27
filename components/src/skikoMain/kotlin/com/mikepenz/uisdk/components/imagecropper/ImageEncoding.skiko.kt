package com.mikepenz.uisdk.components.imagecropper

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

internal actual fun platformEncode(image: ImageBitmap, type: String, quality: Int): ByteArray? {
    val format = when (type) {
        "image/png" -> EncodedImageFormat.PNG
        "image/jpeg" -> EncodedImageFormat.JPEG
        "image/webp" -> EncodedImageFormat.WEBP
        else -> return null
    }
    return Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(format, quality)?.bytes
}
