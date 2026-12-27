package com.mikepenz.uisdk.compose.platform

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import com.mikepenz.uisdk.compose.keys.composedByAlt
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.keys.isKeyUp
import com.mikepenz.uisdk.compose.keys.toKeyChord
import com.mikepenz.uisdk.compose.keys.trackKeyLayout
import com.mikepenz.uisdk.core.platform.Shortcut
import com.mikepenz.uisdk.core.platform.matches
import com.mikepenz.uisdk.core.platform.parseShortcuts

/**
 * A shortcut specification (e.g. `"mod+b"`, `"mod+shift+z mod+y"`) bound to the action it runs. It runs while focus is
 * inside the element that carries it; with [global] it runs from anywhere inside the surrounding [ShortcutHost] while
 * that element is usable (see [shortcuts]).
 */
public class ShortcutBinding(public val spec: String, public val global: Boolean = false, public val action: () -> Unit)

/**
 * Runs [onTrigger] when the shortcut [spec] is pressed while focus is inside this element (ui-sdk `useShortcut`).
 *
 * `mod` resolves through [LocalIsApple]. Key matching is exact on modifiers and case-insensitive on the key. Only
 * key-down fires; matched events are consumed. Does nothing while [disabled].
 *
 * The check happens in the preview phase, so it wins over descendants. With [afterDescendants] it runs on the way back
 * up instead: the focused content gets the key first (a text field its arrows, Enter or `mod+a`) and only what it leaves
 * unused runs the shortcut. A desktop text field does not use the key-down of a typed character, so there a shortcut
 * without Ctrl, Meta or Alt also stays quiet while a field has focus inside a [ShortcutHost] (or a custom editor marked
 * with [shortcutInput]); without a [ShortcutHost] above, it cannot tell and runs.
 */
public fun Modifier.shortcut(
    spec: String,
    disabled: Boolean = false,
    afterDescendants: Boolean = false,
    global: Boolean = false,
    onTrigger: () -> Unit,
): Modifier = shortcuts(ShortcutBinding(spec, global, onTrigger), disabled = disabled, afterDescendants = afterDescendants)

/**
 * Binds several shortcuts at once; the first matching binding runs. See [shortcut].
 *
 * A [ShortcutBinding.global] binding does not need focus inside this element: it is what the `shortcut` of an overlay
 * trigger, a menu trigger or a command item does. While a text field has focus only global bindings with Ctrl, Meta or
 * Alt run. They rest while this element is inert behind a modal popup, sits in closed kept-mounted popup content, while
 * the `PopupHost` is suppressed or below a modal [ShortcutLayer], and end when it leaves the composition. Without a
 * `ShortcutHost` above, a global binding does nothing. [afterDescendants] does not apply to it: bind the key a second
 * time without [ShortcutBinding.global] if a focused descendant would otherwise use it.
 */
public fun Modifier.shortcuts(vararg bindings: ShortcutBinding, disabled: Boolean = false, afterDescendants: Boolean = false): Modifier {
    if (disabled) return this
    val (global, scoped) = bindings.partition { it.global }
    val local = if (scoped.isEmpty()) this else this then ShortcutElement(scoped, afterDescendants)
    return if (global.isEmpty()) local else local.globalShortcuts(global)
}

private class ShortcutElement(private val bindings: List<ShortcutBinding>, private val after: Boolean) :
    ModifierNodeElement<ShortcutNode>() {
    override fun create() = ShortcutNode(bindings, after)

    override fun update(node: ShortcutNode) {
        node.bindings = bindings
        node.after = after
    }

    override fun hashCode(): Int = 31 * bindings.hashCode() + after.hashCode()

    override fun equals(other: Any?): Boolean = other is ShortcutElement && other.bindings == bindings && other.after == after

    override fun InspectorInfo.inspectableProperties() {
        name = "shortcuts"
        properties["bindings"] = bindings.map { it.spec }
        properties["afterDescendants"] = after
    }
}

private class ShortcutNode(var bindings: List<ShortcutBinding>, var after: Boolean) :
    Modifier.Node(),
    KeyInputModifierNode,
    CompositionLocalConsumerModifierNode {
    private var parsedFor: Boolean? = null
    private var parsedSpecs: List<String> = emptyList()
    private var parsed: List<List<Shortcut>> = emptyList()

    private fun resolve(isApple: Boolean): List<List<Shortcut>> {
        val specs = bindings.map { it.spec }
        if (parsedFor != isApple || parsedSpecs != specs) {
            parsed = specs.map { parseShortcuts(it, isApple) }
            parsedFor = isApple
            parsedSpecs = specs
        }
        return parsed
    }

    /** A shortcut took an Alt press that composed a character: the event that types it (desktop) is its too. */
    private var takesTyped = false

    override fun onAttach() {
        trackKeyLayout()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = after && run(event)

    override fun onPreKeyEvent(event: KeyEvent): Boolean = !after && run(event)

    private fun run(event: KeyEvent): Boolean {
        if (!event.isKeyDown) {
            if (event.isKeyUp) takesTyped = false
            return !event.isKeyUp && takesTyped
        }
        takesTyped = false
        val chord = event.toKeyChord()
        if (chord.key.isEmpty()) return false
        // A typed character on its way up may still be text for the field: desktop inserts it from a later event.
        val typed = chord.key.length == 1 && !chord.ctrl && !chord.meta && !chord.alt
        if (after && typed && currentValueOf(LocalShortcutHostState)?.inInput == true) return false
        val index = resolve(currentValueOf(LocalIsApple)).indexOfFirst { alts -> alts.any { it.matches(chord) } }
        if (index < 0) return false
        takesTyped = event.composedByAlt(chord)
        bindings[index].action()
        return true
    }
}
