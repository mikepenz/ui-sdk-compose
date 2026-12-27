package com.mikepenz.uisdk.agent.protocol

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AgentMessageTest {
    @Test
    fun helloRoundTrips() {
        val hello = assertIs<AgentMessage.Hello>(AgentMessage.decode(AgentMessage.Hello("My App", "ios", "n0").encode()))
        assertEquals("n0", hello.nonce)
        assertEquals("My App", hello.app)
        assertEquals("ios", hello.platform)
        assertEquals(1, hello.protocol)
    }

    @Test
    fun authAndReadyRoundTrip() {
        assertEquals("""{"type":"auth","nonce":"n1","proof":"p1"}""", AgentMessage.Auth("n1", "p1").encode())
        val auth = assertIs<AgentMessage.Auth>(AgentMessage.decode("""{"type":"auth","nonce":"n1","proof":"p1"}"""))
        assertEquals("n1" to "p1", auth.nonce to auth.proof)
        assertEquals("""{"type":"ready","proof":"p2"}""", AgentMessage.Ready("p2").encode())
        assertEquals("p2", assertIs<AgentMessage.Ready>(AgentMessage.decode("""{"type":"ready","proof":"p2"}""")).proof)
    }

    @Test
    fun callRoundTripsNestedArguments() {
        val arguments = buildJsonObject { put("text", "Speichern \"now\"\nplease ✓") }
        val encoded = AgentMessage.Call(7, "ui_query", arguments).encode()
        assertFalse('\n' in encoded, "one message is one line")
        val call = assertIs<AgentMessage.Call>(AgentMessage.decode(encoded))
        assertEquals(7, call.id)
        assertEquals("ui_query", call.tool)
        assertEquals(arguments, call.arguments)
    }

    @Test
    fun cancelRoundTrips() {
        assertEquals("""{"type":"cancel","id":7}""", AgentMessage.Cancel(7).encode())
        assertEquals(7, assertIs<AgentMessage.Cancel>(AgentMessage.decode("""{"type":"cancel","id":7}""")).id)
        assertNull(AgentMessage.decode("""{"type":"cancel"}"""))
    }

    @Test
    fun resultRoundTrips() {
        val result = assertIs<AgentMessage.Result>(AgentMessage.decode(AgentMessage.Result(7, "ok 1/1\nchanged: e3", isError = true).encode()))
        assertEquals(7, result.id)
        assertEquals("ok 1/1\nchanged: e3", result.text)
        assertTrue(result.isError)
    }

    @Test
    fun missingOptionalFieldsAndUnknownFieldsAreAccepted() {
        val call = assertIs<AgentMessage.Call>(AgentMessage.decode("""{"type":"call","id":1,"tool":"ui_snapshot","extra":true}"""))
        assertEquals(JsonObject(emptyMap()), call.arguments)
        assertFalse(assertIs<AgentMessage.Result>(AgentMessage.decode("""{"type":"result","id":1,"text":""}""")).isError)
    }

    @Test
    fun malformedMessagesDecodeToNull() {
        listOf(
            "",
            "not json",
            "[1]",
            "{}",
            """{"type":"nope"}""",
            """{"type":"auth","token":"a bare token is not an auth"}""",
            """{"type":"auth","nonce":"n","proof":5}""",
            """{"type":"ready"}""",
            """{"type":"hello","protocol":1,"app":"a","platform":"ios"}""",
            """{"type":"call","id":"1","tool":"ui_act"}""",
            """{"type":"hello","app":"a","platform":"ios"}""",
            """{"type":"result","id":1}""",
        ).forEach { assertNull(AgentMessage.decode(it), it) }
    }

    @Test
    fun toolSpecsAreWellFormed() {
        assertContentEquals(listOf("ui_act", "ui_snapshot", "ui_query"), AgentTools.all.map { it.name })
        AgentTools.all.forEach { tool ->
            assertEquals(JsonPrimitive("object"), tool.inputSchema["type"], tool.name)
            assertTrue(tool.description.length in 1..160, tool.name)
        }
        assertFalse(AgentTools.act.readOnly)
        assertTrue(AgentTools.snapshot.readOnly)
        // `closed: true` opens what is closed.
        assertFalse(AgentTools.query.readOnly)
    }
}
