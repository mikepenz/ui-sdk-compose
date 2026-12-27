package com.mikepenz.uisdk.testing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.LayoutDirection

/**
 * Checks that the horizontal arrows follow the reading direction: in right to left, ArrowLeft does what ArrowRight does
 * in left to right, and the other way around. [content] is mounted fresh for each comparison, Tab moves into it, and
 * focus and semantics state after the arrow are compared. It also fails when ArrowRight changes nothing left to right,
 * since there is nothing to compare. Throws one [AssertionError] listing every problem.
 *
 * It calls `setContent` itself, so call it once per test and set no other content. Create the widget's state inside
 * [content] (`remember`), so every mount starts the same.
 */
@OptIn(ExperimentalTestApi::class)
public fun ComposeUiTest.checkDirection(content: @Composable () -> Unit) {
    var direction by mutableStateOf(LayoutDirection.Ltr)
    var mount by mutableStateOf(0)
    setContent {
        CompositionLocalProvider(LocalLayoutDirection provides direction) {
            key(mount) { content() }
        }
    }

    fun outcome(): Outcome {
        waitForIdle()
        val tree = UiTree.read(this)
        val focused = tree.focused
        return Outcome(
            focus = focused?.let { "${it.describe()} (element ${tree.all.indexOfFirst { node -> node.id == it.id }})" } ?: "nothing",
            state = tree.all.map { node -> node.stateLine().let { if (it.isEmpty()) "" else "${node.describe()}: $it" } },
        )
    }

    fun press(key: Key) {
        onAllNodes(isRoot(), useUnmergedTree = true).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    /** A fresh mount in [to], tabbed into: the outcome before and after [key]. */
    fun run(to: LayoutDirection, key: Key): Pair<Outcome, Outcome> {
        runOnUiThread {
            direction = to
            mount++
        }
        waitForIdle()
        if (UiTree.read(this).focused == null) press(Key.Tab)
        val tree = UiTree.read(this)
        if (tree.focused == null) {
            tree.all.firstOrNull { it.focusable && !it.disabled }?.let { first ->
                onNode(SemanticsMatcher("has id ${first.id}") { it.id == first.id }, useUnmergedTree = true)
                    .performSemanticsAction(SemanticsActions.RequestFocus)
            }
        }
        val start = outcome()
        press(key)
        return start to outcome()
    }

    val problems = mutableListOf<String>()
    for ((forward, mirrored) in listOf(Key.DirectionRight to Key.DirectionLeft, Key.DirectionLeft to Key.DirectionRight)) {
        val (start, ltr) = run(LayoutDirection.Ltr, forward)
        if (forward == Key.DirectionRight && start == ltr) {
            problems.add("ArrowRight changes nothing left to right, so there is no direction to check")
            break
        }
        val rtl = run(LayoutDirection.Rtl, mirrored).second
        if (rtl.focus != ltr.focus) {
            problems.add(
                "${keyName(mirrored)} right to left focuses ${rtl.focus}, where ${keyName(forward)} left to right focuses ${ltr.focus}",
            )
        }
        if (rtl.state != ltr.state) {
            val at = ltr.state.indices.firstOrNull { ltr.state[it] != rtl.state.getOrNull(it) } ?: ltr.state.size
            problems.add(
                "${keyName(mirrored)} right to left leaves \"${rtl.state.getOrNull(at)}\", where ${keyName(forward)} " +
                    "left to right leaves \"${ltr.state.getOrNull(at)}\"",
            )
        }
    }
    if (problems.isNotEmpty()) {
        val count = if (problems.size == 1) "1 problem" else "${problems.size} problems"
        throw AssertionError("checkDirection found $count:\n" + problems.joinToString("\n") { "- $it" })
    }
}

private data class Outcome(val focus: String, val state: List<String>)
