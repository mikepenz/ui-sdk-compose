package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.UnplacedAwareModifierNode
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * The single tab stop of a group: [stop] is the key holding it, and [candidates] puts those of the keys on screen that
 * may take focus in the group's order, for a stand-in while the stop is not among them (see [FocusTargets.standIn]).
 */
internal class SingleStop<K : Any>(
    val stop: () -> K?,
    val candidates: (placed: Set<K>) -> List<K>,
    val disabled: (K) -> Boolean = { false },
    val preferred: () -> K? = { null },
)

/**
 * Bookkeeping shared by the focus bindings: one [FocusRequester] per key, which keys are currently composed (a lazy
 * list drops items that scroll away) and which of them are placed, and which key holds focus.
 *
 * [request] never throws: it optionally reveals the key first (scroll it into composition), then retries across
 * frames until the item exists, may take focus (its `canFocus` flipped after the recomposition that follows a state
 * change) and reports focus. A newer request replaces an older one.
 */
internal class FocusTargets<K : Any>(
    private val scope: CoroutineScope,
    private val reveal: () -> (suspend (K) -> Unit)?,
) {
    private val requesters = HashMap<K, FocusRequester>()
    private val mounted = HashMap<K, Int>()
    private val placed = HashMap<K, MutableList<PlacedNode<K>>>()
    private var job: Job? = null

    /** Set by the bindings that have a single tab stop. */
    var singleStop: SingleStop<K>? = null

    /** How focus came into the group (see [trackEntry]); `null` while it is outside, or when no container tells. */
    var enteredBy: FocusDirection? = null

    /** The key whose item holds focus now (snapshot state), or `null`. */
    var focusedKey: K? by mutableStateOf(null)

    /**
     * The key a [request] is working on (snapshot state). Its item may take focus even though it is not the tab stop,
     * so a request can reach items that are only reachable with arrow keys.
     */
    var pendingKey: K? by mutableStateOf(null)

    fun requesterFor(key: K): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    fun attach(key: K) {
        mounted[key] = (mounted[key] ?: 0) + 1
    }

    fun detach(key: K) {
        val left = (mounted[key] ?: 1) - 1
        if (left <= 0) mounted.remove(key) else mounted[key] = left
        if (focusedKey == key && left <= 0) focusedKey = null
    }

    fun isMounted(key: K): Boolean = key in mounted

    /** The keys whose items are composed right now. */
    fun mountedKeys(): Set<K> = mounted.keys

    fun placed(node: PlacedNode<K>, key: K) {
        placed.getOrPut(key) { ArrayList(1) }.add(node)
    }

    fun unplaced(node: PlacedNode<K>, key: K) {
        val nodes = placed[key] ?: return
        nodes.remove(node)
        if (nodes.isEmpty()) placed.remove(key)
    }

    /**
     * The key that may take focus in place of the tab stop, or `null`. While the item holding the stop is not on screen
     * (a lazy list scrolled it away) no item could take focus, and Tab would pass the group by; so one that is on
     * screen may, as long as none holds focus: the preferred one, else the first in order, taking a fully visible one
     * over one that would have to scroll. Asked by `canFocus`, so it is current at the moment focus is searched.
     */
    fun standIn(): K? {
        val group = singleStop ?: return null
        if (focusedKey != null || placed.isEmpty()) return null
        if (pendingKey?.let { it in placed } == true) return null
        val stop = group.stop() ?: return null
        if (stop in placed) return null
        val candidates = group.candidates(placed.keys)
        val preferred = group.preferred()
        if (preferred != null && preferred in candidates && visibility(preferred) == Visibility.Full) return preferred
        val enabled = candidates.filterNot(group.disabled)
        return enabled.firstOrNull { visibility(it) == Visibility.Full }
            ?: enabled.firstOrNull { visibility(it) == Visibility.Partial }
            ?: enabled.firstOrNull()
            ?: candidates.firstOrNull()
    }

    private fun visibility(key: K): Visibility = placed[key]?.maxOfOrNull { it.visibility() } ?: Visibility.Hidden

    /**
     * The stand-in [from] took focus: if the group can reveal its stop and the keyboard brought focus here, reveals and
     * focuses the stop and returns `true`. [takeOver] runs if the stop does not show up, leaving focus on [from]. A
     * request for focus (not a traversal) means [from] itself, so nothing scrolls then.
     */
    fun bringStopBack(from: K, takeOver: () -> Unit): Boolean {
        if (enteredBy == FocusDirection.Enter || reveal() == null) return false
        val stop = singleStop?.stop() ?: return false
        request(stop, from, takeOver)
        return true
    }

    /**
     * Focuses [key], revealing it first if it is not composed. With [from] (a stand-in for [key]) it is also revealed
     * when composed but not placed, the request is dropped once focus has left [from], and [takeOver] runs if it fails.
     */
    fun request(key: K, from: K? = null, takeOver: (() -> Unit)? = null) {
        job?.cancel()
        pendingKey = key
        job = scope.launch {
            try {
                if (key !in mounted || (from != null && key !in placed)) show(key)
                repeat(MAX_FRAMES) {
                    withFrameNanos { }
                    if (focusedKey == key) return@launch
                    if (from != null && focusedKey != from) return@launch
                    if (key in mounted && (from == null || key in placed) && tryFocus(key)) return@launch
                }
                if (from != null && focusedKey == from) takeOver?.invoke()
            } finally {
                if (pendingKey == key) pendingKey = null
            }
        }
    }

    private suspend fun show(key: K) {
        try {
            reveal()?.invoke(key)
        } catch (_: CancellationException) {
            // Another scroll took over (a finger, say): that ends the reveal, not the focus request.
            currentCoroutineContext().ensureActive()
        }
    }

    private fun tryFocus(key: K): Boolean = try {
        requesterFor(key).requestFocus()
        focusedKey == key
    } catch (_: IllegalStateException) {
        false
    }

    private companion object {
        const val MAX_FRAMES = 12
    }
}

/**
 * Holds the latest value of a parameter that is **not** snapshot state.
 *
 * `rememberUpdatedState` writes snapshot state on every composition, and a lambda that captures a freshly allocated
 * collection is a new instance every time (lambdas compare by identity). When the same composition also reads that
 * state (an item asking `isDisabled`, `tabStop`), the write invalidates the reader and the composition runs again,
 * forever. A [LatestRef] is updated in place (no invalidation) so callers need not memoize their lambdas; the
 * bindings tell the composition about real changes themselves (see `refresh` of the handles).
 */
internal class LatestRef<T>(var value: T)

/** Remembers a [LatestRef] holding [value] as of this composition (updated immediately, so later reads see it). */
@Composable
internal fun <T> rememberLatestRef(value: T): LatestRef<T> {
    val ref = remember { LatestRef(value) }
    ref.value = value
    return ref
}

/** How much of a placed item shows. In order of preference for a stand-in. */
internal enum class Visibility { Hidden, Partial, Full }

/** Tells [targets] while the item of [key] is placed: a lazy list composes items it does not (yet) place. */
internal class PlacedNode<K : Any>(private var targets: FocusTargets<K>, private var key: K) :
    Modifier.Node(),
    LayoutAwareModifierNode,
    UnplacedAwareModifierNode {
    private var isPlaced = false

    override fun onPlaced(coordinates: LayoutCoordinates) {
        if (isPlaced) return
        isPlaced = true
        targets.placed(this, key)
    }

    override fun onUnplaced(): Unit = forget()

    override fun onReset(): Unit = forget()

    override fun onDetach(): Unit = forget()

    fun update(targets: FocusTargets<K>, key: K) {
        if (this.targets === targets && this.key == key) return
        val was = isPlaced
        forget()
        this.targets = targets
        this.key = key
        if (was) {
            isPlaced = true
            targets.placed(this, key)
        }
    }

    fun visibility(): Visibility {
        if (!isAttached) return Visibility.Hidden
        val coordinates = requireLayoutCoordinates()
        val shown = coordinates.boundsInRoot()
        return when {
            shown.isEmpty -> Visibility.Hidden
            shown.width > coordinates.size.width - 1 && shown.height > coordinates.size.height - 1 -> Visibility.Full
            else -> Visibility.Partial
        }
    }

    private fun forget() {
        if (!isPlaced) return
        isPlaced = false
        targets.unplaced(this, key)
    }
}

private data class PlacedElement<K : Any>(val targets: FocusTargets<K>, val key: K) : ModifierNodeElement<PlacedNode<K>>() {
    override fun create(): PlacedNode<K> = PlacedNode(targets, key)

    override fun update(node: PlacedNode<K>): Unit = node.update(targets, key)

    override fun InspectorInfo.inspectableProperties() {
        name = "focusPlaced"
    }
}

/**
 * For the container of a group, before its focus group: records how focus comes in, so that only keyboard traversal
 * brings a tab stop that is off screen back (see [FocusTargets.bringStopBack]).
 */
internal fun <K : Any> Modifier.trackEntry(targets: FocusTargets<K>): Modifier =
    onFocusChanged { if (!it.hasFocus) targets.enteredBy = null }
        .focusProperties { onEnter = { targets.enteredBy = requestedFocusDirection } }

/**
 * The shared item modifier of the focus bindings: registers the item, gives it a [FocusRequester] and makes it
 * focusable only while it is the group's tab stop, the target of a pending request or holds focus (`canFocus`), or
 * stands in for a stop that is off screen ([FocusTargets.standIn]), so Tab visits the group once. [onFocused] runs when
 * focus enters the item (`own`: the item itself, not something nested in it), but not for a stand-in that only passes
 * focus on to the stop; [onPress] on a pointer press (before the click), to hand the stop to the pressed item.
 */
@Composable
internal fun <K : Any> Modifier.focusTargetItem(
    targets: FocusTargets<K>,
    key: K,
    tabStop: Boolean,
    disabled: Boolean,
    onFocused: (own: Boolean) -> Unit,
    onPress: () -> Unit,
): Modifier {
    DisposableEffect(targets, key) {
        targets.attach(key)
        onDispose { targets.detach(key) }
    }
    val focusedNow by rememberUpdatedState(onFocused)
    val pressNow by rememberUpdatedState(onPress)
    return this
        .then(PlacedElement(targets, key))
        .focusRequester(targets.requesterFor(key))
        // Focus is asked here, live, not while composing: it moving must not recompose the items.
        .focusProperties { canFocus = tabStop || targets.pendingKey == key || targets.focusedKey == key || targets.standIn() == key }
        .onFocusChanged {
            if (it.hasFocus) {
                val standingIn = it.isFocused && targets.pendingKey != key && targets.standIn() == key
                targets.focusedKey = key
                if (!standingIn || !targets.bringStopBack(key) { focusedNow(true) }) focusedNow(it.isFocused)
            } else if (targets.focusedKey == key) {
                targets.focusedKey = null
            }
        }
        .focusable()
        .semantics { if (disabled) disabled() }
        .pointerInput(targets, key) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pressNow()
            }
        }
}
