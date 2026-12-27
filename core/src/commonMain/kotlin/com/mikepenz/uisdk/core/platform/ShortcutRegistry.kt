package com.mikepenz.uisdk.core.platform

import com.mikepenz.uisdk.core.change.DevelopmentWarnings

/** Whether a shortcut runs while focus is in a text field (ui-sdk `allowInInput`). */
public enum class ShortcutInput {
    /** Only when the keys hold Ctrl, Meta or Alt, since other keys typed into a field are text. The default. */
    Modifier,

    /** Always, like Escape to clear a search. */
    Always,

    /** Never, like an undo that leaves a field's own undo alone. */
    Never,
}

/**
 * The options of a registered shortcut (ui-sdk `registerShortcut` options).
 *
 * @param description what it does, for a help screen.
 * @param scope a named area; the shortcut runs only while [ShortcutRegistry.setScope] turned it on.
 * @param layer the popup the shortcut belongs to; `null` is the page, which a modal layer pauses.
 * @param allowInInput whether it runs while focus is in a text field.
 * @param repeat whether holding the keys runs it again.
 * @param persistent keeps it running over every modal layer, like a toast region's shortcut.
 * @param condition ui-sdk `when`: checked on every press and by [ShortcutRegistry.list]; while `false` the keys pass on.
 */
public class ShortcutOptions(
    public val description: String? = null,
    public val scope: String? = null,
    public val layer: ShortcutLayer? = null,
    public val allowInInput: ShortcutInput = ShortcutInput.Modifier,
    public val repeat: Boolean = false,
    public val persistent: Boolean = false,
    public val condition: () -> Boolean = { true },
)

/** A popup layer shortcuts can belong to; make one with [ShortcutRegistry.openLayer]. A later layer is above an earlier one. */
public class ShortcutLayer internal constructor(
    internal val order: Int,
    /** Whether it pauses the shortcuts below it. */
    public val modal: Boolean,
)

/** One entry of [ShortcutRegistry.list], ready for a help screen. */
public data class ShortcutInfo(
    /** The keys as registered, like `"mod+shift+z mod+y"`. */
    val keys: String,
    /** The first alternative as the platform writes it, like `⌘K` or `Ctrl+K`. */
    val hint: String,
    /** The `aria-keyshortcuts` value. */
    val ariaKeyshortcuts: String,
    /** What it does. */
    val description: String?,
    /** Its scope. */
    val scope: String?,
)

/**
 * One list of shortcuts that know about each other (ui-sdk `registerShortcut` and `shortcuts`): which one wins when two
 * share keys (the one in the topmost layer, then the most recent), which pause while a modal layer is open and which stay
 * quiet while someone types. It only decides; the host feeds it key presses through [handle].
 *
 * @param isApple whether `mod` means Meta.
 */
public class ShortcutRegistry(private val isApple: () -> Boolean = { false }) {
    private class Entry(val keys: String, val options: ShortcutOptions, val action: () -> Unit)

    private val entries = ArrayList<Entry>()
    private val layers = ArrayList<ShortcutLayer>()
    private val scopes = HashSet<String>()
    private var layerOrder = 0

    /**
     * Registers [keys] (see [parseShortcuts]) to run [action] and returns a function that removes the shortcut again.
     * Throws [IllegalArgumentException] for keys that don't parse.
     */
    public fun register(keys: String, options: ShortcutOptions = ShortcutOptions(), action: () -> Unit): () -> Unit {
        val chords = parseShortcuts(keys, isApple())
        val taken = entries.any { other ->
            other.options.scope == options.scope &&
                other.options.layer == options.layer &&
                parseShortcuts(other.keys, isApple()).any { it in chords }
        }
        if (taken) DevelopmentWarnings.warn("The shortcut \"$keys\" is registered twice.")
        val entry = Entry(keys, options, action)
        entries.add(entry)
        return { entries.remove(entry) }
    }

    /** Opens a layer above the existing ones. While a [modal] one is open the shortcuts below it rest. */
    public fun openLayer(modal: Boolean = true): ShortcutLayer {
        val layer = ShortcutLayer(++layerOrder, modal)
        layers.add(layer)
        return layer
    }

    /** Closes [layer]; shortcuts registered in it no longer run. */
    public fun closeLayer(layer: ShortcutLayer) {
        layers.remove(layer)
    }

    /** Turns a named scope on or off. */
    public fun setScope(name: String, active: Boolean) {
        if (active) scopes.add(name) else scopes.remove(name)
    }

    /** Whether the named scope is on. */
    public fun isScopeActive(name: String): Boolean = name in scopes

    private fun runnable(entry: Entry): Boolean {
        val options = entry.options
        val layer = options.layer
        if (layer != null && layer !in layers) return false
        val scope = options.scope
        if (scope != null && scope !in scopes) return false
        val modalOrder = layers.lastOrNull { it.modal }?.order ?: 0
        if (!options.persistent && (layer?.order ?: 0) < modalOrder) return false
        return options.condition()
    }

    /** The shortcuts that can run right now, in the order they were registered (ui-sdk `shortcuts.list()`). */
    public fun list(): List<ShortcutInfo> {
        val apple = isApple()
        return entries.toList().filter(::runnable).map {
            ShortcutInfo(
                keys = it.keys,
                hint = formatShortcut(it.keys, apple),
                ariaKeyshortcuts = ariaKeyshortcuts(it.keys, apple),
                description = it.options.description,
                scope = it.options.scope,
            )
        }
    }

    /**
     * Runs the shortcut [chord] triggers and returns whether there was one, in which case the host consumes the key.
     *
     * @param inInput whether focus is in a text field.
     * @param repeated whether this press is the key being held down.
     * @param accepts narrows which [ShortcutInput] policies are considered.
     */
    public fun handle(
        chord: KeyChord,
        inInput: Boolean = false,
        repeated: Boolean = false,
        accepts: (ShortcutInput) -> Boolean = { true },
    ): Boolean {
        if (chord.key.isEmpty()) return false
        val apple = isApple()
        val modified = chord.ctrl || chord.meta || chord.alt
        var best: Entry? = null
        for (entry in entries.toList()) {
            val options = entry.options
            if (!accepts(options.allowInInput)) continue
            if (inInput && options.allowInInput == ShortcutInput.Never) continue
            if (inInput && options.allowInInput == ShortcutInput.Modifier && !modified) continue
            if (parseShortcuts(entry.keys, apple).none { it.triggeredBy(chord) }) continue
            if (!runnable(entry)) continue
            // Later registrations win a tie, so ">=".
            if (best == null || (options.layer?.order ?: 0) >= (best.options.layer?.order ?: 0)) best = entry
        }
        val winner = best ?: return false
        // A held key that doesn't repeat is still this shortcut's: swallow it without running again.
        if (!repeated || winner.options.repeat) winner.action()
        return true
    }

    /** Like [Shortcut.matches], but a symbol such as `?` matches however the keyboard types it (with or without Shift). */
    private fun Shortcut.triggeredBy(chord: KeyChord): Boolean {
        val symbol = key.length == 1 && key != " " && !key[0].isLetterOrDigit()
        return matches(if (symbol && !shift) chord.copy(shift = false) else chord)
    }
}

/** Creates an empty [ShortcutRegistry]. */
public fun createShortcutRegistry(isApple: () -> Boolean = { false }): ShortcutRegistry = ShortcutRegistry(isApple)
