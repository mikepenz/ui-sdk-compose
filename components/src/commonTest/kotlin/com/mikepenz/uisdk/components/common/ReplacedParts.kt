package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Drives the `render` parameters of a component's parts. A test composes the component with `parts.modifier(name)` and
 * `parts.render(name)` on every part it has, then calls [assertReplaceable].
 */
class ReplacedParts {
    private sealed interface Mode {
        /** No `render`: the shipped elements. */
        data object Shipped : Mode

        /** Every part draws an element of its own with the wiring on it. */
        data object Own : Mode

        /** The part [name] draws an element that drops the wiring, under a secret `modifier`. */
        data class Rogue(val name: String) : Mode
    }

    private var mode: Mode by mutableStateOf(Mode.Shipped)
    private val drawn = mutableSetOf<String>()

    /** Turns the own elements on or off, for tests that drive them by input. */
    var own: Boolean
        get() = mode == Mode.Own
        set(value) {
            mode = if (value) Mode.Own else Mode.Shipped
        }

    /** The `modifier` of part [name]: secret while that part is the rogue one. */
    fun modifier(name: String): Modifier = if (mode == Mode.Rogue(name)) Modifier.agentSecret() else Modifier

    /**
     * The `render` of part [name]. [element] is the element an own part draws around its content; a `Box` by default,
     * which stacks what the shipped element lays out in a row or column.
     */
    fun <S> render(
        name: String,
        element: PartRender<Unit> = { modifier, _, content -> Box(modifier) { content() } },
    ): PartRender<S>? = when (val current = mode) {
        Mode.Shipped -> null
        Mode.Own -> { wiring, _, content ->
            drawn += name
            element(wiring, Unit, content)
        }
        is Mode.Rogue -> if (current.name == name) {
            { _, _, _ -> Box(Modifier.testTag(ROGUE).size(1.dp)) }
        } else {
            { wiring, _, content -> element(wiring, Unit, content) }
        }
    }

    /**
     * Asserts for the parts [names] that with an own element which passes the wiring on the semantics tree is what it is
     * with the shipped one, and that an element which drops the wiring is still under the marks of the part's `modifier`.
     */
    @OptIn(ExperimentalTestApi::class)
    fun ComposeUiTest.assertReplaceable(vararg names: String) {
        waitForIdle()
        val shipped = dump()
        drawn.clear()
        mode = Mode.Own
        waitForIdle()
        assertEquals(shipped, dump(), "the semantics tree with own elements")
        assertEquals(names.toSet(), drawn.toSet(), "the parts drawn by the app")
        val secret = hasAnyAncestor(SemanticsMatcher.keyIsDefined(AgentSecretKey))
        for (name in names) {
            mode = Mode.Rogue(name)
            waitForIdle()
            val all = onAllNodes(hasTestTag(ROGUE), useUnmergedTree = true).fetchSemanticsNodes().size
            assertTrue(all > 0, "$name drew nothing")
            val covered = onAllNodes(hasTestTag(ROGUE) and secret, useUnmergedTree = true).fetchSemanticsNodes().size
            assertEquals(all, covered, "$name: an element outside the marks of the part")
        }
        mode = Mode.Shipped
        waitForIdle()
    }

    /** The unmerged semantics tree without ids and object identities. */
    @OptIn(ExperimentalTestApi::class)
    private fun ComposeUiTest.dump(): String = buildString {
        fun walk(node: SemanticsNode, depth: Int) {
            // `Shape` is what a clipping or drawing layer says, on whichever node it lies.
            val properties = node.config.filter { it.key.name != "Shape" }
                .map { (key, value) -> "${key.name}=${describe(value)}" }.sorted()
            // A node without a property says nothing to anyone: a `graphicsLayer` on the node of the marks makes one.
            if (properties.isNotEmpty()) append("  ".repeat(depth)).append(properties.joinToString()).append('\n')
            node.children.forEach { walk(it, if (properties.isEmpty()) depth else depth + 1) }
        }
        walk(onAllNodes(isRoot(), useUnmergedTree = true).onFirst().fetchSemanticsNode(), 0)
    }

    private fun describe(value: Any?): String = when (value) {
        is AccessibilityAction<*> -> "action(${value.label})"
        is Function<*> -> "function"
        is Iterable<*> -> value.map(::describe).toString()
        else -> value.toString().replace(HASH, "")
    }

    private companion object {
        const val ROGUE = "rogue"
        val HASH = Regex("@[0-9a-f]+")
    }
}
