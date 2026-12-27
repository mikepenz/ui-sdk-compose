package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import kotlin.math.max

/**
 * Snapshot of a [StickToBottomState]: [following] (new content scrolls into view), [atBottom] (the end is in view within the
 * threshold) and [unseen] (content arrived below while not following).
 */
public data class StickToBottomSnapshot(public val following: Boolean, public val atBottom: Boolean, public val unseen: Boolean) {
    /** A jump-to-latest button is shown when the reader left the end: `!following && !atBottom`. */
    public val showJumpButton: Boolean get() = !following && !atBottom
}

/**
 * Kotlin equivalent of `createStickToBottom`: follows new content like a chat log or terminal, but preserves the
 * reader's place when they scroll up. This is the pure model; the scroller reports geometry and applies the returned
 * offsets.
 *
 * - [threshold] (24) is the distance from the end that still counts as at the bottom; with [initial] `false` the log
 *   starts not following and follows once the reader reaches the end.
 * - [onScroll] after every user scroll event, [onContentChange] after the content size (or viewport) changed, [wheel]
 *   and [keydown] for scroll intents that release before the scroll happens, [scrollToBottom], [release] and [prepend].
 * - Functions that may require the scroller to move return the new scroll offset or `null`.
 */
public class StickToBottomState internal constructor(
    private val threshold: Double = 24.0,
    initial: Boolean = true,
    private val onChange: ((StickToBottomSnapshot) -> Unit)? = null,
) {
    private var state = StickToBottomSnapshot(following = initial, atBottom = initial, unseen = false)
    private var lastOffset = 0.0
    private var lastContent = 0.0
    private var lastViewport = 0.0
    private var prependDistance: Double? = null
    private val listeners = ArrayList<(StickToBottomSnapshot) -> Unit>()

    /** The current state; the same object until a value changes. */
    public fun get(): StickToBottomSnapshot = state

    /** Calls [listener] on every change of [get]; returns an unsubscribe function. */
    public fun subscribe(listener: (StickToBottomSnapshot) -> Unit): () -> Unit {
        listeners.add(listener)
        return { listeners.remove(listener) }
    }

    private fun set(next: StickToBottomSnapshot) {
        if (next == state) return
        state = next
        onChange?.invoke(next)
        listeners.toList().forEach { it(next) }
    }

    private fun distance(offset: Double, viewport: Double, content: Double) = content - viewport - offset

    /** Offset that shows the end of [content] in a [viewport]. */
    private fun bottomOffset(viewport: Double, content: Double) = max(0.0, content - viewport)

    /**
     * Reports a scroll event. Scrolling up (offset decreased) stops following; reaching the end resumes it and clears
     * [StickToBottomSnapshot.unseen].
     */
    public fun onScroll(offset: Double, viewport: Double, content: Double) {
        val atBottom = distance(offset, viewport, content) <= threshold
        val movedUp = offset < lastOffset
        lastOffset = offset
        lastViewport = viewport
        lastContent = content
        val following = when {
            movedUp -> false
            atBottom -> true
            else -> state.following
        }
        set(StickToBottomSnapshot(following, atBottom, if (atBottom) false else state.unseen))
    }

    /**
     * Reports a new [content] size / [viewport]. When following, returns the offset to scroll to (the end); when not
     * following, content added above (`addedAbove`, or a pending [prepend]) keeps the reader's place and content that
     * arrives below sets [StickToBottomSnapshot.unseen]. Returns `null` when the scroller should not move.
     */
    public fun onContentChange(viewport: Double, content: Double, offset: Double = lastOffset, addedAbove: Double = 0.0): Double? {
        val grew = content > lastContent
        val pending = prependDistance
        var target: Double? = null
        var next = state
        if (state.following) {
            target = bottomOffset(viewport, content)
            next = StickToBottomSnapshot(following = true, atBottom = true, unseen = false)
        } else {
            if (pending != null) {
                target = bottomOffset(viewport, content) - pending
            } else if (addedAbove > 0.0) {
                target = offset + addedAbove
            }
            val effective = target ?: offset
            val atBottom = distance(effective, viewport, content) <= threshold
            val unseen = state.unseen || (grew && addedAbove <= 0.0 && pending == null && !atBottom)
            next = StickToBottomSnapshot(following = false, atBottom = atBottom, unseen = if (atBottom) false else unseen)
        }
        prependDistance = null
        lastContent = content
        lastViewport = viewport
        lastOffset = target ?: offset
        set(next)
        return target?.takeIf { it != offset }
    }

    /** A wheel or touch intent that scrolls up stops following immediately, before the next row arrives. */
    public fun wheel(deltaY: Double) {
        if (deltaY < 0.0) release()
    }

    /**
     * Keyboard intents when the log has focus: ArrowUp/PageUp/Home stop following. Returns `true` if it released.
     * Down keys do nothing here; reaching the end resumes following through [onScroll].
     */
    public fun keydown(event: NavEvent): Boolean {
        if (event.defaultPrevented) return false
        return when (event.key) {
            NavKey.ArrowUp, NavKey.PageUp, NavKey.Home -> {
                release()
                true
            }
            else -> false
        }
    }

    /** Scrolls to the end and resumes following; returns the offset to scroll to. */
    public fun scrollToBottom(viewport: Double = lastViewport, content: Double = lastContent): Double {
        val offset = bottomOffset(viewport, content)
        lastOffset = offset
        lastViewport = viewport
        lastContent = content
        set(StickToBottomSnapshot(following = true, atBottom = true, unseen = false))
        return offset
    }

    /** Stops following, as if the reader had scrolled up. */
    public fun release() {
        set(state.copy(following = false))
    }

    /**
     * Call just before adding content above the current content that is not separate rows: the next
     * [onContentChange] keeps the same distance from the end ([distanceFromEnd], default the last known one).
     */
    public fun prepend(distanceFromEnd: Double = distance(lastOffset, lastViewport, lastContent)) {
        prependDistance = distanceFromEnd
    }
}

/** Kotlin equivalent of `createStickToBottom(...)`. */
public fun createStickToBottom(
    threshold: Double = 24.0,
    initial: Boolean = true,
    onChange: ((StickToBottomSnapshot) -> Unit)? = null,
): StickToBottomState = StickToBottomState(threshold, initial, onChange)
