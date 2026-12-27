package com.mikepenz.uisdk.compose.focus

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.mikepenz.uisdk.compose.layer.LocalLayerHost
import com.mikepenz.uisdk.compose.popup.LocalPopupParent
import kotlinx.coroutines.flow.collectLatest

/** The item that left with focus. */
public data class LostFocus<K : Any>(
    /** Its key. */
    val key: K,
    /** The position it had. */
    val index: Int,
)

internal class RecoveryEntry(var index: Int, var enabled: Boolean) {
    val requester = FocusRequester()
    var hasFocus = false
}

/**
 * Keeps a keyboard user's place when the item they are on goes away or moves (ui-sdk `createFocusRecovery` and
 * `keepFocus`). Mark the items with [focusRecoveryItem].
 *
 * When a focused item is removed or disabled, focus goes where the fallback says, by default to the item that took its
 * place. An item that renders again under the same key, say in another list, takes focus back by itself. Focus that moved
 * elsewhere on purpose stays there.
 */
@Stable
public class FocusRecovery<K : Any> internal constructor() {
    private val items = LinkedHashMap<K, RecoveryEntry>()
    internal var version by mutableIntStateOf(0)
        private set

    private var holder: K? = null
    private var held: RecoveryEntry? = null
    private var holderIndex = 0
    private var wanted: K? = null

    internal var fallback: ((LostFocus<K>) -> K?)? = null
    internal var paused: () -> Boolean = { false }

    /** The keys of the composed items, in their order. */
    public val keys: List<K> get() = items.entries.sortedBy { it.value.index }.map { it.key }

    /**
     * Moves focus to the item [key] once the change under way is on screen (ui-sdk `keepFocus`); it may not be composed
     * yet. Does nothing unless focus is on one of the items now, or left with a removed one.
     */
    public fun keepFocus(key: K) {
        if (holder == null) return
        wanted = key
        version++
    }

    internal fun attach(key: K, entry: RecoveryEntry) {
        items[key] = entry
        version++
    }

    internal fun detach(key: K, entry: RecoveryEntry) {
        if (items[key] === entry) items.remove(key)
        version++
    }

    internal fun focusChanged(key: K, entry: RecoveryEntry, hasFocus: Boolean) {
        if (entry.hasFocus == hasFocus) return
        entry.hasFocus = hasFocus
        if (hasFocus) {
            holder = key
            held = entry
            holderIndex = entry.index
        }
        version++
    }

    internal fun changed() {
        version++
    }

    /** Runs once the composition has had time to settle after a change. */
    internal fun settle() {
        val key = holder ?: return
        val current = items[key]
        val target = wanted
        wanted = null
        if (target != null) {
            focus(target)
            return
        }
        // Another item of the group took focus: the holder is up to date already.
        if (items.values.any { it.hasFocus }) return
        val gone = current == null || !current.enabled
        when {
            !gone && current === held -> holder = null // Still there: focus was moved away on purpose.
            paused() -> holder = null
            !gone -> focus(key) // Rendered again elsewhere.
            else -> {
                holder = null
                val lost = LostFocus(key, holderIndex)
                val next = fallback?.let { it(lost) } ?: if (fallback == null) neighbor(lost.index) else null
                next?.let(::focus)
            }
        }
    }

    private fun neighbor(index: Int): K? {
        val enabled = items.entries.filter { it.value.enabled }.sortedBy { it.value.index }
        return (enabled.firstOrNull { it.value.index >= index } ?: enabled.lastOrNull())?.key
    }

    private fun focus(key: K) {
        items[key]?.requester?.requestFocus()
    }
}

/**
 * Creates a [FocusRecovery]. [fallback] picks the key that takes focus when a focused item left (return `null` to let it
 * go, for instance after focusing something else yourself). Without one, the item now at the lost position takes it,
 * else the last.
 */
@Composable
public fun <K : Any> rememberFocusRecovery(fallback: ((LostFocus<K>) -> K?)? = null): FocusRecovery<K> {
    val latest by rememberUpdatedState(fallback)
    val recovery = remember { FocusRecovery<K>() }
    recovery.fallback = if (fallback == null) null else { lost -> latest?.invoke(lost) }
    val host = LocalLayerHost.current
    val inPopup = LocalPopupParent.current != null
    // A dialog that opened over the page keeps the focus it took.
    recovery.paused = { !inPopup && host?.modalOpen == true }
    LaunchedEffect(recovery) {
        snapshotFlow { recovery.version }.collectLatest {
            repeat(2) { withFrameNanos { } }
            recovery.settle()
        }
    }
    return recovery
}

/**
 * Makes this element (or what is focusable inside it) the item [key] at [index] of [recovery]. Put it before the focus
 * modifiers; pass `enabled = false` when the item cannot hold focus. Items must not be nested.
 */
public fun <K : Any> Modifier.focusRecoveryItem(recovery: FocusRecovery<K>, key: K, index: Int, disabled: Boolean = false): Modifier =
    composed {
        val entry = remember(recovery, key) { RecoveryEntry(index, !disabled) }
        SideEffect {
            val disabledNow = entry.enabled && disabled
            entry.index = index
            entry.enabled = !disabled
            if (disabledNow) recovery.changed()
        }
        DisposableEffect(recovery, entry) {
            recovery.attach(key, entry)
            onDispose { recovery.detach(key, entry) }
        }
        Modifier
            .focusRequester(entry.requester)
            .onFocusChanged { recovery.focusChanged(key, entry, it.hasFocus) }
    }
