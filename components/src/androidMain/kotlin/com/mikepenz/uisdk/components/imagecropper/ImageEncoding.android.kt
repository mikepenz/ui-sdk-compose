package com.mikepenz.uisdk.components.imagecropper

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.ByteArrayOutputStream

internal actual fun platformEncode(image: ImageBitmap, type: String, quality: Int): ByteArray? {
    val format = when (type) {
        "image/png" -> Bitmap.CompressFormat.PNG
        "image/jpeg" -> Bitmap.CompressFormat.JPEG
        "image/webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        else -> return null
    }
    val out = ByteArrayOutputStream()
    return if (image.asAndroidBitmap().compress(format, quality, out)) out.toByteArray() else null
}
