package com.mikepenz.uisdk.components.controlsupport

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

/**
 * Roving focus for a group of items: exactly one item is a tab stop, arrow keys move focus (and the tab stop), Home/End
 * jump. Disabled items are skipped. Items are ordered by composition order.
 */
@Stable
internal class RovingGroup(
    private val orientation: Orientation?,
    private val loop: Boolean,
) {
    private class Entry(val key: Any, val requester: FocusRequester, var enabled: Boolean)

    private val entries = mutableStateListOf<Entry>()
    private var stop: Any? by mutableStateOf(null)
    private var request: Any? by mutableStateOf(null)

    /** The item that is the tab stop until focus moved (e.g. the selected one); `null` means the first enabled item. */
    var preferred: Any? by mutableStateOf(null)

    private fun enabledEntries(): List<Entry> = entries.filter { it.enabled }

    /** The key currently holding the tab stop (the first enabled item when none was focused yet). */
    fun tabStopKey(): Any? {
        val enabled = enabledEntries()
        return stop?.takeIf { s -> enabled.any { it.key == s } }
            ?: preferred?.takeIf { p -> enabled.any { it.key == p } }
            ?: enabled.firstOrNull()?.key
    }

    fun register(key: Any, requester: FocusRequester, enabled: Boolean): () -> Unit {
        val entry = Entry(key, requester, enabled)
        entries.add(entry)
        return { entries.remove(entry) }
    }

    fun setEnabled(key: Any, enabled: Boolean) {
        entries.firstOrNull { it.key == key }?.enabled = enabled
    }

    fun focused(key: Any) {
        stop = key
    }

    /** Moves the tab stop to [key] without moving focus. */
    fun setTabStop(key: Any?) {
        stop = key
    }

    /** Makes [key] the tab stop and focuses it on the next composition. */
    fun focus(key: Any) {
        stop = key
        request = key
    }

    fun pendingFocus(): Any? = request

    fun clearRequest(key: Any) {
        if (request == key) request = null
    }

    fun requesterOf(key: Any): FocusRequester? = entries.firstOrNull { it.key == key }?.requester

    fun move(from: Any, delta: Int): Boolean {
        val enabled = enabledEntries()
        if (enabled.isEmpty()) return false
        val index = enabled.indexOfFirst { it.key == from }.let { if (it < 0) 0 else it }
        var next = index + delta
        if (next !in enabled.indices) {
            if (!loop) return true
            next = (next + enabled.size) % enabled.size
        }
        focus(enabled[next].key)
        return true
    }

    fun jump(end: Boolean): Boolean {
        val enabled = enabledEntries()
        if (enabled.isEmpty()) return false
        focus((if (end) enabled.last() else enabled.first()).key)
        return true
    }

    /** Index of [key] among the enabled items, `-1` when absent. */
    fun indexOf(key: Any): Int = enabledEntries().indexOfFirst { it.key == key }

    /** Delta for an arrow key, or `null` when the key does not move focus in this group. */
    fun deltaFor(key: Key, rtl: Boolean): Int? = when (orientation) {
        Orientation.Horizontal -> when (key) {
            Key.DirectionRight -> if (rtl) -1 else 1
            Key.DirectionLeft -> if (rtl) 1 else -1
            else -> null
        }
        Orientation.Vertical -> when (key) {
            Key.DirectionDown -> 1
            Key.DirectionUp -> -1
            else -> null
        }
        null -> when (key) {
            Key.DirectionRight -> if (rtl) -1 else 1
            Key.DirectionLeft -> if (rtl) 1 else -1
            Key.DirectionDown -> 1
            Key.DirectionUp -> -1
            else -> null
        }
    }
}

@Composable
internal fun rememberRovingGroup(orientation: Orientation?, loop: Boolean): RovingGroup =
    remember(orientation, loop) { RovingGroup(orientation, loop) }

/** Makes the element an item of [group] identified by [key]: single tab stop, arrow/Home/End navigation. */
@Composable
internal fun Modifier.rovingItem(group: RovingGroup, key: Any, enabled: Boolean): Modifier {
    val requester = remember { FocusRequester() }
    DisposableEffect(group, key) {
        val dispose = group.register(key, requester, enabled)
        onDispose(dispose)
    }
    SideEffectEnabled(group, key, enabled)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val requested = group.pendingFocus() == key
    LaunchedEffect(requested) {
        if (requested) {
            try {
                requester.requestFocus()
            } catch (_: IllegalStateException) {
                // Not attached yet.
            }
            group.clearRequest(key)
        }
    }
    val tabStop = group.tabStopKey() == key
    return this
        .focusRequester(requester)
        .focusProperties { canFocus = tabStop || group.pendingFocus() == key }
        .onFocusChanged { if (it.isFocused) group.focused(key) }
        .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) {
                return@onPreviewKeyEvent false
            }
            val delta = group.deltaFor(event.key, rtl)
            when {
                delta != null -> group.move(key, delta)
                event.key == Key.MoveHome -> group.jump(end = false)
                event.key == Key.MoveEnd -> group.jump(end = true)
                else -> false
            }
        }
}

@Composable
private fun SideEffectEnabled(group: RovingGroup, key: Any, enabled: Boolean) {
    androidx.compose.runtime.SideEffect { group.setEnabled(key, enabled) }
}
