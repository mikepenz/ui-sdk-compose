package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.DragOptions
import com.mikepenz.uisdk.core.drag.DragSession
import com.mikepenz.uisdk.core.drag.PointerInput
import com.mikepenz.uisdk.core.drag.bindDrag
import com.mikepenz.uisdk.core.geometry.Rect
import com.mikepenz.uisdk.core.gesture.KeyInput
import com.mikepenz.uisdk.core.gesture.toChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Why a preview changed (ui-sdk `PreviewReason`). */
public enum class PreviewReason(override val id: String) : ChangeReason {
    /** A hover, or a press that slid onto or off an option. */
    ItemHover("item-hover"),

    /** Someone chose an option, or let go over the chosen one. */
    ItemPress("item-press"),

    /** Escape put the page back. */
    EscapeKey("escape-key"),

    /** A slide ended away from every option, focus left the group, or Escape canceled a slide. */
    FocusOut("focus-out"),

    /** Yours to pass to [PreviewState.show] after an arrow key; it is the reason that's read out. */
    ListNavigation("list-navigation"),

    /** Your code called `show` or `clear` without a reason. */
    Imperative("imperative"),
}

/**
 * The options of [PreviewState] (ui-sdk `createPreview` options).
 *
 * @param choose chooses an option and returns whether the choice was accepted. [PreviewReason.ItemPress] is the reason.
 * @param value the chosen option now, which previews as nothing.
 * @param set asks for a new preview (null clears it) and returns whether it went through; leave it to write the preview directly.
 * @param disabled whether an option can't be previewed or chosen.
 * @param label an option's name for screen readers. Defaults to its key.
 * @param message what screen readers hear when the keyboard previews an option.
 * @param announce receives each announcement.
 */
public class PreviewOptions(
    public val choose: (String, ChangeDetails<PreviewReason>) -> Boolean,
    public val value: () -> String? = { null },
    public val set: ((String?, ChangeDetails<PreviewReason>) -> Boolean)? = null,
    public val disabled: (String) -> Boolean = { false },
    public val label: (String) -> String = { it },
    public val message: (String) -> String = { "Previewing $it. Enter to keep it." },
    public val announce: (String) -> Unit = {},
)

/**
 * Lets people try an option before they choose it, with a hover, a slide, or the arrow keys (ui-sdk `createPreview`).
 * Read [preview] wherever the page shows the value, as `preview ?: value`.
 */
public class PreviewState internal constructor(private val options: PreviewOptions) {
    /** The option being tried, or null. */
    public var preview: String? = null
        private set

    private var session: DragSession? = null

    /** Whether a pointer is pressed and sliding across the options (ui-sdk `dragging()`). */
    public fun dragging(): Boolean = session?.isActive == true

    private fun write(next: String?, reason: PreviewReason, source: ChangeSource): Boolean {
        if (next == preview) return false
        val details = ChangeDetails(reason, source)
        val setter = options.set
        if (setter != null && (!setter(next, details) || details.canceled)) return false
        preview = next
        return true
    }

    /** Previews an option; null, the chosen option or a disabled one ends the preview. Returns whether the preview changed. */
    public fun show(key: String?, reason: PreviewReason = PreviewReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        val target = key?.takeIf { it != options.value() && !options.disabled(it) }
        val changed = write(target, reason, source)
        if (changed && target != null && reason == PreviewReason.ListNavigation) {
            options.announce(options.message(options.label(target)))
        }
        return changed
    }

    /** Ends the preview. Returns whether there was one. */
    public fun clear(reason: PreviewReason = PreviewReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean =
        write(null, reason, source)

    /** Chooses [key], or the option being previewed when null, and ends the preview. Returns whether the choice was accepted. */
    public fun choose(key: String? = null, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        val target = key ?: preview ?: return false
        if (options.disabled(target)) return false
        val details = ChangeDetails(PreviewReason.ItemPress, source)
        val accepted = options.choose(target, details) && !details.canceled
        write(null, PreviewReason.ItemPress, source)
        return accepted
    }

    /**
     * Enter or Space chooses the option being previewed, or the focused option [key] when nothing is; Escape puts the page
     * back. With no preview showing Escape is left for what's around the options. Returns whether it handled the key.
     */
    public fun keydown(input: KeyInput, key: String): Boolean {
        if (input.isActivation && !input.hasShortcutModifier) {
            val target = preview ?: key
            if (options.disabled(target)) return true
            choose(target, ChangeSource.Keyboard)
            return true
        }
        if (input.key == "Escape") {
            if (session?.isActive == true) {
                val active = session
                if (active != null && !active.escape()) active.cancel()
                return true
            }
            if (preview == null) return false
            clear(PreviewReason.EscapeKey, ChangeSource.Keyboard)
            return true
        }
        return false
    }

    /**
     * A press on the option [key] that slides across [options] (the rectangles of every option, measured once when the
     * press starts). Each option under the pointer previews in turn; letting go on an option chooses it, letting go over
     * the chosen one or away from them all only ends the preview, and so does Escape. Returns the [DragSession] to feed.
     */
    public fun pointerDown(down: PointerInput, key: String, options: Map<String, Rect>): DragSession? {
        if (down.button != 0 || down.defaultPrevented) return null
        session?.stop()
        val source = down.kind.toChangeSource()
        fun over(x: Double, y: Double): String? = options.entries.firstOrNull { it.value.contains(x, y) }?.key
        show(key, PreviewReason.ItemHover, source)
        val s = bindDrag(
            down,
            DragOptions(
                cancelOnEscape = true,
                onMove = { sample ->
                    val hit = over(sample.x, sample.y)
                    if (hit != null) show(hit, PreviewReason.ItemHover, source) else clear(PreviewReason.ItemHover, source)
                },
                onEnd = { event, canceled ->
                    session = null
                    val hit = over(event.x, event.y)
                    when {
                        canceled -> clear(PreviewReason.FocusOut, source)
                        hit == null -> clear(PreviewReason.FocusOut, source)
                        hit == this.options.value() -> clear(PreviewReason.ItemPress, source)
                        else -> choose(hit, source)
                    }
                },
            ),
        )
        session = s
        return s
    }

    /** Ends a slide in progress without choosing. */
    public fun dispose() {
        session?.stop()
        session = null
    }
}

/** Creates a [PreviewState] (ui-sdk `createPreview`). */
public fun createPreview(options: PreviewOptions): PreviewState = PreviewState(options)
