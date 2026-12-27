package com.mikepenz.uisdk.components.roving

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.mikepenz.uisdk.core.focus.NavEvent

/**
 * One registered item of a roving group. [token] is the identity used as roving key, [value] the component level value
 * (radio value, tab value...). Flags are snapshot state so tab-stop computations recompose.
 */
@Stable
internal class ItemEntry(val token: Any = Any()) {
    var value: Any? by mutableStateOf(null)

    /** Free-form metadata of the owning part (e.g. a status) readable by group-level rules. */
    var tag: Any? by mutableStateOf(null)
    var disabled: Boolean by mutableStateOf(false)
    var focusable: Boolean by mutableStateOf(true)
    var bounds: Rect? = null

    /** Fields keep keys that belong to their caret: return `true` to keep [event] away from the group. */
    var keepKey: ((NavEvent) -> Boolean)? = null

    /** Called after a keyboard move entered this item: `forward` is the move direction. */
    var entered: ((forward: Boolean) -> Unit)? = null

    /** Whether the owning link is the current page (navigation menu). */
    var current: Boolean = false

    /** Moves focus into the panel of a trigger (navigation menu). */
    var contentEnter: (() -> Unit)? = null

    /** Links of the panel owned by this trigger, in composition order (navigation menu). */
    val contentLinkList: MutableList<ItemEntry> = mutableListOf()

    /** Moves real focus into an item that hosts its own focus target (a text field); set by `rovingHostedItem`. */
    var focusSelf: (() -> Unit)? = null
}

/** Document order of the items of a group: registration order, corrected by layout position once all are placed. */
@Stable
internal class ItemRegistry(private val axis: () -> OrderAxis, private val rtl: () -> Boolean) {
    private val registered = mutableStateListOf<ItemEntry>()
    private var sorted: List<ItemEntry> by mutableStateOf(emptyList())

    /** Bumped whenever an item's layout bounds change; read it to observe positions. */
    var layoutVersion: Int by mutableIntStateOf(0)
        private set

    /** Items in document order (snapshot-aware). */
    // Lookups every item asks for, rebuilt with the order instead of searched per item.
    private val byToken = HashMap<Any, ItemEntry>()
    private val positions = HashMap<ItemEntry, Int>()

    fun positionOf(entry: ItemEntry): Int {
        val _ = ordered()
        return positions[entry] ?: -1
    }

    fun ordered(): List<ItemEntry> {
        val _ = registered.size
        return sorted
    }

    fun register(entry: ItemEntry) {
        if (entry !in registered) registered.add(entry)
        resort()
    }

    fun unregister(entry: ItemEntry) {
        registered.remove(entry)
        resort()
    }

    fun placed(entry: ItemEntry, bounds: Rect) {
        if (entry.bounds == bounds) return
        entry.bounds = bounds
        layoutVersion++
        resort()
    }

    fun entryOf(token: Any): ItemEntry? {
        // The read is what tells an observer that the order, and with it this answer, changed.
        val _ = sorted
        return byToken[token]
    }

    fun tokenOfValue(value: Any?): Any? = if (value == null) null else sorted.firstOrNull { it.value == value }?.token

    private fun resort() {
        val list = registered.toList()
        val all = list.all { it.bounds != null }
        val next = if (!all || list.size < 2) {
            list
        } else {
            val r = rtl()
            when (axis()) {
                OrderAxis.Horizontal -> list.sortedWith(
                    compareBy<ItemEntry> { val b = it.bounds!!; if (r) -b.left else b.left }.thenBy { it.bounds!!.top },
                )
                OrderAxis.Vertical -> list.sortedWith(compareBy<ItemEntry> { it.bounds!!.top }.thenBy { it.bounds!!.left })
                OrderAxis.Rows -> list.sortedWith(
                    compareBy<ItemEntry> { it.bounds!!.top }.thenBy { val b = it.bounds!!; if (r) -b.left else b.left },
                )
            }
        }
        if (next.size != sorted.size || next.indices.any { next[it] !== sorted[it] }) {
            byToken.clear()
            positions.clear()
            next.forEachIndexed { i, entry ->
                byToken[entry.token] = entry
                positions[entry] = i
            }
            sorted = next
        }
    }
}

/** Where [entry] is among the items of [registry], as `uiRole` takes it: its index, `null` until registered, and the count. */
@Composable
internal fun rememberPosition(registry: ItemRegistry, entry: ItemEntry): Pair<Int?, Int> {
    val index by remember(registry, entry) { derivedStateOf { registry.positionOf(entry) } }
    val count by remember(registry) { derivedStateOf { registry.ordered().size } }
    return index.takeIf { it >= 0 } to count
}

/** The axis along which items are laid out, used to restore document order from layout positions. */
internal enum class OrderAxis { Horizontal, Vertical, Rows }
