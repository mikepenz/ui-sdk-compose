@file:OptIn(ExperimentalWasmJsInterop::class)

package com.mikepenz.uisdk.sample

import androidx.compose.runtime.Composable
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.platform.WebUnresolvedSymbolsRegistry
import kotlinx.coroutines.await
import kotlinx.coroutines.yield
import kotlin.js.Promise

/**
 * Font files served next to the demo (`src/wasmJsMain/resources`, licenses beside them), in the order Skia searches them
 * for a character the default font lacks: color emoji, Chinese characters and kana, Korean Hangul.
 */
private val FontFiles = listOf("Noto-COLRv1.ttf", "NotoSansSC-Regular.otf", "NanumGothic-Regular.ttf")

/**
 * The browser gives Compose no system fonts. Compose fetches missing glyphs from `fonts.gstatic.com` on demand, so where
 * that host is slow, blocked or offline, emoji and CJK text are boxes. This downloads [FontFiles] from the demo's own
 * server once the app is on screen and registers each as a fallback font. A file that fails to load is reported on the
 * console.
 */
@OptIn(InternalComposeApi::class) // To redraw text laid out before its font arrived, as Compose's own downloader does.
@Composable
internal fun LoadFallbackFonts() {
    val resolver = LocalFontFamilyResolver.current
    LaunchedEffect(resolver) {
        // All requests start at once; registration keeps the list's order.
        val downloads = FontFiles.map { it to fetchBuffer(it) }
        for ((file, download) in downloads) {
            try {
                val bytes = download.await<JsAny>().toByteArray()
                yield()
                resolver.preload(FontFamily(Font(file, bytes)))
            } catch (e: Throwable) {
                println("Font $file did not load: ${e.message}")
            }
        }
        // Once, after the last one: a text field that has redrawn for one notification can miss a second one.
        WebUnresolvedSymbolsRegistry.onNewFontInstalled()
    }
}

private fun fetchBuffer(url: String): Promise<JsAny> = js(
    """fetch(url).then(response => {
        if (!response.ok) throw new Error(url + ": HTTP " + response.status);
        return response.arrayBuffer();
    })""",
)

private fun dataView(buffer: JsAny): JsAny = js("new DataView(buffer)")

private fun byteLength(view: JsAny): Int = js("view.byteLength")

private fun int8At(view: JsAny, offset: Int): Byte = js("view.getInt8(offset)")

private fun int32At(view: JsAny, offset: Int): Int = js("view.getInt32(offset, true)")

/** Copies an `ArrayBuffer` into Kotlin memory, four bytes per call into JavaScript. */
private fun JsAny.toByteArray(): ByteArray {
    val view = dataView(this)
    val bytes = ByteArray(byteLength(view))
    val words = bytes.size / 4
    for (word in 0 until words) {
        val value = int32At(view, word * 4)
        for (i in 0 until 4) bytes[word * 4 + i] = (value shr (i * 8)).toByte()
    }
    for (i in words * 4 until bytes.size) bytes[i] = int8At(view, i)
    return bytes
}
