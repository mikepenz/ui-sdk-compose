package com.mikepenz.uisdk.agent.protocol

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.TimeMark

/** What a tool call produced: compact [text] for the model, and whether it reports a failure. */
public class AgentReply(public val text: String, public val isError: Boolean = false)

/**
 * When the call being handled reached the app, in the coroutine context of [AgentRequestHandler.handle]: calls wait for
 * their turn, and time limits count from arrival.
 */
public class AgentCallReceived(public val mark: TimeMark) : AbstractCoroutineContextElement(Key) {
    public companion object Key : CoroutineContext.Key<AgentCallReceived>
}

/** Answers tool calls inside the running app. `UiAgent` in `:ui-sdk-agent` implements it. */
public fun interface AgentRequestHandler {
    /** Runs [tool] with its arguments as a JSON object string. Never throws for bad input: it replies with an error. */
    public suspend fun handle(tool: String, argumentsJson: String): AgentReply
}

/**
 * Where the app dials the agent host, and the secret both share. The secret is never sent: each side proves it has it
 * (see [AgentHandshake]).
 *
 * The host generates a new token each time it starts. An app that can read the current one (a desktop app the host's token
 * file, an Android app a file written with `adb`) passes [readToken] and so follows a restarted host; an app that is told
 * the token when it starts passes [token] and has to be started with the new one.
 */
public class AgentEndpoint private constructor(
    public val host: String,
    public val port: Int,
    /** The token the endpoint was made with; `null` when [readToken] reads it from somewhere. */
    public val token: String?,
    /**
     * The token as it is now. [serveAgentHost] asks for it on every connection, away from the caller's thread
     * (`Dispatchers.Default`). While it returns `null` or a blank string, or fails, the app proves nothing to the host,
     * accepts no call and tries again.
     */
    public val readToken: () -> String?,
) {
    /**
     * A fixed [token]. Use a long random one, such as the one the host generates.
     */
    public constructor(token: String, host: String = "127.0.0.1", port: Int = DEFAULT_PORT) : this(host, port, token, { token })

    /** A token that can change while the app runs, read by [readToken] for every connection. */
    public constructor(host: String = "127.0.0.1", port: Int = DEFAULT_PORT, readToken: () -> String?) : this(host, port, null, readToken)

    public companion object {
        /** The default port the agent host listens on. */
        public const val DEFAULT_PORT: Int = 47817
    }
}
