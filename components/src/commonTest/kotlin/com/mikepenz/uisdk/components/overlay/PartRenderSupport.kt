package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.semantics.AgentItem
import com.mikepenz.uisdk.compose.semantics.AgentOpensKey
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An element of the app that takes the wiring and adds nothing. */
fun <S> passThrough(): PartRender<S> = { wiring, _, content -> Box(wiring) { content() } }

/** An element of the app that drops the wiring and draws a button of its own. */
fun <S> rogue(tag: String = "rogue"): PartRender<S> = { _, _, _ -> Box(Modifier.testTag(tag).press {}.size(20.dp)) }

/** An element of the app with a test tag, the part otherwise. */
fun <S> tagged(tag: String): PartRender<S> = { wiring, _, content -> Box(wiring.testTag(tag)) { content() } }

fun inside(key: androidx.compose.ui.semantics.SemanticsPropertyKey<*>): SemanticsMatcher =
    hasAnyAncestor(SemanticsMatcher.keyIsDefined(key))

private val IDENTITY = Regex("@[0-9a-f]+")

private fun describe(value: Any?): String = when (value) {
    is AccessibilityAction<*> -> "action(${value.label})"
    is AgentItem -> "${value.value}:${value.label}:${value.disabled}:${value.selected}:${value.path}:${value.confirm}"
    is List<*> -> value.joinToString(prefix = "[", postfix = "]") { describe(it) }
    else -> value.toString().replace(IDENTITY, "")
}

/**
 * Every node that says something, in tree order, with where it is: what a screen reader and an agent are given. Identities
 * of objects are left out, as are focus (switching the elements moves it) and which popups an element opens (a part with a
 * `render` says so on two nodes).
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.semanticsDump(): List<String> {
    val lines = mutableListOf<String>()
    fun visit(node: SemanticsNode) {
        val entries = node.config
            .filter { it.key != AgentOpensKey && it.key != SemanticsProperties.Focused }
            .map { (key, value) ->
                @Suppress("UNCHECKED_CAST")
                val shown = if (key.name == "UiSdkAgentItems") (value as () -> List<AgentItem>)() else value
                "${key.name}=${describe(shown)}"
            }
            .sorted()
        if (entries.isNotEmpty()) lines += "${node.boundsInRoot} $entries"
        node.children.forEach(::visit)
    }
    onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().forEach(::visit)
    return lines
}

/**
 * Composes [content] without and then with the app's elements (`rendered`), which pass everything through, and expects
 * the semantics tree to be the same: [slots] parts have to be on screen.
 */
@OptIn(ExperimentalTestApi::class)
fun assertPassThroughChangesNothing(vararg slots: String, content: @Composable (rendered: Boolean) -> Unit) = runComposeUiTest {
    var rendered by mutableStateOf(false)
    setContent { content(rendered) }
    waitForIdle()
    val without = semanticsDump()
    for (slot in slots) assertTrue(without.any { "UiSlot=$slot," in it || "UiSlot=$slot]" in it }, "no $slot in $without")
    rendered = true
    waitForIdle()
    assertEquals(without.joinToString("\n"), semanticsDump().joinToString("\n"))
}

/** The [SemanticsNode] with [key] that contains the node matched by [matcher], or `null`. */
fun <T> SemanticsNode.inherited(key: androidx.compose.ui.semantics.SemanticsPropertyKey<T>): T? =
    generateSequence(this) { it.parent }.firstNotNullOfOrNull { it.config.getOrNull(key) }
