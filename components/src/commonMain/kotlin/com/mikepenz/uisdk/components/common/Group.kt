package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.agentNode

/**
 * What a part says about its whole component, for components whose root is no layout node (`Select`, `Combobox`,
 * `Autocomplete`, `DatePicker`, `TriggerMenu`): the parts lie loose in the app's layout, and a reader of the semantics
 * tree, like the agent bridge, puts those with the same [owner] together again. [slot] is the component's name, [items],
 * [value] and [set] are what the agent keys of `:ui-sdk-compose` publish on a root, and [valueRead] what `agentValue`
 * does: a value made of options, read with the hidden ones in `hiddenAgentOptions()`, in place of [value].
 */
@Immutable
public class UiGroup(
    public val slot: String,
    public val owner: Any,
    public val items: (() -> List<AgentItem>)? = null,
    public val value: String? = null,
    public val set: ((List<String>) -> String?)? = null,
    public val valueRead: (() -> String?)? = null,
)

/** Semantics key carrying the [UiGroup] a part belongs to. */
public val UiGroupKey: SemanticsPropertyKey<UiGroup> = SemanticsPropertyKey("UiSdkGroup")

/**
 * Marks this element as one of the loose parts of [group], for a component of your own whose root is no layout node (it
 * opens a popup, or its parts lie apart in the app's layout). The agent bridge puts the parts with the same
 * [UiGroup.owner] together under one element. Put it on each of them, next to its `uiSlot`; `null` leaves the element as
 * it is.
 *
 * The agent bridge takes its component names from a fixed table of the shipped ones: a group with a name of your own gets
 * no component line there, and a shipped name belongs only on something that behaves like that component.
 */
@Stable
public fun Modifier.uiGroup(group: UiGroup?): Modifier =
    if (group == null) this else semantics { this[UiGroupKey] = group }.agentNode()
