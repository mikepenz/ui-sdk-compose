package com.mikepenz.uisdk.agent.host

import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.channels.Channels
import java.nio.channels.Pipe
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** An MCP client on pipes, as an agent client talks to the process. */
private class Client(scope: CoroutineScope, hub: AgentHub) {
    // Not java.io's piped streams: those break when the thread that used an end has gone.
    private val toServer = Pipe.open()
    private val fromServer = Pipe.open()
    private val requests = Channels.newOutputStream(toServer.sink())
    private val reader = Channels.newInputStream(fromServer.source()).bufferedReader()
    private val server = scope.async(Dispatchers.IO) {
        Channels.newOutputStream(fromServer.sink()).use { output ->
            McpServer(Channels.newInputStream(toServer.source()), output, "1.2.3") { app, tool, arguments ->
                hub.call(app, tool, arguments, 10.seconds, 10.seconds)
            }.run()
        }
    }

    fun send(line: String) {
        requests.write("$line\n".encodeToByteArray())
        requests.flush()
    }

    suspend fun receive(): JsonObject? = withContext(Dispatchers.IO) {
        reader.readLine()?.let { Json.parseToJsonElement(it).jsonObject }
    }

    suspend fun end() {
        close()
        server.await()
    }

    fun close() {
        requests.close()
    }
}

/** Closes the server's input even when [block] fails: a server blocked on it would never let the test end. */
private suspend fun CoroutineScope.withClient(hub: AgentHub, block: suspend (Client) -> Unit) {
    val client = Client(this, hub)
    try {
        block(client)
        client.end()
    } finally {
        client.close()
    }
}

private fun JsonObject.result(): JsonObject = getValue("result").jsonObject

private fun JsonObject.text(): String =
    result().getValue("content").jsonArray.single().jsonObject.getValue("text").jsonPrimitive.content

private fun JsonObject.failed(): Boolean = result().getValue("isError").jsonPrimitive.content.toBoolean()

private fun JsonObject.errorCode(): Int = getValue("error").jsonObject.getValue("code").jsonPrimitive.int

class McpServerTest {
    @Test
    fun handshakeListAndCall() = socketTest {
        hub().use { hub ->
            withClient(hub) { client ->
                client.send(
                    """{"jsonrpc":"2.0","id":0,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},""" +
                        """"clientInfo":{"name":"test","version":"1"}}}""",
                )
                val initialized = checkNotNull(client.receive()).result()
                assertEquals("2025-06-18", initialized.getValue("protocolVersion").jsonPrimitive.content)
                assertTrue("tools" in initialized.getValue("capabilities").jsonObject)
                assertEquals("1.2.3", initialized.getValue("serverInfo").jsonObject.getValue("version").jsonPrimitive.content)
                client.send("""{"jsonrpc":"2.0","method":"notifications/initialized"}""")

                client.send("""{"jsonrpc":"2.0","id":"p","method":"ping"}""")
                val pong = checkNotNull(client.receive())
                assertEquals("p", pong.getValue("id").jsonPrimitive.content, "the notification got no response")
                assertEquals(JsonObject(emptyMap()), pong.result())

                // Listed without any app.
                client.send("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}""")
                val tools = checkNotNull(client.receive()).result().getValue("tools").jsonArray.map { it.jsonObject }
                assertContentEquals(listOf("ui_act", "ui_snapshot", "ui_query"), tools.map { it.getValue("name").jsonPrimitive.content })
                tools.forEach { tool ->
                    assertTrue("app" in tool.getValue("inputSchema").jsonObject.getValue("properties").jsonObject)
                }

                val app = app(hub.port)
                client.send(
                    """{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"ui_snapshot",""" +
                        """"arguments":{"within":"e1","app":"demo"}}}""",
                )
                val called = checkNotNull(client.receive())
                assertEquals("""demo ran ui_snapshot {"within":"e1"}""", called.text(), "`app` is for the host only")
                assertEquals(false, called.failed())

                // Several calls written at once run in order.
                (4..8).forEach { client.send("""{"jsonrpc":"2.0","id":$it,"method":"tools/call","params":{"name":"ui_snapshot"}}""") }
                val ids = (4..8).map { checkNotNull(client.receive()).getValue("id").jsonPrimitive.int }
                assertContentEquals(listOf(4, 5, 6, 7, 8), ids)

                app.cancelAndJoin()
            }
        }
    }

    @Test
    fun reportsProtocolErrorsAndAMissingApp() = socketTest {
        hub().use { hub ->
            withClient(hub) { client ->
                client.send("{ nonsense")
                assertEquals(-32700, checkNotNull(client.receive()).errorCode())
                client.send("[]")
                assertEquals(-32600, checkNotNull(client.receive()).errorCode())
                client.send("""{"jsonrpc":"2.0","id":1,"method":"resources/list"}""")
                assertEquals(-32601, checkNotNull(client.receive()).errorCode())
                client.send("""{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"nope"}}""")
                assertEquals(-32602, checkNotNull(client.receive()).errorCode())
                client.send("""{"jsonrpc":"2.0","id":3,"method":"initialize","params":{"protocolVersion":"1999-01-01"}}""")
                assertEquals("2025-11-25", checkNotNull(client.receive()).result().getValue("protocolVersion").jsonPrimitive.content)

                // A cancelled call gets no response and does not block the next request.
                client.send("""{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"ui_snapshot"}}""")
                client.send("""{"jsonrpc":"2.0","method":"notifications/cancelled","params":{"requestId":4}}""")
                client.send("""{"jsonrpc":"2.0","id":5,"method":"ping"}""")
                assertEquals(5, checkNotNull(client.receive()).getValue("id").jsonPrimitive.int)
            }
        }
    }

    @Test
    fun aCallWithoutAnAppIsAToolError() = socketTest {
        AgentHub(TOKEN, 0, log = {}).use { hub ->
            val output = ByteArrayOutputStream()
            val request = """{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"ui_snapshot"}}""" + "\n"
            McpServer(ByteArrayInputStream(request.encodeToByteArray()), output, "1") { app, tool, arguments ->
                hub.call(app, tool, arguments, kotlin.time.Duration.ZERO, 1.seconds)
            }.run()
            val response = Json.parseToJsonElement(output.toString(Charsets.UTF_8).trim()).jsonObject
            assertTrue(response.failed())
            assertContains(response.text(), "No app is connected")
        }
    }

    @Test
    fun theCommandLineRunsOneCall() = socketTest {
        val port = hub().use { it.port }
        val app = app(port)
        val output = ByteArrayOutputStream()
        val code = withContext(Dispatchers.IO) {
            runHost(
                arrayOf("--port", "$port", "call", "ui_act", """{"steps":[{"on":"Save","do":"click"}]}"""),
                TOKEN,
                ByteArrayInputStream(byteArrayOf()),
                output,
            ) {}
        }
        assertEquals(0, code, output.toString(Charsets.UTF_8))
        assertEquals("""demo ran ui_act {"steps":[{"on":"Save","do":"click"}]}""" + "\n", output.toString(Charsets.UTF_8))
        app.cancelAndJoin()
    }

    @Test
    fun theCommandLineRejectsBadUsage() {
        val output = ByteArrayOutputStream()
        fun run(vararg args: String): Int = runHost(arrayOf(*args), TOKEN, ByteArrayInputStream(byteArrayOf()), output) {}
        assertEquals(2, run("--nope", "1"))
        assertEquals(2, run("--port"))
        assertEquals(2, run("serve"))
        assertEquals(2, run("call", "ui_dance"))
        assertEquals(2, run("call", "ui_act", "[1]"))
        assertEquals(0, output.size(), "usage goes to the log, not to stdout")
    }

    /** One `call` on the command line, which starts a host, and the token it left in [file]; no app connects. */
    private fun runOnce(file: Path, vararg options: String, environmentToken: String? = null): String? {
        val output = ByteArrayOutputStream()
        val args = arrayOf("--token-file", file.toString(), "--wait", "0", *options, "call", "ui_snapshot")
        assertEquals(1, runHost(args, environmentToken, ByteArrayInputStream(byteArrayOf()), output) {})
        return if (Files.exists(file)) Files.readString(file) else null
    }

    private fun permissions(file: Path) = PosixFilePermissions.toString(Files.getPosixFilePermissions(file))

    @Test
    fun everyRunWritesANewPrivateToken() {
        val file = Files.createTempDirectory("agent-host").resolve("nested/token")
        try {
            val first = runOnce(file, "--port", "0")
            assertEquals(64, first?.length)
            assertEquals("rw-------", permissions(file))
            assertEquals("rwx------", permissions(file.parent))
            val second = runOnce(file, "--port", "0")
            assertEquals(64, second?.length)
            assertNotEquals(first, second)
            // A file that others could read is replaced by a private one.
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r--r--"))
            assertNotEquals(second, runOnce(file, "--port", "0"))
            assertEquals("rw-------", permissions(file))
            assertEquals(listOf(file), Files.list(file.parent).use { it.toList() }, "no temporary file stays behind")
        } finally {
            file.parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun aHostThatCannotListenOrWasGivenATokenLeavesTheFileAlone() {
        val directory = Files.createTempDirectory("agent-host")
        val file = directory.resolve("token")
        try {
            Files.writeString(file, "the running host's")
            // The port is another host's: apps go on needing that one's token.
            ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { other ->
                assertEquals("the running host's", runOnce(file, "--port", "${other.localPort}"))
            }
            assertEquals("the running host's", runOnce(file, "--port", "0", environmentToken = TOKEN))
            assertEquals("the running host's", runOnce(file, "--port", "0", "--token", TOKEN))
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun hostsOnOtherPortsKeepTheirOwnTokenFile() {
        assertEquals("token", defaultTokenFile(AgentEndpoint.DEFAULT_PORT).fileName.toString())
        assertEquals("token-9000", defaultTokenFile(9000).fileName.toString())
        assertEquals(defaultTokenFile(AgentEndpoint.DEFAULT_PORT).parent, defaultTokenFile(9000).parent)
    }

    @Test
    fun aTokenFileThatCannotBeWrittenIsReportedAndNothingListens() {
        var fail = true
        AgentHub(TOKEN, 0, log = {}, onListening = { if (fail) throw IOException("read-only") }).use { hub ->
            assertContains(hub.listen().orEmpty(), "Cannot write the token file (read-only)")
            fail = false
            assertNull(hub.listen())
        }
    }
}
