package com.mikepenz.uisdk.components.roving

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.core.focus.RovingOrientation

/**
 * A roving focus group whose items register themselves, for a component of your own whose items are declared in a content
 * lambda (tabs, a toolbar, a radio group): one Tab stop, arrows, Home and End move focus in the order the items are laid
 * out. It is what `Tabs`, `RadioGroup` and `Toolbar` are built on. When the keys are known up front (a data driven list),
 * `rememberRovingFocus` of `:ui-sdk-compose` does the same without registration.
 *
 * Create it with [rememberRovingRegistry], put [rovingRegistry] on the container and [rovingRegistryItem] on each item.
 * An item is focusable, takes focus on a press and nothing else: add `press(focusable = false)` for activation.
 */
@Stable
public class RovingRegistry internal constructor(group: RovingGroup) {
    internal var group: RovingGroup by mutableStateOf(group)

    /**
     * Gives the item of [value] the Tab stop and focuses it. Returns `false` when no item with that value is registered
     * (yet: items register once their composition was applied).
     */
    public fun focus(value: Any): Boolean {
        val registry = group.registry
        val entry = registry.tokenOfValue(value)?.let(registry::entryOf) ?: return false
        group.focus(entry)
        return true
    }
}

/**
 * Creates a [RovingRegistry].
 *
 * The Tab stop is the last focused item (with [remember]), else that of [preferredValue], else the first item that is not
 * disabled. Disabled items stay reachable by the arrows. Left and Right swap in right-to-left layouts.
 *
 * @param orientation which arrows move: [RovingOrientation.Both] takes all four.
 * @param loop whether the arrows wrap around at the ends.
 * @param preferredValue the value of the item that holds the Tab stop while no item has been focused (the selected tab,
 *   the checked radio).
 * @param onMove runs after every arrow, Home or End key the group handled, with the value of the item that has focus then
 *   (at an end without [loop] the same one again); select it there for "selection follows focus". The item may be
 *   disabled.
 * @param remember whether the last focused item keeps the Tab stop (ui-sdk `remember`). With `false` the
 *   [preferredValue] always holds it, as in tabs and radio groups.
 */
@Composable
public fun rememberRovingRegistry(
    orientation: RovingOrientation = RovingOrientation.Horizontal,
    loop: Boolean = false,
    preferredValue: Any? = null,
    onMove: ((value: Any?) -> Unit)? = null,
    remember: Boolean = true,
): RovingRegistry {
    val group = rememberRovingGroup(
        orientation = orientation,
        loop = loop,
        remember = remember,
        preferredValue = preferredValue,
        onMove = { _, entry -> onMove?.invoke(entry?.value) },
    )
    val registry = remember { RovingRegistry(group) }
    registry.group = group
    return registry
}

/** The container of a [RovingRegistry]: a focus group that handles the arrows, Home and End and consumes them. */
@Composable
public fun Modifier.rovingRegistry(registry: RovingRegistry): Modifier = rovingGroup(registry.group)

/**
 * One item of [registry], standing for [value] (unique within the group): it registers while composed, is focusable only
 * while it holds the Tab stop, takes focus on a press and says so in semantics when [disabled].
 */
@Composable
public fun Modifier.rovingRegistryItem(registry: RovingRegistry, value: Any, disabled: Boolean = false): Modifier =
    rovingItem(registry.group, rememberEntry(value, disabled))
