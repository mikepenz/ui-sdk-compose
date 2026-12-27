@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.agent.protocol.AgentReply
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import com.mikepenz.uisdk.compose.semantics.agentLabel
import kotlinx.coroutines.test.TestResult

/** Where a test's agent reads from: the semantics tree (desktop, Android) or the registry (iOS, web). */
enum class Via { Semantics, Registry }

/** The app's own labelling where the registry cannot read a part's text. */
fun Modifier.named(via: Via, label: String): Modifier = if (via == Via.Registry) agentLabel(label) else this

private class TestSource(private val test: ComposeUiTest, private val via: Via, private val registry: AgentRegistry) : UiSource {
    private var semantics: List<SemanticsNode> = emptyList()

    override suspend fun <T> onUi(block: () -> T): T = test.runOnUiThread(block)

    override fun roots(): List<AgentTreeNode> = when (via) {
        Via.Semantics -> semantics.map { it.toAgentTreeNode() }
        Via.Registry -> registry.roots()
    }

    override suspend fun awaitFrame() {
        test.mainClock.advanceTimeByFrame()
        refresh()
    }

    fun refresh() {
        test.waitForIdle()
        if (via == Via.Semantics) semantics = test.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
    }
}

class AgentHarness internal constructor(val test: ComposeUiTest, val agent: UiAgent) {
    suspend fun call(tool: String, arguments: String = "{}"): AgentReply = agent.handle(tool, arguments)

    suspend fun snapshot(arguments: String = "{}"): String = call("ui_snapshot", arguments).also { check(!it.isError) { it.text } }.text

    suspend fun query(arguments: String): String = call("ui_query", arguments).text

    /** Runs steps given as `"on" to "do"` with an optional value written as JSON. */
    suspend fun act(vararg steps: String): AgentReply = call("ui_act", "{\"steps\":[${steps.joinToString(",")}]}")

    /** [act], failing the test unless every step succeeded. */
    suspend fun ok(vararg steps: String): String = act(*steps).also { check(!it.isError) { it.text + "\n--- screen ---\n" + snapshot() } }.text

    /** The ref of the only snapshot line containing all of [needles]. */
    suspend fun ref(vararg needles: String): String {
        val lines = snapshot().lines().filter { line -> needles.all { it in line } }
        check(lines.size == 1) { "${needles.toList()} matched $lines in\n${snapshot()}" }
        return lines.single().trim().substringBefore(' ')
    }
}

fun step(on: String, verb: String, value: String? = null): String =
    "{\"on\":\"$on\",\"do\":\"$verb\"" + (value?.let { ",\"value\":$it" } ?: "") + "}"

fun click(on: String): String = step(on, "click")

fun set(on: String, value: String): String = step(on, "set", value)

/** A JSON string literal. */
fun str(value: String): String = "\"$value\""

private fun agentFor(test: ComposeUiTest, via: Via, policy: AgentPolicy): Pair<TestSource, UiAgent> {
    val registry = AgentRegistry()
    val source = TestSource(test, via, registry)
    return source to UiAgent(policy, registry, source)
}

@Composable
private fun AgentScreen(agent: UiAgent, content: @Composable () -> Unit) {
    UiAgentRoot(agent) { PopupHost(Modifier.fillMaxSize()) { content() } }
}

/**
 * Composes [content] the way an app does (`UiAgentRoot` around a `PopupHost`) and runs [block] against its agent.
 *
 * A test has to return this: on web it is over before [block] has run, so a second one in the same test, or one whose
 * result is dropped, checks nothing. [agentScenes] takes several screens.
 */
fun agentTest(
    via: Via,
    policy: AgentPolicy = AgentPolicy(),
    content: @Composable () -> Unit,
    block: suspend AgentHarness.() -> Unit,
): TestResult = runComposeUiTest {
    val (source, agent) = agentFor(this, via, policy)
    setContent { AgentScreen(agent, content) }
    source.refresh()
    AgentHarness(this, agent).block()
}

/** Screens composed one after another in one test, each afresh and with an agent of its own. */
class AgentScenes internal constructor(private val test: ComposeUiTest) {
    private var number by mutableStateOf(0)
    private var screen: @Composable () -> Unit = {}

    @Composable
    internal fun Current() {
        key(number) { screen() }
    }

    /** What [agentTest] does, in place of the screen before. */
    suspend fun scene(
        via: Via,
        policy: AgentPolicy = AgentPolicy(),
        content: @Composable () -> Unit,
        block: suspend AgentHarness.() -> Unit,
    ) {
        val (source, agent) = agentFor(test, via, policy)
        test.mainClock.autoAdvance = true
        test.runOnUiThread {
            screen = { AgentScreen(agent, content) }
            number++
        }
        source.refresh()
        AgentHarness(test, agent).block()
    }
}

/** [agentTest] for a test with more than one screen. */
fun agentScenes(block: suspend AgentScenes.() -> Unit): TestResult = runComposeUiTest {
    val scenes = AgentScenes(this)
    setContent { scenes.Current() }
    scenes.block()
}
