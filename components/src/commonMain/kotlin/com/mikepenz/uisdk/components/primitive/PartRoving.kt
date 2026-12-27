package com.mikepenz.uisdk.components.primitive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.roving.RovingRegistry
import com.mikepenz.uisdk.components.roving.rovingRegistryItem
import com.mikepenz.uisdk.compose.focus.RovingFocusHandle
import com.mikepenz.uisdk.compose.focus.rovingFocusItem

/**
 * The place of one [PartFocus.Roving] part in its group, made with [partRoving]. The group's own modifier
 * (`rovingFocusGroup`, `rovingRegistry`) goes on the container, which handles the arrows.
 */
public class PartRoving internal constructor(
    internal val item: @Composable (modifier: Modifier, disabled: Boolean) -> Modifier,
)

/** The item [key] of a `rememberRovingFocus` group. The handle's `disabled` says which items are disabled. */
public fun <K : Any> partRoving(handle: RovingFocusHandle<K>, key: K): PartRoving =
    PartRoving { modifier, _ -> modifier.rovingFocusItem(handle, key) }

/** The item standing for [value] in a [RovingRegistry]. */
public fun partRoving(registry: RovingRegistry, value: Any): PartRoving =
    PartRoving { modifier, disabled -> modifier.rovingRegistryItem(registry, value, disabled) }
