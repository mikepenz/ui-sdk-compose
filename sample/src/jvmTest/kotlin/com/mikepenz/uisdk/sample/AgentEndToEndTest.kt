@file:OptIn(androidx.compose.ui.InternalComposeUiApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.mikepenz.uisdk.sample

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.awt.ComposeWindow
import com.mikepenz.uisdk.agent.AgentPolicy
import com.mikepenz.uisdk.agent.UiAgent
import com.mikepenz.uisdk.agent.UiAgentRoot
import com.mikepenz.uisdk.agent.UiSource
import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.protocol.serveAgentHost
import com.mikepenz.uisdk.agent.toAgentTreeNode
import com.mikepenz.uisdk.compose.semantics.AgentTreeNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.awt.GraphicsEnvironment
import java.awt.Window
import java.net.ServerSocket
import java.nio.file.Path
import java.security.SecureRandom
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val TITLE = "Ship agent bridge"

/** The agent host as its own process, spoken to the way an agent client does: MCP on stdio. */
private class HostProcess(port: Int, token: String) : AutoCloseable {
    private val process: Process = ProcessBuilder(
        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        "-jar",
        checkNotNull(System.getProperty("uisdk.agentHostJar")) { "run this test through Gradle" },
        "--port",
        port.toString(),
        "--wait",
        "30",
    ).apply { environment()["UI_SDK_AGENT_TOKEN"] = token }.redirectError(ProcessBuilder.Redirect.INHERIT).start()

    private val input = process.outputStream.bufferedWriter()
    private val output = process.inputStream.bufferedReader()
    private var id = 0

    fun request(method: String, params: JsonObject): JsonObject {
        val request = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", ++id)
            put("method", method)
            put("params", params)
        }
        input.write("$request\n")
        input.flush()
        val line = checkNotNull(output.readLine()) { "the host ended" }
        return Json.parseToJsonElement(line).jsonObject.getValue("result").jsonObject
    }

    override fun close() {
        input.close()
        if (!process.waitFor(10, TimeUnit.SECONDS)) process.destroyForcibly()
    }
}

/** A tool call, failing the test when its success is not [error]'s opposite. */
private fun HostProcess.tool(name: String, arguments: JsonObject = JsonObject(emptyMap()), error: Boolean = false): String {
    val result = request(
        "tools/call",
        buildJsonObject {
            put("name", name)
            put("arguments", arguments)
        },
    )
    val text = result.getValue("content").jsonArray.single().jsonObject.getValue("text").jsonPrimitive.content
    assertEquals(error, result.getValue("isError").jsonPrimitive.boolean, text)
    return text
}

/** `ui_act` with steps of `on`, `do` and optionally a value. */
private fun HostProcess.act(vararg steps: List<String>): String {
    val text = tool(
        "ui_act",
        buildJsonObject {
            putJsonArray("steps") {
                for (step in steps) {
                    addJsonObject {
                        put("on", step[0])
                        put("do", step[1])
                        step.getOrNull(2)?.let { put("value", it) }
                    }
                }
            }
        },
    )
    assertTrue(text.startsWith("ok ${steps.size}/${steps.size}"), text)
    return text
}

/** A `ui_act` of one click that has to fail; returns the reply. */
private fun HostProcess.refused(on: String): String = tool(
    "ui_act",
    buildJsonObject {
        putJsonArray("steps") {
            addJsonObject {
                put("on", on)
                put("do", "click")
            }
        }
    },
    error = true,
)

/**
 * The task of `scripts/agent-e2e.py`, checked against the app's state. [refusal] is how the confirm-marked Delete is turned
 * down: without a policy, or by the app's.
 */
private fun drive(host: HostProcess, vm: TasksViewModel, refusal: String) {
    host.request("initialize", buildJsonObject { putJsonObject("capabilities") {} })
    val tools = host.request("tools/list", JsonObject(emptyMap())).getValue("tools").jsonArray
    assertEquals(setOf("ui_snapshot", "ui_act", "ui_query"), tools.map { it.jsonObject.getValue("name").jsonPrimitive.content }.toSet())

    val first = host.tool("ui_snapshot")
    assertTrue("button \"New task\"" in first, first)
    assertTrue(first.length < 1_000, "a snapshot of ${first.length} characters:\n$first")

    val created = host.act(listOf("New task", "click"), listOf("New task > Title", "set", TITLE), listOf("Create", "click"))
    val task = vm.tasks.first()
    assertEquals(TITLE, task.title, created)

    host.act(listOf("Priority", "set", "High"), listOf("Urgent", "set", "true"), listOf("Notes", "set", "Created by an agent"))
    assertEquals(Triple("high", true, "Created by an agent"), vm.tasks.first().let { Triple(it.priority, it.urgent, it.notes) })

    host.act(listOf("Priority", "open"))
    val options = host.tool("ui_query", buildJsonObject { put("within", "Priority") })
    assertTrue("option \"Critical\"" in options, options)
    host.act(listOf("Priority", "close"))

    val dialog = host.act(listOf("Actions for $TITLE > Delete…", "click"))
    assertTrue("alertdialog \"Delete 1 task?\"" in dialog, dialog)
    assertEquals(listOf(task.id), vm.confirmDelete)
    val guarded = host.refused("Delete")
    assertTrue("$refusal: \"Deletes the selected tasks\"" in guarded, guarded)
    assertEquals(listOf(task.id), vm.confirmDelete)
    host.act(listOf("Cancel", "click"))
    assertEquals(null, vm.confirmDelete)
    assertTrue(vm.tasks.any { it.title == TITLE })

    // A closed menu composes no items: these are the ones the sample declares on its trigger.
    val item = host.tool("ui_query", buildJsonObject { put("text", "Edit details") })
    assertTrue("menu \"Actions for $TITLE > Edit details\"" in item, item)

    val palette = host.act(listOf("Command palette", "click"))
    assertTrue(vm.paletteOpen, palette)
    val closed = host.act(listOf("Command palette", "close"))
    assertFalse(vm.paletteOpen, closed)

    val settings = host.act(listOf("Settings", "click"), listOf("Dark theme", "toggle"), listOf("Density", "set", "Compact"))
    assertEquals(Screen.Settings, vm.screen, settings)
    assertTrue(vm.dark, settings)
    assertEquals("compact", vm.settings.density, settings)

    val unknown = host.refused("Launch rockets")
    assertTrue("nothing is called" in unknown, unknown)
}

private fun freePort(): Int = ServerSocket(0).use { it.localPort }

private fun newToken(): String = ByteArray(32).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }

/** The whole chain: MCP on stdio, the host's process, a loopback socket, the app's connection, the composed sample. */
class AgentEndToEndTest {
    /** Headless: an offscreen scene, whose semantics a [UiSource] of its own reads. */
    @Test
    fun anAgentClientDrivesTheSample() {
        val thread = Executors.newSingleThreadExecutor()
        val ui = thread.asCoroutineDispatcher()
        val port = freePort()
        val token = newToken()
        val vm = TasksViewModel()
        var approve = false
        var time = 0L
        var scene: ImageComposeScene? = null
        fun frame() {
            time += 16_000_000
            scene!!.render(time).close()
        }
        val agent = UiAgent(
            // What a person would answer in the app's own dialog.
            policy = AgentPolicy(allow = { step -> step.confirm == null || approve }),
            source = object : UiSource {
                override suspend fun <T> onUi(block: () -> T): T = withContext(ui) { block() }
                override fun roots(): List<AgentTreeNode> =
                    scene!!.semanticsOwners.map { it.unmergedRootSemanticsNode.toAgentTreeNode() }
                override suspend fun awaitFrame() {
                    withContext(ui) { frame() }
                    delay(1)
                }
            },
        )
        val app = CoroutineScope(ui)
        try {
            runBlocking(ui) {
                scene = ImageComposeScene(1100, 800) { UiAgentRoot(agent) { SampleApp(vm) } }
                repeat(5) { frame() }
            }
            val connection = app.launch { serveAgentHost(AgentEndpoint(token = token, port = port), "quill-tasks", agent) }
            HostProcess(port, token).use { host ->
                drive(host, vm, refusal = "not approved")
                // The same press once the policy approves it.
                approve = true
                host.act(listOf("Tasks", "click"), listOf("Actions for $TITLE > Delete…", "click"), listOf("Delete", "click"))
                assertTrue(vm.tasks.none { it.title == TITLE })
            }
            runBlocking { connection.cancelAndJoin() }
        } finally {
            runBlocking(ui) { scene?.close() }
            thread.shutdown()
        }
    }

    /** What `./gradlew :sample:run` does with a token: a real window and the default source. Skipped without a display. */
    @Test
    fun anAgentClientDrivesTheSampleWindow() {
        if (GraphicsEnvironment.isHeadless()) return
        val port = freePort()
        val token = newToken()
        val vm = TasksViewModel()
        var window: ComposeWindow? = null
        SwingUtilities.invokeAndWait {
            window = ComposeWindow().apply {
                type = Window.Type.UTILITY
                // macOS moves a decorated window back onto the screen, where a person's click selects a task.
                isUndecorated = true
                focusableWindowState = false
                setSize(1100, 800)
                setLocation(-4000, -4000)
                setContent { AgentSample(AgentEndpoint(token, port = port)) { SampleApp(vm) } }
                isVisible = true
            }
        }
        try {
            HostProcess(port, token).use { drive(it, vm, refusal = "needs a person") }
        } finally {
            SwingUtilities.invokeAndWait { window?.dispose() }
        }
    }
}
