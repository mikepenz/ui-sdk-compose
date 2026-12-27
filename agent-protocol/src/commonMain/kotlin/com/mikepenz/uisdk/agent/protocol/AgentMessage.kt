package com.mikepenz.uisdk.agent.protocol

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** One message of the wire protocol between an app and the agent host: a JSON object on one line or in one WebSocket text frame. */
public sealed interface AgentMessage {
    /** App to host, first message of a connection, with the app's [nonce] (see [AgentHandshake]). */
    public class Hello(
        public val app: String,
        public val platform: String,
        public val nonce: String,
        public val protocol: Int = PROTOCOL_VERSION,
    ) : AgentMessage

    /** Host to app: the host's [nonce] and [AgentHandshake.hostProof]. The app disconnects if the proof does not match. */
    public class Auth(public val nonce: String, public val proof: String) : AgentMessage

    /** App to host: [AgentHandshake.appProof]. The host neither lists nor calls an app before it verified this. */
    public class Ready(public val proof: String) : AgentMessage

    /** Host to app: run [tool] with [arguments]. */
    public class Call(
        public val id: Long,
        public val tool: String,
        public val arguments: JsonObject,
    ) : AgentMessage

    /**
     * Host to app: nobody waits for the [Call] with this [id] any more. The app stops it, or drops it before it starts, and
     * sends no [Result]. What it already did stays done.
     */
    public class Cancel(public val id: Long) : AgentMessage

    /** App to host: what the [Call] with the same [id] produced. */
    public class Result(
        public val id: Long,
        public val text: String,
        public val isError: Boolean = false,
    ) : AgentMessage

    /** This message as JSON without line breaks. */
    public fun encode(): String {
        val message = this
        return buildJsonObject {
            when (message) {
                is Hello -> {
                    put("type", "hello")
                    put("protocol", message.protocol)
                    put("app", message.app)
                    put("platform", message.platform)
                    put("nonce", message.nonce)
                }

                is Auth -> {
                    put("type", "auth")
                    put("nonce", message.nonce)
                    put("proof", message.proof)
                }

                is Ready -> {
                    put("type", "ready")
                    put("proof", message.proof)
                }

                is Call -> {
                    put("type", "call")
                    put("id", message.id)
                    put("tool", message.tool)
                    put("arguments", message.arguments)
                }

                is Cancel -> {
                    put("type", "cancel")
                    put("id", message.id)
                }

                is Result -> {
                    put("type", "result")
                    put("id", message.id)
                    put("text", message.text)
                    put("isError", message.isError)
                }
            }
        }.toString()
    }

    public companion object {
        /** The wire protocol version this module speaks. */
        public const val PROTOCOL_VERSION: Int = 1

        /** The message in [text], or `null` when it is not a well-formed message of a known type. Unknown fields are ignored. */
        public fun decode(text: String): AgentMessage? {
            val json = try {
                Json.parseToJsonElement(text) as? JsonObject
            } catch (_: IllegalArgumentException) {
                null
            } ?: return null
            return when (json["type"].string()) {
                "hello" -> Hello(
                    app = json["app"].string() ?: return null,
                    platform = json["platform"].string() ?: return null,
                    nonce = json["nonce"].string() ?: return null,
                    protocol = json["protocol"].long()?.toInt() ?: return null,
                )

                "auth" -> Auth(json["nonce"].string() ?: return null, json["proof"].string() ?: return null)

                "ready" -> Ready(json["proof"].string() ?: return null)

                "call" -> Call(
                    id = json["id"].long() ?: return null,
                    tool = json["tool"].string() ?: return null,
                    arguments = json["arguments"] as? JsonObject ?: JsonObject(emptyMap()),
                )

                "cancel" -> Cancel(json["id"].long() ?: return null)

                "result" -> Result(
                    id = json["id"].long() ?: return null,
                    text = json["text"].string() ?: return null,
                    isError = (json["isError"] as? JsonPrimitive)?.booleanOrNull ?: false,
                )

                else -> null
            }
        }

        private fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

        private fun JsonElement?.long(): Long? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.longOrNull
    }
}
