package com.mikepenz.uisdk.compose.motion

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import com.mikepenz.uisdk.compose.move.Observable
import com.mikepenz.uisdk.compose.semantics.hideSubtreeFromAccessibility
import com.mikepenz.uisdk.core.motion.EnterExitPhase
import com.mikepenz.uisdk.core.motion.PanelHidden
import com.mikepenz.uisdk.core.motion.PanelOpening
import com.mikepenz.uisdk.core.motion.PanelSize
import com.mikepenz.uisdk.core.motion.PanelState
import com.mikepenz.uisdk.core.motion.createEnterExit
import com.mikepenz.uisdk.core.motion.createPanel
import kotlinx.coroutines.delay
import kotlin.time.Duration

/** Semantics key set on a panel that is animating out (`inert`): its content can't take focus and is hidden from screen readers. */
public val PanelInertKey: SemanticsPropertyKey<Boolean> = SemanticsPropertyKey("UiSdkPanelInert")

/** Writes [PanelInertKey]. */
public var SemanticsPropertyReceiver.panelInert: Boolean by PanelInertKey

/**
 * The Compose side of ui-sdk `bindPanel` for any number of keyed panels (accordion items, a collapsible, a disclosure):
 * which are open, which are still animating out, and the style flags a design layer reads to animate. Nothing here
 * animates or has a duration; the flags are state:
 *
 * - [startingStyle] is true for the first frame of an animated opening (`data-starting-style`), cleared by [panelPresence].
 * - [endingStyle] / [inert] stay true after a close until the design layer calls [exited] when its exit animation ended
 *   (so the content can stay mounted: [isPresent]); [opened] reports the end of an opening.
 * - Without animation ([animate] false in [rememberPanel]) opening and closing are instant and [settled] fires at once.
 */
@Stable
public class PanelHandle<K : Any> internal constructor(private val animate: Boolean) {
    internal lateinit var core: PanelState<K>
    private val obs = Observable()

    internal fun touch() = obs.touch()

    private fun <T> track(block: () -> T): T = obs.track(block)

    private fun <T> observe(block: () -> T): T = obs.observe(block)

    private val mode: PanelOpening get() = if (animate) PanelOpening.Animate else PanelOpening.Instant

    /** Keys of the open panels in opening order. Observable. */
    public val open: List<K> get() = observe { core.open }

    /** Keys of closed panels still animating out. Observable. */
    public val exiting: List<K> get() = observe { core.exiting }

    /** Whether [key] is open. Observable. */
    public fun isOpen(key: K): Boolean = observe { core.isOpen(key) }

    /** Whether the content of [key] must stay mounted: open or still animating out. Observable. */
    public fun isPresent(key: K): Boolean = observe { core.isPresent(key) }

    /** `data-starting-style`: the first frame of an animated opening. Observable. */
    public fun startingStyle(key: K): Boolean = observe { core.startingStyle(key) }

    /** `data-ending-style`: animating out. Observable. */
    public fun endingStyle(key: K): Boolean = observe { core.endingStyle(key) }

    /** Whether [key] is inert (animating out). Observable. */
    public fun inert(key: K): Boolean = observe { core.inert(key) }

    /** The `hidden` attribute [key] needs; a panel that is exiting counts as shown. Observable. */
    public fun hidden(key: K, findable: Boolean = false): PanelHidden = observe { core.hidden(key, findable) }

    /** The size variable of [key]: `Zero` closed or starting, the [measured] length while an animated opening runs, else `Auto`. Observable. */
    public fun size(key: K, measured: Double? = null): PanelSize = observe { core.size(key, measured) }

    /** Opens [key] (animated or instant per [rememberPanel]); with exclusive panels the others close. Returns whether anything changed. */
    public fun open(key: K): Boolean = track { core.open(key, mode) }

    /** Closes [key]. Returns whether it was open. */
    public fun close(key: K): Boolean = track { core.close(key, mode) }

    /** A trigger was pressed: opens a closed panel, closes an open one. */
    public fun toggle(key: K): Boolean = if (isOpen(key)) close(key) else open(key)

    /** "Open all": opens every key instantly. */
    public fun openAll(keys: Collection<K>) {
        track { core.openAll(keys) }
    }

    /** Find in page matched text in closed panel [key]: opens it instantly. */
    public fun reveal(key: K): Boolean = track { core.reveal(key) }

    /** The opening transition of [key] finished. */
    public fun opened(key: K) {
        track { core.opened(key) }
    }

    /** The exit transition of [key] finished: it leaves [exiting] and may unmount. */
    public fun exited(key: K) {
        track { core.exited(key) }
    }

    /** Whether focus should move to the trigger because [key] just closed with focus inside it. */
    public fun focusTriggerOnClose(key: K, focusInside: Boolean): Boolean = core.focusTriggerOnClose(key, focusInside)

    internal fun frame() {
        track { core.frame() }
    }
}

/**
 * Creates the panel behavior (ui-sdk `bindPanel`). [initialOpen] panels are open on first paint without animation;
 * [exclusive] keeps at most one open; [onSettled] runs with `(key, open)` once an opening or closing finished (at once
 * when [animate] is false). Set [animate] when your design animates and report `opened`/`exited` yourself.
 */
@Composable
public fun <K : Any> rememberPanel(
    initialOpen: Collection<K> = emptyList(),
    exclusive: Boolean = false,
    animate: Boolean = false,
    onSettled: (K, Boolean) -> Unit = { _, _ -> },
): PanelHandle<K> {
    val latestSettled by rememberUpdatedState(onSettled)
    return remember(exclusive, animate) {
        val handle = PanelHandle<K>(animate)
        handle.core = createPanel(initialOpen, exclusive) { key, open ->
            latestSettled(key, open)
            handle.touch()
        }
        handle
    }
}

/**
 * Applies the panel's presence to this element: clears the starting-style flag after the first frame of an animated
 * opening, and while [key] is inert (animating out) blocks focus inside and hides it and everything in it from screen
 * readers ([PanelInertKey]). Put it on the panel's content container, after modifiers that add semantics (a test tag):
 * while inert, Android, iOS and web drop the semantics of later modifiers and of the content from the merged tree, so a
 * test there looks in the unmerged one (`useUnmergedTree = true`).
 */
public fun <K : Any> Modifier.panelPresence(handle: PanelHandle<K>, key: K): Modifier = composed {
    val starting = handle.startingStyle(key)
    LaunchedEffect(handle, key, starting) {
        if (starting) {
            withFrameNanos { }
            handle.frame()
        }
    }
    val inert = handle.inert(key)
    if (inert) {
        Modifier.focusProperties { canFocus = false }.hideSubtreeFromAccessibility { panelInert = true }
    } else {
        Modifier
    }
}

/**
 * The Compose side of ui-sdk `animateIn`/`animateOut` for one element: [startingStyle] for one frame of an entrance,
 * [endingStyle]/[inert] during an exit, with the hard limit of the longest animation plus 50 ms. You tell it how long
 * your animations run (`0` when nothing animates or motion is reduced) and report [animationsFinished] when they end.
 */
@Stable
public class EnterExitHandle internal constructor() {
    internal val core = createEnterExit()
    private val obs = Observable()

    private fun <T> track(block: () -> T): T = obs.track(block)

    private fun <T> observe(block: () -> T): T = obs.observe(block)

    /** The lifecycle phase. Observable. */
    public val phase: EnterExitPhase get() = observe { core.phase }

    /** `data-starting-style`. Observable. */
    public val startingStyle: Boolean get() = observe { core.startingStyle }

    /** `data-ending-style`. Observable. */
    public val endingStyle: Boolean get() = observe { core.endingStyle }

    /** `inert`. Observable. */
    public val inert: Boolean get() = observe { core.inert }

    /** Plays the entrance; [done] runs when it finished. */
    public fun animateIn(wait: Duration = Duration.ZERO, done: (() -> Unit)? = null) {
        track { core.animateIn(wait, done) }
    }

    /** Plays the exit; [done] (usually removes the element) runs when it finished. Returns false if an exit already runs. */
    public fun animateOut(wait: Duration, done: () -> Unit): Boolean = track { core.animateOut(wait, done) }

    /** Every animation of the element finished. */
    public fun animationsFinished() {
        track { core.animationsFinished() }
    }

    /** Reverses an exit or abandons an entrance. */
    public fun stop() {
        track { core.stop() }
    }

    internal fun frame() {
        track { core.frame() }
    }

    internal fun elapse(ms: Long) {
        track { core.elapse(ms) }
    }
}

/**
 * Creates an [EnterExitHandle] and drives its frames and its hard time limit from the composition's clock. Apply the
 * returned handle's flags to your element; call [EnterExitHandle.animateIn]/[EnterExitHandle.animateOut].
 */
@Composable
public fun rememberEnterExit(): EnterExitHandle {
    val handle = remember { EnterExitHandle() }
    LaunchedEffect(handle) {
        snapshotFlow { handle.phase }.collect { phase ->
            when (phase) {
                EnterExitPhase.Starting, EnterExitPhase.Exited -> {
                    withFrameNanos { }
                    handle.frame()
                }
                EnterExitPhase.Entering, EnterExitPhase.Exiting -> while (handle.phase == phase) {
                    delay(TICK_MS)
                    handle.elapse(TICK_MS)
                }
                EnterExitPhase.Rest -> Unit
            }
        }
    }
    DisposableEffect(handle) { onDispose { handle.core.removed() } }
    return handle
}

private const val TICK_MS = 16L
