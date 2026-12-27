package com.mikepenz.uisdk.testing

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import com.mikepenz.uisdk.components.common.UiSlotKey

/** Matches the element of the ui-sdk part named [slot] (`data-slot`): what `Modifier.uiSlot` wrote. */
public fun hasSlot(slot: String): SemanticsMatcher = SemanticsMatcher.expectValue(UiSlotKey, slot)

/**
 * The one element of the part named [slot], looked up in the unmerged tree, so a part inside a pressable one is found
 * too. Its text is on the elements inside it; to assert what a screen reader reads for it, use
 * `onNode(hasSlot(slot))`. For a repeated part use `onAllNodes(hasSlot(slot), useUnmergedTree = true)`.
 */
public fun SemanticsNodeInteractionsProvider.onSlot(slot: String): SemanticsNodeInteraction =
    onNode(hasSlot(slot), useUnmergedTree = true)
