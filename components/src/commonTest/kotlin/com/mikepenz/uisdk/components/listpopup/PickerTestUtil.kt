package com.mikepenz.uisdk.components.listpopup

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeysDown
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.compose.list.OptionListSemantics

/** Presses [key] on the focused element while holding the given modifier keys. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.press(key: Key, shift: Boolean = false, ctrl: Boolean = false, meta: Boolean = false, alt: Boolean = false) {
    val mods = buildList {
        if (shift) add(Key.ShiftLeft)
        if (ctrl) add(Key.CtrlLeft)
        if (meta) add(Key.MetaLeft)
        if (alt) add(Key.AltLeft)
    }
    mainRoot().performKeyInput { withKeysDown(mods) { pressKey(key) } }
    waitForIdle()
}

/** Whether a node tagged [tag] (or part [slot]) is in the semantics tree. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.hasTag(tag: String): Boolean =
    onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag)).fetchSemanticsNodes().isNotEmpty()

/** Whether a part named [slot] is in the semantics tree. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.hasPart(slot: String): Boolean = onAllNodes(hasSlot(slot)).fetchSemanticsNodes().isNotEmpty()

/** The option tagged [tag]. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.option(tag: String): SemanticsNodeInteraction = onNodeWithTag(tag)

/** Whether the option is flagged highlighted. */
internal fun SemanticsNodeInteraction.isHighlighted(): Boolean = fetchSemanticsNode().config.getOrNull(OptionListSemantics.Highlighted) == true

/** Whether the option is selected. */
internal fun SemanticsNodeInteraction.isSelectedNode(): Boolean = prop(SemanticsProperties.Selected) == true
