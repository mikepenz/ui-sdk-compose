package com.mikepenz.uisdk.agent.host

import com.mikepenz.uisdk.agent.protocol.AgentReply
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What the documentation publishes about the tools is what the host serves. */
class PublishedToolsTest {
    private val repository = File(checkNotNull(System.getProperty("uisdk.repository")) { "run through Gradle" })

    private fun listedTools(): JsonObject = runBlocking {
        val output = ByteArrayOutputStream()
        val request = """{"jsonrpc":"2.0","id":1,"method":"tools/list"}""" + "\n"
        McpServer(ByteArrayInputStream(request.encodeToByteArray()), output, "1") { _, _, _ -> AgentReply("") }.run()
        Json.parseToJsonElement(output.toString(Charsets.UTF_8).trim()).jsonObject.getValue("result").jsonObject
    }

    private fun published(): JsonObject = Json.parseToJsonElement(File(repository, "docs/agent-tools.json").readText()).jsonObject

    @Test
    fun agentToolsJsonIsWhatToolsListReturns() {
        assertEquals(listedTools(), published(), "docs/agent-tools.json is stale: copy the `result` of tools/list into it")
    }

    @Test
    fun theDrivingSkillNamesEveryToolArgumentAndVerb() {
        val skill = File(repository, "skills/ui-sdk-compose-drive-apps/SKILL.md").readText()
        for (tool in published().getValue("tools").jsonArray.map { it.jsonObject }) {
            assertContains(skill, tool.getValue("name").jsonPrimitive.content)
            val properties = tool.getValue("inputSchema").jsonObject.getValue("properties").jsonObject
            properties.keys.forEach { assertContains(skill, it, message = "argument") }
            val step = properties["steps"]?.jsonObject?.get("items")?.jsonObject?.getValue("properties")?.jsonObject ?: continue
            step.keys.forEach { assertContains(skill, it, message = "step field") }
            step.getValue("do").jsonObject.getValue("enum").jsonArray.forEach {
                assertContains(skill, "`${it.jsonPrimitive.content}`", message = "verb")
            }
        }
    }
}
