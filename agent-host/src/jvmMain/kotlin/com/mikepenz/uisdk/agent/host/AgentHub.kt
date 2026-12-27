package com.mikepenz.uisdk.agent.host

import com.mikepenz.uisdk.agent.protocol.AgentEndpoint
import com.mikepenz.uisdk.agent.protocol.AgentHandshake
import com.mikepenz.uisdk.agent.protocol.AgentMessage
import com.mikepenz.uisdk.agent.protocol.AgentReply
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private val HANDSHAKE_TIMEOUT = 10.seconds

/** Connections that have proved they hold the token. */
private const val MAX_APPS = 32
private const val ACCEPT_STOP_MILLIS = 1_000L

/** Connections that have not, yet. They do not count against [MAX_APPS]. */
internal const val MAX_PENDING_CONNECTIONS: Int = 16
private const val MAX_LOGGED = 64
private const val MAX_NAME_LENGTH = 64
private const val MAX_ORIGIN_LENGTH = 200

/** An app that proved it holds the token. */
private class AppSession(
    val name: String,
    val platform: String,
    private val socket: Socket,
    private val channel: AppChannel,
) {
    val label: String = "$name ($platform)"
    private val turn = Mutex()
    private val ids = AtomicLong()
    private val pending = ConcurrentHashMap<Long, CompletableDeferred<AgentReply>>()

    @Volatile
    private var gone = false

    private fun disconnected() = AgentReply("$label disconnected before it answered; the call may or may not have run", isError = true)

    /** One call at a time: the app serves them in order anyway, and [timeout] must not count the wait for the previous one. */
    suspend fun call(tool: String, arguments: JsonObject, timeout: Duration): AgentReply = turn.withLock {
        val id = ids.incrementAndGet()
        val reply = CompletableDeferred<AgentReply>()
        pending[id] = reply
        try {
            if (gone) return disconnected()
            withTimeoutOrNull(timeout) {
                withContext(Dispatchers.IO) { channel.write(AgentMessage.Call(id, tool, arguments).encode()) }
                reply.await()
            } ?: run {
                close()
                AgentReply("$label did not answer within $timeout, so it was disconnected. It may be paused or in the background.", isError = true)
            }
        } catch (_: IOException) {
            disconnected()
        } catch (e: CancellationException) {
            // Nobody waits any more: the app must not go on.
            withContext(NonCancellable + Dispatchers.IO) {
                try {
                    channel.write(AgentMessage.Cancel(id).encode())
                } catch (_: IOException) {
                    // It is gone, and takes the call with it.
                }
            }
            throw e
        } finally {
            pending.remove(id)
        }
    }

    fun complete(result: AgentMessage.Result) {
        pending[result.id]?.complete(AgentReply(result.text, result.isError))
    }

    fun close() {
        socket.close()
    }

    fun ended() {
        gone = true
        pending.values.forEach { it.complete(disconnected()) }
    }
}

/**
 * Waits on 127.0.0.1 for apps, over line-delimited TCP and WebSocket on one port, and routes tool calls to them.
 *
 * A connection is an app only once it has proved that it holds [token] (see [AgentHandshake]): before that it is not listed,
 * receives no call, sends nothing the agent gets to read and displaces nobody. It has [handshakeTimeout] to do so.
 */
internal class AgentHub(
    private val token: String,
    private val requestedPort: Int,
    private val allowedOrigins: Set<String> = emptySet(),
    private val handshakeTimeout: Duration = HANDSHAKE_TIMEOUT,
    private val log: (String) -> Unit,
    /** Run with the port once it is bound and before any connection is accepted; listening fails when this does. */
    private val onListening: (port: Int) -> Unit = {},
) : AutoCloseable {
    private val apps = MutableStateFlow<List<AppSession>>(emptyList())
    private val sockets: MutableSet<Socket> = ConcurrentHashMap.newKeySet()

    /** Unauthenticated connections, oldest first; guarded by itself. */
    private val pending = ArrayDeque<Socket>()
    private val places = Semaphore(MAX_APPS)
    private val deadlines = ScheduledThreadPoolExecutor(1) { task ->
        Thread(task, "ui-sdk-agent-deadline").apply { isDaemon = true }
    }.apply { removeOnCancelPolicy = true }
    private val logged: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private var server: ServerSocket? = null
    private var acceptor: Thread? = null

    /**
     * Why a connection did not become an app, to explain an empty list. The agent reads it, so it is made of fixed texts:
     * nothing an unauthenticated peer sent goes into it.
     */
    @Volatile
    private var hint: String? = null

    /** The listening port; differs from the requested one only when that was 0. */
    val port: Int get() = server?.localPort ?: requestedPort

    /** Labels of the connected apps, oldest first. */
    val connected: List<String> get() = apps.value.map { it.label }

    /** Starts listening, if not yet. Returns why it could not. */
    @Synchronized
    fun listen(): String? {
        if (server != null) return null
        val socket = ServerSocket()
        try {
            socket.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), requestedPort))
        } catch (e: IOException) {
            socket.close()
            return "Cannot listen on 127.0.0.1:$requestedPort (${e.message}). Another agent host is probably running: " +
                "stop it, or start this one with --port."
        }
        try {
            onListening(socket.localPort)
        } catch (e: IOException) {
            socket.close()
            return "Cannot write the token file (${e.message}). Fix it, or start the host with --token-file."
        }
        server = socket
        acceptor = thread(name = "ui-sdk-agent-accept", isDaemon = true) { accept(socket) }
        log("listening on 127.0.0.1:${socket.localPort}")
        return null
    }

    /**
     * Runs [tool] in the newest app matching [app] (its name or platform), or in the newest app when `null`,
     * waiting up to [wait] for one to connect and [timeout] for its answer.
     */
    suspend fun call(app: String?, tool: String, arguments: JsonObject, wait: Duration, timeout: Duration): AgentReply {
        listen()?.let { return AgentReply(it, isError = true) }
        val session = pick(apps.value, app)
            ?: withTimeoutOrNull(wait) { apps.mapNotNull { pick(it, app) }.first() }
            ?: return AgentReply(nobody(app), isError = true)
        return session.call(tool, arguments, timeout)
    }

    private fun pick(apps: List<AppSession>, wanted: String?): AppSession? =
        if (wanted == null) {
            apps.lastOrNull()
        } else {
            apps.lastOrNull { it.name.equals(wanted, ignoreCase = true) }
                ?: apps.lastOrNull { it.platform.equals(wanted, ignoreCase = true) }
        }

    private fun nobody(wanted: String?): String {
        val others = connected
        if (wanted != null && others.isNotEmpty()) return "No connected app matches \"$wanted\". Connected: ${others.joinToString()}."
        val base = "No app is connected to the agent host on 127.0.0.1:$port. Start a debug build that connects a UiAgent " +
            "with this host's token (an Android device also needs: adb reverse tcp:${AgentEndpoint.DEFAULT_PORT} tcp:$port, " +
            "with the app's own port first if it dials another one)."
        return hint?.let { "$base $it" } ?: base
    }

    private fun accept(server: ServerSocket) {
        while (!server.isClosed) {
            val socket = try {
                server.accept()
            } catch (_: IOException) {
                continue
            }
            sockets += socket
            // The oldest makes way, so that connections which never authenticate cannot keep a real app out.
            synchronized(pending) {
                pending.addLast(socket)
                if (pending.size > MAX_PENDING_CONNECTIONS) pending.removeFirst().close()
            }
            thread(name = "ui-sdk-agent-app", isDaemon = true) {
                try {
                    serve(socket)
                } finally {
                    synchronized(pending) { pending.remove(socket) }
                    socket.close()
                    sockets -= socket
                }
            }
        }
    }

    private fun serve(socket: Socket) {
        var session: AppSession? = null
        // One deadline for the whole handshake: a read timeout would start over with every byte.
        val deadline = deadlines.schedule({ socket.close() }, handshakeTimeout.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        try {
            socket.tcpNoDelay = true
            socket.keepAlive = true
            val channel = open(socket) ?: return
            val hello = authenticate(channel) ?: return
            deadline.cancel(false)
            synchronized(pending) { pending.remove(socket) }
            if (!places.tryAcquire()) return logOnce("refused an app: $MAX_APPS are connected already")
            channel.maxMessageBytes = MAX_APP_MESSAGE_BYTES
            val joined = AppSession(hello.app.take(MAX_NAME_LENGTH), hello.platform.take(MAX_NAME_LENGTH), socket, channel)
            session = joined
            hint = null
            apps.update { it + joined }
            log("app connected: ${printable(joined.label)}")
            while (true) {
                val message = channel.read() ?: break
                (AgentMessage.decode(message) as? AgentMessage.Result)?.let(joined::complete)
            }
        } catch (e: IOException) {
            if (!socket.isClosed) logOnce("connection lost: ${e.message}")
        } finally {
            deadline.cancel(false)
            session?.let { left ->
                apps.update { it - left }
                left.ended()
                places.release()
                log("app disconnected: ${printable(left.label)}")
            }
        }
    }

    /** The app's hello, once it has proved that it holds the token; `null` when it has not. */
    private fun authenticate(channel: AppChannel): AgentMessage.Hello? {
        val hello = channel.read()?.let(AgentMessage::decode) as? AgentMessage.Hello ?: return null
        if (hello.protocol != AgentMessage.PROTOCOL_VERSION) {
            explain("An app speaks another protocol version than this host: build both from one version.")
            return null
        }
        if (!AgentHandshake.isNonce(hello.nonce)) return null
        val nonce = AgentHandshake.newNonce()
        channel.write(AgentMessage.Auth(nonce, AgentHandshake.hostProof(token, hello.nonce, nonce)).encode())
        // An app with another token hangs up here.
        val ready = try {
            channel.read()?.let(AgentMessage::decode) as? AgentMessage.Ready
        } catch (_: IOException) {
            null
        }
        if (ready != null && AgentHandshake.matches(AgentHandshake.appProof(token, nonce, hello.nonce), ready.proof)) return hello
        explain(
            "A connection did not complete the handshake: check that the app uses the same token " +
                "(a restarted host has a new one).",
        )
        return null
    }

    private fun explain(why: String) {
        hint = why
        logOnce(why)
    }

    /** A refused peer retries for as long as it runs, so each message is logged once. */
    private fun logOnce(message: String) {
        if (logged.size < MAX_LOGGED && logged.add(message)) log(message)
    }

    /** For the terminal: without the control characters a peer could put in a name. */
    private fun printable(text: String): String = text.filterNot { it.isISOControl() }

    /** Tells a line-delimited app from a web page by the first byte. Anything else, such as an HTTP POST, is dropped. */
    private fun open(socket: Socket): AppChannel? {
        val input = socket.getInputStream().buffered()
        input.mark(1)
        val first = input.read()
        input.reset()
        return when (first) {
            '{'.code -> LineChannel(input, socket.getOutputStream())
            'G'.code -> acceptWebSocket(input, socket.getOutputStream(), allowedOrigins, ::refused)
            else -> null
        }
    }

    private fun refused(origin: String) {
        val shown = printable(origin).take(MAX_ORIGIN_LENGTH)
        hint = "A web page was refused because of its origin; the host's log (stderr) names it and how to allow it."
        logOnce("refused a web page from $shown; start the host with --allow-origin $shown to accept it")
    }

    override fun close() {
        val accepting = synchronized(this) {
            server?.close()
            acceptor
        }
        // Linux frees the port only once the blocked accept() has returned: a new host cannot bind it before that.
        accepting?.join(ACCEPT_STOP_MILLIS)
        sockets.forEach { it.close() }
        val _ = deadlines.shutdownNow()
    }
}
