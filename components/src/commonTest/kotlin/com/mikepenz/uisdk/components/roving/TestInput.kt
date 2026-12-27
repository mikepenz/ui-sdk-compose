package com.mikepenz.uisdk.components.roving

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeysDown
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.mainRoot

/** Presses [key] on the focused element while holding the given modifier keys. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.press(
    key: Key,
    shift: Boolean = false,
    ctrl: Boolean = false,
    meta: Boolean = false,
    alt: Boolean = false,
) {
    val mods = buildList {
        if (shift) add(Key.ShiftLeft)
        if (ctrl) add(Key.CtrlLeft)
        if (meta) add(Key.MetaLeft)
        if (alt) add(Key.AltLeft)
    }
    mainRoot().performKeyInput { withKeysDown(mods) { pressKey(key) } }
    waitForIdle()
}

// Listed out: platforms pack a key code differently, so `Key(Key.A.keyCode + n)` is not the n-th letter everywhere.
private val LETTER_KEYS = listOf(
    Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L, Key.M,
    Key.N, Key.O, Key.P, Key.Q, Key.R, Key.S, Key.T, Key.U, Key.V, Key.W, Key.X, Key.Y, Key.Z,
)

private val DIGIT_KEYS = listOf(Key.Zero, Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven, Key.Eight, Key.Nine)

/** Types [text] character by character on the focused element. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.typeText(text: String) {
    text.forEach { c ->
        val key = when (c.lowercaseChar()) {
            in 'a'..'z' -> LETTER_KEYS[c.lowercaseChar() - 'a']
            in '0'..'9' -> DIGIT_KEYS[c - '0']
            else -> error("unsupported char $c")
        }
        press(key, shift = c.isUpperCase())
    }
}

/** Matches the part with ui-sdk slot [name]. */
internal fun hasSlot(name: String): SemanticsMatcher = SemanticsMatcher.expectValue(UiSlotKey, name)

/** The `stateDescription` text of a node, or `null`. */
internal fun SemanticsNode.stateDescription(): String? = config.getOrNull(SemanticsProperties.StateDescription)

/** Fetches the node of an interaction. */
internal fun SemanticsNodeInteraction.node(): SemanticsNode = fetchSemanticsNode()

/** Asserts the node does not hold focus (also true for nodes that cannot take focus at all). */
@OptIn(ExperimentalTestApi::class)
internal fun SemanticsNodeInteraction.assertNotFocused(): SemanticsNodeInteraction =
    assert(SemanticsMatcher("is not focused") { it.config.getOrNull(SemanticsProperties.Focused) != true })
