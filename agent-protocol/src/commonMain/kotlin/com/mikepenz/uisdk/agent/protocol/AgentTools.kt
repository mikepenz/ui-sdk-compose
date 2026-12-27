package com.mikepenz.uisdk.agent.protocol

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** One tool a model can call: its [name], a short [description] and the JSON schema of its arguments. */
public class AgentToolSpec(
    public val name: String,
    public val description: String,
    public val inputSchema: JsonObject,
    /** True when calling the tool never changes the app. */
    public val readOnly: Boolean,
)

/** The tools of the agent bridge. Every word here is paid for in each model request, so keep it short. */
public object AgentTools {
    /** Reads the current screen. */
    public val snapshot: AgentToolSpec = AgentToolSpec(
        name = "ui_snapshot",
        description = "Current screen, one line per component: ref, kind, name, value, state.",
        inputSchema = schema(
            """{"type":"object","properties":{"within":{"type":"string","description":"Ref or name to limit to"}}}""",
        ),
        readOnly = true,
    )

    /** Runs steps on components. */
    public val act: AgentToolSpec = AgentToolSpec(
        name = "ui_act",
        description = "Run steps in order, stopping at the first failure. Replies with changes only. Names work without a snapshot, also in closed tabs and sections.",
        inputSchema = schema(
            """{"type":"object","properties":{"steps":{"type":"array","minItems":1,"items":{"type":"object","properties":{""" +
                """"on":{"type":"string","description":"Ref (e7) or name (\"Save\", \"Dialog > Save\")"},""" +
                """"do":{"type":"string","enum":["click","set","toggle","open","close","run","expect"]},""" +
                """"value":{"description":"For set; opens what it must. For expect, what it must hold now. For run, the arguments in order"},""" +
                """"action":{"type":"string","description":"For run only: a name from a line's run=[...]"}""" +
                """},"required":["on","do"]}}},"required":["steps"]}""",
        ),
        readOnly = false,
    )

    /** Finds what a snapshot left out. */
    public val query: AgentToolSpec = AgentToolSpec(
        name = "ui_query",
        description = "Find components and list options a snapshot left out. closed:true also reads closed tabs, sections and pages.",
        inputSchema = schema(
            """{"type":"object","properties":{"text":{"type":"string"},"kind":{"type":"string"},""" +
                """"within":{"type":"string","description":"Ref or name"},"limit":{"type":"integer"},""" +
                """"from":{"type":"integer","description":"Skip this many matches"},"closed":{"type":"boolean"}}}""",
        ),
        readOnly = false,
    )

    /** All tools, `ui_act` first: it is the one to reach for. */
    public val all: List<AgentToolSpec> = listOf(act, snapshot, query)
}

private fun schema(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject
