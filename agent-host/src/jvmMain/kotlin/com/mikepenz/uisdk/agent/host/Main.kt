package com.mikepenz.uisdk.agent.host

import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.protocol.AgentTools
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Path
import kotlin.system.exitProcess
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val TOKEN_VARIABLE = "UI_SDK_AGENT_TOKEN"

private val USAGE = """
    usage: java -jar ui-sdk-agent-host.jar [options]                      MCP server on stdio
           java -jar ui-sdk-agent-host.jar [options] call <tool> [json]   one call, result on stdout
    options:
      --port <n>               port apps dial, on 127.0.0.1 (default ${AgentEndpoint.DEFAULT_PORT})
      --token <secret>         default: $$TOKEN_VARIABLE, else a new random one on every run
      --token-file <path>      where a new token is written once listening; default ~/.ui-sdk-agent/token
                               (token-<port> with another --port)
      --allow-origin <origin>  also accept web pages from this origin; repeatable (localhost is always accepted)
      --app <name|platform>    call: which app, when several are connected
      --wait <seconds>         how long a call waits for an app to connect (default 6, call: 15)
      --timeout <seconds>      how long an app may take to answer (default 60)
    tools: ${AgentTools.all.joinToString { it.name }}
""".trimIndent()

private class Options {
    var port: Int = AgentEndpoint.DEFAULT_PORT
    var token: String? = null
    var tokenFile: Path? = null
    val allowedOrigins: MutableSet<String> = mutableSetOf()
    var app: String? = null
    var wait: Duration? = null
    var timeout: Duration = 60.seconds
    var command: List<String> = emptyList()
}

/** `null` when [args] are not understood. */
private fun parse(args: Array<String>): Options? {
    val options = Options()
    val rest = mutableListOf<String>()
    var i = 0
    while (i < args.size) {
        val name = args[i++]
        if (!name.startsWith("--")) {
            rest += name
            continue
        }
        val value = args.getOrNull(i++) ?: return null
        when (name) {
            "--port" -> options.port = value.toIntOrNull()?.takeIf { it in 0..65535 } ?: return null
            "--token" -> options.token = value.ifBlank { return null }
            "--token-file" -> options.tokenFile = Path.of(value)
            "--allow-origin" -> options.allowedOrigins += value.trimEnd('/')
            "--app" -> options.app = value
            "--wait" -> options.wait = value.toIntOrNull()?.takeIf { it >= 0 }?.seconds ?: return null
            "--timeout" -> options.timeout = value.toIntOrNull()?.takeIf { it > 0 }?.seconds ?: return null
            else -> return null
        }
    }
    options.command = rest
    return options
}

/** Runs the host as `java -jar ui-sdk-agent-host.jar` does. */
public fun main(args: Array<String>) {
    // stdout carries only MCP messages, or a call's result: anything else printing to it goes to stderr.
    val output = FileOutputStream(FileDescriptor.out)
    System.setOut(System.err)
    exitProcess(runHost(args, System.getenv(TOKEN_VARIABLE), System.`in`, output) { System.err.println("ui-sdk agent host: $it") })
}

/** The exit code: 0 success, 1 failure, 2 wrong usage. */
internal fun runHost(args: Array<String>, environmentToken: String?, input: InputStream, output: OutputStream, log: (String) -> Unit): Int {
    val options = parse(args)
    if (options == null || (options.command.isNotEmpty() && (options.command[0] != "call" || options.command.size !in 2..3))) {
        log(USAGE)
        return 2
    }
    val tool = options.command.getOrNull(1)
    val arguments = if (tool == null) null else callArguments(options.command.getOrNull(2))
    if (tool != null && (AgentTools.all.none { it.name == tool } || arguments == null)) {
        log(if (arguments == null) "the arguments must be a JSON object" else "unknown tool $tool\n$USAGE")
        return 2
    }

    val given = options.token ?: environmentToken?.ifBlank { null }
    val token = given ?: newToken()
    // A token of this run's own is published only once the port is its own, so that a second host, which cannot listen,
    // does not replace the token apps need for the first.
    val publish: (Int) -> Unit = { port ->
        if (given == null) {
            val file = (options.tokenFile ?: defaultTokenFile(port)).toAbsolutePath()
            writeToken(file, token)
            log("apps need the token in $file (new on every run)")
        }
    }

    return AgentHub(token, options.port, options.allowedOrigins, log = log, onListening = publish).use { hub ->
        // A port in use is not fatal for the server: each call retries and reports it to the agent.
        val failure = hub.listen()
        failure?.let(log)
        runBlocking {
            if (tool != null && arguments != null) {
                val reply = hub.call(options.app, tool, arguments, options.wait ?: 15.seconds, options.timeout)
                output.write("${reply.text}\n".encodeToByteArray())
                output.flush()
                if (reply.isError) 1 else 0
            } else {
                val version = McpServer::class.java.`package`?.implementationVersion ?: "dev"
                McpServer(input, output, version) { app, name, given ->
                    hub.call(app, name, given, options.wait ?: 6.seconds, options.timeout)
                }.run()
                0
            }
        }
    }
}

private fun callArguments(json: String?): JsonObject? {
    if (json == null) return JsonObject(emptyMap())
    return try {
        Json.parseToJsonElement(json) as? JsonObject
    } catch (_: IllegalArgumentException) {
        null
    }
}
