package com.mikepenz.uisdk.agent

import androidx.compose.ui.geometry.Rect
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.UIKit.UIApplication
import platform.UIKit.UIView
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.accessibilityElements
import platform.UIKit.accessibilityFrame
import platform.UIKit.accessibilityLabel
import platform.darwin.NSObject

/** Compose syncs its accessibility tree at most this long after a change. */
private const val ACCESSIBILITY_SYNC_MILLIS = 160L

/** Guards against a container that lists itself. */
private const val MAX_DEPTH = 64

/**
 * No public way to the semantics tree here: what ui-sdk parts and `agent*` modifiers reported, named by the UIKit
 * accessibility tree Compose builds when it is read.
 */
internal actual fun platformUiSource(registry: AgentRegistry): UiSource {
    val known = KnownNames()
    return MainThreadSource(ACCESSIBILITY_SYNC_MILLIS) { registry.roots().namedBy(accessibilityTexts(), known) }
}

private fun accessibilityTexts(): List<PlatformText> {
    val out = mutableListOf<PlatformText>()
    fun view(view: UIView) {
        // The view that holds the elements is also the one Compose measures from.
        view.accessibilityElements()?.forEach { if (it is NSObject && it !is UIView) collect(it, view, out, 0) }
        view.subviews.forEach { if (it is UIView) view(it) }
    }
    UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { it.windows.filterIsInstance<UIWindow>() }
        .forEach(::view)
    return out
}

@OptIn(ExperimentalForeignApi::class)
private fun collect(element: NSObject, host: UIView, out: MutableList<PlatformText>, depth: Int) {
    val children = element.accessibilityElements()
    val label = element.accessibilityLabel()
    if (!label.isNullOrBlank()) {
        val scale = host.window?.screen?.scale ?: 1.0
        val (left, top) = host.convertRect(host.bounds, toView = null).useContents { origin.x to origin.y }
        element.accessibilityFrame().useContents {
            val x = ((origin.x - left) * scale).toFloat()
            val y = ((origin.y - top) * scale).toFloat()
            out.add(PlatformText(Rect(x, y, x + (size.width * scale).toFloat(), y + (size.height * scale).toFloat()), label))
        }
    }
    if (depth < MAX_DEPTH) children?.forEach { if (it is NSObject) collect(it, host, out, depth + 1) }
}
