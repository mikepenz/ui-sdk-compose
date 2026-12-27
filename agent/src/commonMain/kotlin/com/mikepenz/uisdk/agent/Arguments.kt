package com.mikepenz.uisdk.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull

private fun JsonObject.string(key: String): String? {
    val value = this[key] ?: return null
    if (value is JsonNull) return null
    val primitive = value as? JsonPrimitive ?: throw AgentFailure("\"$key\" must be a string")
    return primitive.content
}

private fun JsonObject.only(vararg keys: String) {
    val unknown = this.keys - keys.toSet()
    if (unknown.isNotEmpty()) throw AgentFailure("unknown field \"${unknown.first()}\"; it takes ${keys.joinToString()}")
}

internal fun parseSteps(arguments: JsonObject): List<Step> {
    arguments.only("steps")
    val steps = arguments["steps"] as? JsonArray ?: throw AgentFailure("\"steps\" must be a list")
    if (steps.isEmpty()) throw AgentFailure("\"steps\" is empty")
    return steps.mapIndexed { index, element ->
        val step = element as? JsonObject ?: throw AgentFailure("steps[$index] must be an object")
        step.only("on", "do", "value", "action")
        val on = step.string("on") ?: throw AgentFailure("steps[$index] has no \"on\"")
        val verb = step.string("do") ?: throw AgentFailure("steps[$index] has no \"do\"")
        val action = step.string("action")
        // Checked for all steps before the first one runs.
        if (verb == "expect" && (step["value"] == null || step["value"] is JsonNull)) {
            throw AgentFailure("steps[$index]: \"expect\" needs a \"value\"")
        }
        if (verb == "run") {
            if (action.isNullOrEmpty()) throw AgentFailure("steps[$index]: \"run\" needs an \"action\"")
            if ((step["value"] as? JsonArray)?.any { it is JsonNull } == true) {
                throw AgentFailure("steps[$index] \"value\" lists plain values")
            }
        } else if (action != null) {
            throw AgentFailure("steps[$index]: \"action\" goes with \"do\": \"run\" only")
        }
        Step(on, verb, step["value"]?.let { values(it, index) }, action)
    }
}

private fun values(value: JsonElement, index: Int): List<String>? = when (value) {
    is JsonNull -> null
    is JsonPrimitive -> listOf(value.booleanOrNull?.takeUnless { value.isString }?.toString() ?: value.content)
    is JsonArray -> value.map { (it as? JsonPrimitive)?.content ?: throw AgentFailure("steps[$index] \"value\" lists plain values") }
    else -> throw AgentFailure("steps[$index] \"value\" must be a plain value or a list")
}

internal class QueryArguments(
    val text: String?,
    val kind: String?,
    val within: String?,
    val limit: Int?,
    val from: Int?,
    val closed: Boolean,
)

internal fun parseQuery(arguments: JsonObject): QueryArguments {
    arguments.only("text", "kind", "within", "limit", "from", "closed")
    return QueryArguments(
        text = arguments.string("text")?.ifEmpty { null },
        kind = arguments.string("kind")?.ifEmpty { null },
        within = arguments.string("within")?.ifEmpty { null },
        limit = (arguments["limit"] as? JsonPrimitive)?.intOrNull,
        from = (arguments["from"] as? JsonPrimitive)?.intOrNull,
        closed = (arguments["closed"] as? JsonPrimitive)?.booleanOrNull == true,
    )
}

/** The `within` of `ui_snapshot`. */
internal fun parseSnapshot(arguments: JsonObject): String? {
    arguments.only("within")
    return arguments.string("within")?.ifEmpty { null }
}
