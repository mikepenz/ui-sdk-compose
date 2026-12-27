package com.mikepenz.uisdk.testing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeysDown

/**
 * What every check is built from: the problems found so far, and real keys, focus and pointer input on elements of the
 * semantics tree. It knows elements only by their semantics, never by how they got them, so a part whose behavior came
 * from a behavior modifier is checked exactly like one that declared everything itself.
 */
@OptIn(ExperimentalTestApi::class)
internal class PatternCheck(
    val test: ComposeUiTest,
    private val rootQuery: SemanticsNodeInteraction,
    private val title: String,
) {
    private val problems = linkedSetOf<String>()

    /** Ends the check when the rest would mean nothing, like after focus is lost. */
    private class Stopped : RuntimeException()

    fun problem(rule: String) {
        problems.add(rule)
    }

    fun problem(node: UiNode?, rule: String) {
        problem(if (node == null) rule else "${node.describe()}: $rule")
    }

    fun problem(subject: String, rule: String) {
        problem("$subject: $rule")
    }

    /**
     * [what] could not be verified for [subject]. It is part of the error like any problem: a check never passes what it
     * did not see.
     */
    fun notVerified(subject: String, what: String, fix: String) {
        problem(subject, "$what NOT VERIFIED: $fix")
    }

    /**
     * Runs [action] and returns how often [count] says the press fired during it. With nothing counting, a change in
     * the semantics does not say how often a press fired: that is reported as `press NOT VERIFIED`.
     */
    fun countPresses(subject: String, count: (() -> Int)?, action: () -> Unit): Int? {
        if (count == null) {
            action()
            notVerified(subject, "press", "nothing counts how often it fired")
            return null
        }
        val before = test.runOnIdle { count() }
        action()
        return test.runOnIdle { count() } - before
    }

    fun stop(): Nothing = throw Stopped()

    fun stop(node: UiNode?, rule: String): Nothing {
        problem(node, rule)
        stop()
    }

    // --- reading ---

    fun tree(): UiTree {
        test.waitForIdle()
        return UiTree.read(test)
    }

    /** The node with [id] now, or null when it is gone. */
    fun node(id: Int): UiNode? = tree().node(id)

    /** The node with [id] now; a key or press that removed it ends the check. */
    fun require(id: Int, was: String): UiNode = node(id) ?: stop(null, "$was: left the tree while it was checked")

    /** [tree] with what a screen reader does not get in it, like the page behind a modal popup. */
    fun everything(): UiTree {
        test.waitForIdle()
        return UiTree.read(test, everything = true)
    }

    /** The element the caller passed, in [tree], or null when it matches nothing anymore. */
    fun rootIn(tree: UiTree): UiNode? {
        val id = try {
            rootQuery.fetchSemanticsNode().id
        } catch (_: AssertionError) {
            return null
        }
        return tree.node(id)
    }

    fun root(tree: UiTree = tree()): UiNode = rootIn(tree) ?: stop(null, NO_ROOT)

    /** The root and everything below it. */
    fun scope(tree: UiTree = tree()): List<UiNode> = root(tree).subtree()

    fun focused(): UiNode? = tree().focused

    /** Whether focus is on [id] or inside it. */
    fun hasFocus(id: Int): Boolean = focused()?.isWithin(id) == true

    // --- input ---

    private fun interaction(id: Int): SemanticsNodeInteraction =
        test.onNode(SemanticsMatcher("has id $id") { it.id == id }, useUnmergedTree = true)

    /** Presses [key] on whatever has focus. */
    fun press(key: Key, shift: Boolean = false) {
        val tree = tree()
        val window = tree.focused?.selfAndAncestors()?.last() ?: tree.roots.first()
        interaction(window.id).performKeyInput {
            if (shift) withKeysDown(listOf(Key.ShiftLeft)) { pressKey(key) } else pressKey(key)
        }
        test.waitForIdle()
    }

    /** [press] for a key that must not lose focus. */
    fun pressKeepingFocus(key: Key, shift: Boolean = false) {
        val before = focused()
        press(key, shift)
        if (focused() == null) {
            stop(before, "after ${keyName(key, shift)}, nothing has focus; a key never loses focus")
        }
    }

    /** Asks [id] to take focus; true when it, or something inside it, has focus then. */
    fun requestFocus(id: Int): Boolean {
        val node = node(id) ?: return false
        val target = node.subtree().firstOrNull { it.focusable } ?: return false
        interaction(target.id).performSemanticsAction(SemanticsActions.RequestFocus)
        test.waitForIdle()
        return hasFocus(id)
    }

    /** Puts the mouse on the middle of [id] and keeps its button down. */
    fun mouseDown(id: Int) {
        interaction(id).performMouseInput {
            moveTo(center)
            press()
        }
    }

    /** Lets the button go where it is, also when what it went down on has left the tree. */
    fun mouseUp() {
        val window = tree().roots.first()
        interaction(window.id).performMouseInput {
            release()
            exit()
        }
    }

    /** Holds [key] down on [id]; [keyUp] lets it go. */
    fun keyDown(id: Int, key: Key) {
        interaction(id).performKeyInput { keyDown(key) }
    }

    fun keyUp(key: Key) {
        val tree = tree()
        val window = tree.focused?.selfAndAncestors()?.last() ?: tree.roots.first()
        interaction(window.id).performKeyInput { keyUp(key) }
    }

    /** Runs [action] with the clock standing still, so that it moves only as [action] says. */
    fun <T> timed(action: () -> T): T {
        val autoAdvance = test.mainClock.autoAdvance
        test.mainClock.autoAdvance = false
        try {
            return action()
        } finally {
            test.mainClock.autoAdvance = autoAdvance
        }
    }

    /** Moves the clock [millis] on, and a frame more for what that started. */
    fun advance(millis: Long = 0) {
        if (millis > 0) test.mainClock.advanceTimeBy(millis)
        test.mainClock.advanceTimeByFrame()
    }

    /** Clicks the middle of [id] with a mouse and moves the pointer away again. */
    fun click(id: Int): Boolean {
        val node = node(id) ?: return false
        if (node.width == 0 || node.height == 0) {
            problem(node, "has no size, so a pointer cannot reach it; give the part a size in the test")
            return false
        }
        return try {
            interaction(id).performMouseInput {
                moveTo(center)
                click()
                exit()
            }
            test.waitForIdle()
            true
        } catch (error: AssertionError) {
            problem(node, "a pointer cannot click it: ${error.message?.lineSequence()?.first()}")
            false
        }
    }

    /** Runs a semantics action (expand, set progress) the way an assistive technology would. */
    fun <T> act(action: () -> T): T {
        val result = test.runOnIdle { action() }
        test.waitForIdle()
        return result
    }

    /**
     * The ids of the elements Tab visits from the focused one until it comes around. The focused one is among them only
     * when Tab comes back to it, and then focus ends where it was.
     */
    fun tabCycle(): List<Int> {
        val start = focused()?.id ?: return emptyList()
        val visited = mutableListOf<Int>()
        for (step in 0 until MAX_TAB_STOPS) {
            press(Key.Tab)
            val now = focused()?.id ?: continue
            if (now == start) {
                visited.add(0, start)
                break
            }
            // Around a cycle that leaves the start out.
            if (now in visited) break
            visited.add(now)
        }
        return visited
    }

    // --- running ---

    /**
     * Runs [checks], puts focus back and throws one error listing every problem. With [hidden], the root may be one a
     * screen reader does not get now, as behind a modal popup.
     */
    fun run(hidden: Boolean = false, checks: PatternCheck.() -> Unit) {
        val autoAdvance = test.mainClock.autoAdvance
        test.mainClock.autoAdvance = true
        try {
            val before = tree()
            val focusBefore = before.focused?.id
            if (rootIn(if (hidden) everything() else before) == null) {
                problem(NO_ROOT)
            } else {
                try {
                    checks()
                } catch (_: Stopped) {
                    // The problem that ended it is recorded.
                } catch (error: AssertionError) {
                    problem("the check could not go on: ${error.message?.lineSequence()?.take(2)?.joinToString(" ")}")
                }
                if (focusBefore != null && !hasFocus(focusBefore)) requestFocus(focusBefore)
            }
        } finally {
            test.mainClock.autoAdvance = autoAdvance
        }
        if (problems.isNotEmpty()) {
            val count = if (problems.size == 1) "1 problem" else "${problems.size} problems"
            throw AssertionError("$title found $count:\n" + problems.joinToString("\n") { "- $it" })
        }
    }

    private companion object {
        const val MAX_TAB_STOPS = 100
    }
}

private const val NO_ROOT = "the root matches no element a screen reader gets (a modal popup hides the page behind it)"

internal fun keyName(key: Key, shift: Boolean = false): String {
    val name = when (key) {
        Key.DirectionUp -> "ArrowUp"
        Key.DirectionDown -> "ArrowDown"
        Key.DirectionLeft -> "ArrowLeft"
        Key.DirectionRight -> "ArrowRight"
        Key.MoveHome -> "Home"
        Key.MoveEnd -> "End"
        Key.PageUp -> "PageUp"
        Key.PageDown -> "PageDown"
        Key.Spacebar -> "Space"
        Key.Enter -> "Enter"
        Key.Escape -> "Escape"
        Key.Tab -> "Tab"
        else -> key.toString()
    }
    return if (shift) "Shift+$name" else name
}
