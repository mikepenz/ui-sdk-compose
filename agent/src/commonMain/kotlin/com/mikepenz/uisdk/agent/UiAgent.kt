package com.mikepenz.uisdk.agent

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.agent.protocol.AgentCallReceived
import com.mikepenz.uisdk.agent.protocol.AgentReply
import com.mikepenz.uisdk.agent.protocol.AgentRequestHandler
import com.mikepenz.uisdk.agent.protocol.AgentToolSpec
import com.mikepenz.uisdk.agent.protocol.AgentTools
import com.mikepenz.uisdk.compose.semantics.AgentRegistry
import com.mikepenz.uisdk.compose.semantics.LocalAgentRegistry
import com.mikepenz.uisdk.compose.semantics.agentNode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** One step of `ui_act`, as [AgentPolicy.allow] is asked about it. */
public class AgentStep(
    public val ref: String,
    public val kind: String,
    /** The control's label, or the option the step names. */
    public val label: String?,
    /** `click`, `set`, `toggle`, `open`, `close` or `run`. */
    public val action: String,
    /**
     * The values of a `set`, redacted for secret fields; the arguments of a `run` as the action gets them (an option an
     * argument names by its value).
     */
    public val values: List<String>,
    /**
     * The reason given by `Modifier.agentConfirm`, if the control has one. For a `run`: every reason on the component, on
     * what is inside it and on the options it names or changes, and its label when the action always asks, joined by `; `.
     */
    public val confirm: String?,
    /** The named action of a `run`, else `null`. */
    public val name: String? = null,
    /** What a person reads for that action, as the app wrote it; `null` for the library's own actions. */
    public val actionLabel: String? = null,
    /** The component of that action: with [name] the `component.name` that [AgentPolicy.actions] lists. */
    public val component: String? = null,
    /**
     * [values] as a person reads them, one for each and in the same order: where a value stands for an option, that
     * option's label (`Share > Email` for one in a submenu), else the value. Show these and act on [values]. Redacted
     * wherever [values] are, and for an option that is secret; a hidden option is never named here.
     */
    public val labels: List<String> = values,
)

/** What an agent may do. */
public class AgentPolicy(
    /**
     * Asked before every step, and again before a step presses a confirm-marked control it did not name (an option of
     * a menu, a checkbox of a group); `false` refuses it. Without it every step is allowed, except on controls marked with
     * `agentConfirm`, which are then refused. For those, returning `true` answers for the user: ask them first.
     */
    public val allow: (suspend (AgentStep) -> Boolean)? = null,
    /** How long a step may keep changing the screen before the reply says `pending`. */
    public val settleTimeout: Duration = 5.seconds,
    /**
     * How long after a `ui_act` call arrived [allow] may still answer. It is then cancelled and the step refused, so nothing runs
     * after the agent has given up. Keep it below the host's `--timeout` (60 s by default).
     */
    public val approvalTimeout: Duration = 45.seconds,
    /**
     * The named actions an agent may run, as `component.name` (`board.moveCard`). Empty by default: no action is listed
     * or runs until the app lists it here. A listed one is still asked about through [allow] like any step, and is never
     * offered on or around anything secret.
     */
    public val actions: Set<String> = emptySet(),
)

/**
 * Lets an agent read and operate the UI: `ui_snapshot`, `ui_act` and `ui_query`. Put [UiAgentRoot] around the app.
 * Calls run one after another.
 *
 * [registry] is what parts below [UiAgentRoot] report to; [source] overrides where the UI is read from (by default the
 * semantics tree on desktop and Android, the registry on iOS and web).
 */
public class UiAgent(
    policy: AgentPolicy = AgentPolicy(),
    public val registry: AgentRegistry = AgentRegistry(),
    source: UiSource? = null,
) : AgentRequestHandler {
    /** May be replaced at any time. */
    public var policy: AgentPolicy = policy

    private val engine = Engine(source ?: platformUiSource(registry)) { this.policy }
    private val queue = Mutex()

    /** Name, description and JSON Schema of every tool [handle] takes; the host offers the same over MCP. */
    public fun tools(): List<AgentToolSpec> = AgentTools.all

    override suspend fun handle(tool: String, argumentsJson: String): AgentReply {
        // Read before queueing: a call that waited for another one has that much less time to be approved.
        val received = currentCoroutineContext()[AgentCallReceived]?.mark ?: TimeSource.Monotonic.markNow()
        return queue.withLock { run(tool, argumentsJson, received) }
    }

    private suspend fun run(tool: String, argumentsJson: String, received: TimeMark): AgentReply =
        try {
            val arguments = argumentsJson.ifBlank { "{}" }.let { text ->
                runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
                    ?: throw AgentFailure("arguments must be a JSON object")
            }
            when (tool) {
                "ui_snapshot" -> AgentReply(engine.snapshot(parseSnapshot(arguments)))
                "ui_act" -> engine.act(parseSteps(arguments), received).let { (text, failed) -> AgentReply(text, failed) }
                "ui_query" -> AgentReply(engine.query(parseQuery(arguments), received))
                else -> AgentReply("unknown tool \"$tool\"", isError = true)
            }
        } catch (e: AgentFailure) {
            AgentReply(e.message.orEmpty(), isError = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // A callback of the app that throws must not take the connection down with it.
            AgentReply("the app failed: ${e::class.simpleName}: ${e.message.orEmpty().clip(200)}", isError = true)
        }
}

/** Creates the agent of a composition; [policy] follows recompositions. */
@Composable
public fun rememberUiAgent(policy: AgentPolicy = AgentPolicy()): UiAgent {
    val agent = remember { UiAgent(policy) }
    // Not through a state: writing one here that the same scope reads would recompose it on every frame, forever.
    SideEffect { agent.policy = policy }
    return agent
}

/** Observes the UI below it for [agent]. Put it around the app, outside its `PopupHost`. */
@Composable
public fun UiAgentRoot(agent: UiAgent, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAgentRegistry provides agent.registry) {
        Box(modifier.agentNode(), propagateMinConstraints = true) { content() }
    }
}
