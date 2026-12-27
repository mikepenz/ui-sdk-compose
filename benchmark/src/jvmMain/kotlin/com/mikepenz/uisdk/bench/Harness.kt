@file:OptIn(InternalComposeUiApi::class, InternalComposeTracingApi::class, ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import javax.swing.JPanel

/** Root measure and draw-record time of the main tree (popup windows are not under it). */
object Phases {
    var layout = 0L
    var draw = 0L
    var root: LayoutCoordinates? = null

    val modifier: Modifier = Modifier
        .layout { measurable, constraints ->
            val t = System.nanoTime()
            val p = measurable.measure(constraints)
            layout(p.width, p.height) { p.place(0, 0) }.also { layout += System.nanoTime() - t }
        }
        .onPlaced { root = it }
        .drawWithContent {
            val t = System.nanoTime()
            drawContent()
            draw += System.nanoTime() - t
        }
}

/** Composable function bodies that ran (skipped calls emit no trace event). */
object Counter : CompositionTracer {
    var on = false
    val calls = HashMap<String, Int>()

    override fun isTraceInProgress(): Boolean = on

    override fun traceEventStart(key: Int, dirty1: Int, dirty2: Int, info: String) {
        calls.merge(info.substringBefore(" ("), 1, Int::plus)
    }

    override fun traceEventEnd() = Unit

    init {
        Composer.setTracer(this)
    }
}

/** A headless 800x800 scene driven frame by frame on the calling thread. */
class Scene : AutoCloseable {
    private val scene = ImageComposeScene(800, 800, Density(1f))
    private var time = 0L
    private val source = JPanel()
    var frames = 0

    fun setContent(content: @Composable () -> Unit) {
        scene.setContent { Box(Phases.modifier.fillMaxSize()) { content() } }
        settle()
    }

    private fun frame() {
        time += 16_000_000
        scene.render(time).close()
        frames++
    }

    fun settle() {
        Snapshot.sendApplyNotifications()
        var n = 0
        do {
            frame()
            Snapshot.sendApplyNotifications()
        } while (scene.hasInvalidations() && ++n < 20)
    }

    fun click(x: Int, y: Int) {
        val at = Offset(x.toFloat(), y.toFloat())
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at)
        settle()
        scene.sendPointerEvent(PointerEventType.Release, at)
        settle()
    }

    fun key(key: Key) {
        scene.sendKeyEvent(KeyEvent(key = key, type = KeyEventType.KeyDown))
        settle()
        scene.sendKeyEvent(KeyEvent(key = key, type = KeyEventType.KeyUp))
        settle()
    }

    /** A desktop text field takes typed text only from an AWT `KEY_TYPED` event. */
    fun type(char: Char) {
        val awt = java.awt.event.KeyEvent(source, java.awt.event.KeyEvent.KEY_TYPED, 0, 0, java.awt.event.KeyEvent.VK_UNDEFINED, char)
        // Compose keeps the constructor of its desktop key event to itself.
        val make = Class.forName("androidx.compose.ui.input.key.InternalKeyEvent").declaredConstructors.minBy { it.parameterCount }
        make.trySetAccessible()
        val arguments = listOf<Any?>(Key.Unknown.keyCode, 0, char.code, 0, awt, null).take(make.parameterCount)
        scene.sendKeyEvent(KeyEvent(nativeKeyEvent = make.newInstance(*arguments.toTypedArray())))
        settle()
    }

    override fun close() = scene.close()
}

/** LayoutNodes and modifier nodes of the main tree, by reflection. */
fun nodeCounts(): Pair<Int, Int> {
    fun Any.call(prefix: String): Any? {
        val m = javaClass.methods.firstOrNull { (it.name == prefix || it.name.startsWith("$prefix$")) && it.parameterCount == 0 }
            ?: error("no $prefix on $javaClass")
        m.trySetAccessible()
        return m.invoke(this)
    }
    var layouts = 0
    var modifiers = 0
    fun walk(node: Any) {
        layouts++
        var m: Any? = node.call("getNodes")!!.call("getHead")
        while (m != null) {
            modifiers++
            m = m.call("getChild")
        }
        (node.call("getChildren") as List<*>).forEach { walk(it!!) }
    }
    walk(Phases.root!!.call("getLayoutNode")!!)
    return layouts to modifiers
}
