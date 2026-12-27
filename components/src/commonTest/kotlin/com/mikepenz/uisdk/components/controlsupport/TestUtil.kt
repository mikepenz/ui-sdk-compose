package com.mikepenz.uisdk.components.controlsupport

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import com.mikepenz.uisdk.components.common.UiSlotKey

/** Matches a node by its ui-sdk part name (`data-slot`). */
fun hasSlot(name: String): SemanticsMatcher = SemanticsMatcher.expectValue(UiSlotKey, name)

/** The node of part [name]. */
@OptIn(ExperimentalTestApi::class)
fun SemanticsNodeInteractionsProvider.slot(name: String): SemanticsNodeInteraction = onNode(hasSlot(name))

/** Requests focus on this node through its semantics action. */
fun SemanticsNodeInteraction.focus(): SemanticsNodeInteraction = apply { performSemanticsAction(SemanticsActions.RequestFocus) }

/** Reads a semantics property of the node. */
fun <T> SemanticsNodeInteraction.prop(key: androidx.compose.ui.semantics.SemanticsPropertyKey<T>): T? =
    fetchSemanticsNode().config.getOrNull(key)

/** Shorthand for the state description of the node. */
fun SemanticsNodeInteraction.stateText(): String? = prop(SemanticsProperties.StateDescription)

/** Whether the node has focus. */
fun SemanticsNodeInteraction.hasFocus(): Boolean = fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true

/** Matcher for a focused node. */
val Focused: SemanticsMatcher = isFocused()

/** The text of an editable node. */
fun SemanticsNodeInteraction.editableText(): String? = prop(SemanticsProperties.EditableText)?.text

/**
 * The root of the test window. `onRoot()` needs there to be only one, and on Android a text field's cursor and selection
 * handles are popup windows with roots of their own.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.mainRoot(): SemanticsNodeInteraction = onAllNodes(isRoot()).onFirst()
