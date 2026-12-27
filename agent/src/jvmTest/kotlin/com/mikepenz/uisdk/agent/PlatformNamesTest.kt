@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.AccessibilityAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.mikepenz.uisdk.components.button.Button
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.components.tooltip.TooltipType
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.layer.InertKey
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import com.mikepenz.uisdk.compose.semantics.agentHidden
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentSecret
import com.mikepenz.uisdk.core.list.ListOption
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What Compose mirrors into the DOM (web) and UIKit (iOS): every merged node with the text it says. */
private fun SemanticsNode.platformTexts(merged: Boolean = false, hideInert: Boolean = false): List<PlatformText> {
    // iOS and web have nothing of a page behind a modal in their accessibility tree.
    if (hideInert && config.getOrNull(InertKey) == true) return emptyList()
    fun SemanticsNode.said(): String? = config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(", ")
        ?: config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }

    // A clickable says all of its content, as the platform's accessibility tree does.
    fun SemanticsNode.all(): String = (listOfNotNull(said()) + children.map { it.all() }).filter { it.isNotBlank() }.joinToString(" ")
    val label = if (merged && SemanticsActions.OnClick in config) all() else said()
    val own = label?.takeIf { it.isNotBlank() }?.let { PlatformText(Rect(positionInWindow, size.toSize()), it) }
    return listOfNotNull(own) + children.flatMap { it.platformTexts(merged, hideInert) }
}

/** The registry source of iOS and web, over a real composition whose parts say nothing about themselves. */
class PlatformNamesTest {
    /** Naming copies a node: the copy stays cleared and unplaced, or what is below it would come back. */
    @Test
    fun aNamedNodeStaysClearedAndUnplaced() {
        val bounds = Rect(0f, 0f, 40f, 20f)
        val config = SemanticsConfiguration().apply {
            set(SemanticsActions.OnClick, AccessibilityAction(null) { true })
            isClearingSemantics = true
        }
        val node = AgentTreeNode(1, config, bounds, IntSize(40, 20), emptyList(), isPlaced = false)

        val named = listOf(node).namedBy(listOf(PlatformText(bounds, "Card"))).single()

        assertEquals(listOf("Card"), named.config.getOrNull(SemanticsProperties.Text)?.map { it.text })
        assertTrue(named.config.isClearingSemantics)
        assertFalse(named.isPlaced)
    }

    /** A tooltip's description lies over its trigger for screen readers only: the control inside is not called by it. */
    @Test
    fun aControlIsNotNamedAfterTheTooltipDescriptionOverIt() = runBlocking {
        val registry = AgentRegistry()
        var scene: ImageComposeScene? = null
        var time = 0L
        fun frame() {
            time += 16_000_000
            scene!!.render(time).close()
        }
        val source = object : UiSource {
            override suspend fun <T> onUi(block: () -> T): T = block()
            override fun roots(): List<AgentTreeNode> =
                registry.roots().namedBy(scene!!.semanticsOwners.flatMap { it.rootSemanticsNode.platformTexts() })
            override suspend fun awaitFrame() = frame()
        }
        val agent = UiAgent(registry = registry, source = source)
        scene = ImageComposeScene(500, 500) {
            UiAgentRoot(agent) {
                PopupHost(Modifier.fillMaxSize()) {
                    Tooltip(text = "Writes to disk", type = TooltipType.Description) {
                        // Larger than its text, so that no platform element is exactly the button.
                        TooltipTrigger(focusable = false) { Button({}, Modifier.size(120.dp, 40.dp)) { BasicText("Save") } }
                    }
                }
            }
        }
        repeat(3) { frame() }
        val seen = agent.handle("ui_snapshot", "{}").text
        assertTrue("button \"Save\"" in seen, seen)
        assertFalse("Writes to disk" in seen, seen)
        scene.close()
    }

    /** The platform merges what a clickable says, so its label must not carry what is hidden or secret inside it. */
    @Test
    fun aParentIsNotNamedAfterWhatIsHiddenOrSecretInsideIt() = runBlocking {
        val registry = AgentRegistry()
        var scene: ImageComposeScene? = null
        var time = 0L
        fun frame() {
            time += 16_000_000
            scene!!.render(time).close()
        }
        val source = object : UiSource {
            override suspend fun <T> onUi(block: () -> T): T = block()
            override fun roots(): List<AgentTreeNode> =
                registry.roots().namedBy(scene!!.semanticsOwners.flatMap { it.rootSemanticsNode.platformTexts(merged = true) })
            override suspend fun awaitFrame() = frame()
        }
        val agent = UiAgent(registry = registry, source = source)
        scene = ImageComposeScene(500, 500) {
            UiAgentRoot(agent) {
                Column {
                    Button({}) {
                        Column {
                            BasicText("Account")
                            BasicText("IBAN DE00 1234", Modifier.agentSecret())
                        }
                    }
                    Box(Modifier.clickable { }.agentLabel("Order")) {
                        Column {
                            BasicText("Order 7")
                            BasicText("card 4111", Modifier.agentHidden())
                        }
                    }
                    Button({}) {
                        Column {
                            BasicText("Profile")
                            Column(Modifier.agentHidden()) { BasicText("ssn 078-05") }
                        }
                    }
                }
            }
        }
        try {
            frame()
            val seen = listOf(agent.handle("ui_snapshot", "{}"), agent.handle("ui_query", "{}"), agent.handle("ui_query", "{\"kind\":\"text\"}"))
                .joinToString("\n") { it.text }
            for (word in listOf("IBAN", "4111", "078-05")) assertFalse(word in seen, seen)
            assertTrue("button \"Account\"" in seen, seen)
            assertTrue("button \"Profile\"" in seen, seen)
        } finally {
            scene.close()
        }
    }

    @Test
    fun partsDrawnByTheAppAreNamedFromThePlatformTree() = runBlocking {
        var saved by mutableStateOf(0)
        var picked by mutableStateOf(listOf<String>())
        val registry = AgentRegistry()
        var scene: ImageComposeScene? = null
        var time = 0L
        fun frame() {
            time += 16_000_000
            scene!!.render(time).close()
        }
        val source = object : UiSource {
            override suspend fun <T> onUi(block: () -> T): T = block()
            override fun roots(): List<AgentTreeNode> =
                registry.roots().namedBy(scene!!.semanticsOwners.flatMap { it.rootSemanticsNode.platformTexts() })
            override suspend fun awaitFrame() = frame()
        }
        val agent = UiAgent(registry = registry, source = source)
        scene = ImageComposeScene(500, 500) {
            UiAgentRoot(agent) {
                PopupHost(Modifier.fillMaxSize()) {
                    Column {
                        Button({ saved++ }) { BasicText("Save draft") }
                        Select(items = listOf(ListOption("a", "Apple"), ListOption("b", "Banana")), value = Controlled(picked.firstOrNull()), onValueChange = { v, _ -> picked = listOfNotNull(v) }) {
                            SelectTrigger { BasicText("Fruit") }
                            SelectContent { SelectList { option -> SelectItem(option.value) { SelectItemText { BasicText(it.text) } } } }
                        }
                        Dialog {
                            DialogTrigger { BasicText("More") }
                            DialogContent {
                                Column {
                                    DialogTitle { BasicText("Advanced options") }
                                    DialogClose { BasicText("Done") }
                                }
                            }
                        }
                        Button({}, Modifier.agentSecret()) { BasicText("4111 1111") }
                    }
                }
            }
        }
        try {
            frame()
            val first = agent.handle("ui_snapshot", "{}").text
            assertTrue("button \"Save draft\"" in first, first)
            assertTrue("button \"More\"" in first, first)
            assertFalse("4111" in first, first)

            val reply = agent.handle(
                "ui_act",
                """{"steps":[{"on":"Save draft","do":"click"},{"on":"Fruit","do":"set","value":"Banana"},{"on":"More","do":"click"}]}""",
            ).text
            assertEquals(1, saved, reply)
            assertEquals(listOf("b"), picked, reply)
            assertTrue("dialog \"Advanced options\"" in reply, reply)
            assertTrue("button \"Done\"" in reply, reply)
        } finally {
            scene.close()
        }
    }

    /** A part named by app text keeps that name while the platform tree has nothing of it. */
    @Test
    fun aPageBehindAModalKeepsItsNames() = runBlocking {
        val registry = AgentRegistry()
        var scene: ImageComposeScene? = null
        var time = 0L
        fun frame() {
            time += 16_000_000
            scene!!.render(time).close()
        }
        val known = KnownNames()
        val source = object : UiSource {
            override suspend fun <T> onUi(block: () -> T): T = block()
            override fun roots(): List<AgentTreeNode> = registry.roots().namedBy(
                scene!!.semanticsOwners.flatMap { it.rootSemanticsNode.platformTexts(merged = true, hideInert = true) },
                known,
            )
            override suspend fun awaitFrame() = frame()
        }
        val agent = UiAgent(registry = registry, source = source)
        scene = ImageComposeScene(500, 500) {
            UiAgentRoot(agent) {
                PopupHost(Modifier.fillMaxSize()) {
                    Column {
                        Button({}) { BasicText("Save draft") }
                        Dialog {
                            DialogTrigger { BasicText("More") }
                            DialogContent { DialogClose { BasicText("Done") } }
                        }
                    }
                }
            }
        }
        try {
            frame()
            val first = agent.handle("ui_snapshot", "{}").text
            assertTrue("button \"Save draft\"" in first, first)
            val opened = agent.handle("ui_act", """{"steps":[{"on":"More","do":"click"}]}""").text
            assertFalse("Save draft" in opened, opened)
            val refused = agent.handle("ui_act", """{"steps":[{"on":"Save draft","do":"click"}]}""").text
            assertTrue("behind" in refused, refused)
            val closed = agent.handle("ui_act", """{"steps":[{"on":"Done","do":"click"}]}""").text
            assertFalse("Save draft" in closed, closed)
            val again = agent.handle("ui_snapshot", "{}").text
            assertTrue("button \"Save draft\"" in again, again)
        } finally {
            scene.close()
        }
    }
}
