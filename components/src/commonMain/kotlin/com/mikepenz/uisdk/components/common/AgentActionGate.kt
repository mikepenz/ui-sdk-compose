package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.compose.change.ControllableState
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.agentOption
import com.mikepenz.uisdk.compose.semantics.hiddenAgentOptions
import com.mikepenz.uisdk.core.change.ChangeResult
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.withSource

// The named agent actions of the shipped components. An agent calls these, so everything here fails closed: an action
// does no more than a person could do now. The bridge has its own checks (policy, secrets, confirmation, argument
// form); none of them knows that a component is read-only, which keys it holds, or that its callback refused.

/** What a shipped action answers when it does nothing. No answer ever repeats an argument. */
internal object AgentRefusal {
    const val DISABLED = "it is disabled"
    const val READ_ONLY = "it is read-only"
    const val ARGUMENTS = "it does not take these arguments"
    const val CANCELED = "the change was refused"
    const val OUT_OF_RANGE = "the value is out of range"
    const val OFF_STEP = "the value is not on a step"
    const val UNAVAILABLE = "that is not possible now"
    const val NO_OPTION = "it has no such option"
    const val AMBIGUOUS_OPTION = "more than one option has that value"
    const val DISABLED_OPTION = "an option it names is disabled"
    const val ONE_OPTION = "it takes one option"
}

/**
 * Makes the named actions of one component. [disabled] and [readOnly] are asked each time an action runs. Get one with
 * [rememberAgentActionGate], and publish the actions with `Modifier.agentActions` on the element that carries the
 * component's `uiSlot`: the bridge takes the component name of the permission from that slot.
 */
@Stable
internal class AgentActionGate(private val disabled: () -> Boolean, private val readOnly: () -> Boolean) {
    /**
     * The action [name] with [args]. [run] is reached only when the component is enabled, is not read-only if the action
     * [changesValue], and the arguments have the declared count and form. It runs under [ChangeSource.Agent], so also a
     * controller method that names its own source reports that one, and returns `null` when done, else an [AgentRefusal].
     *
     * [changesValue] is `false` only for what a person can do to a read-only component: opening it, moving through pages.
     * [confirm], [allItems] and [unnamedItems] are those of [AgentActionSpec].
     */
    fun action(
        name: String,
        vararg args: AgentArg,
        changesValue: Boolean = true,
        confirm: Boolean = false,
        allItems: Boolean = false,
        unnamedItems: Boolean = false,
        run: (List<String>) -> String?,
    ): AgentAction {
        val spec = AgentActionSpec(name, args.toList(), confirm, allItems, unnamedItems)
        return AgentAction(spec, label = null) { values ->
            when {
                disabled() -> AgentRefusal.DISABLED
                changesValue && readOnly() -> AgentRefusal.READ_ONLY
                !spec.takes(values) -> AgentRefusal.ARGUMENTS
                else -> withSource(ChangeSource.Agent) { run(values) }
            }
        }
    }

    /** [action] with one argument, `true` or `false`: `setChecked`, `setOpen`, `setPressed`... */
    fun booleanAction(name: String, argument: String, changesValue: Boolean = true, run: (Boolean) -> String?): AgentAction =
        action(name, AgentArg(argument, accepts = { it == "true" || it == "false" }), changesValue = changesValue) { values ->
            run(values.single() == "true")
        }
}

/** The [AgentActionGate] of a component, which reads the [disabled] and [readOnly] of the latest composition. */
@Composable
internal fun rememberAgentActionGate(disabled: Boolean, readOnly: Boolean): AgentActionGate {
    val off = rememberUpdatedState(disabled)
    val locked = rememberUpdatedState(readOnly)
    return remember { AgentActionGate({ off.value }, { locked.value }) }
}

/** The count and each value's form again: the action is a semantics property that anything can call. */
private fun AgentActionSpec.takes(values: List<String>): Boolean {
    val rest = args.lastOrNull()?.rest == true
    val required = if (rest) args.size - 1 else args.size
    if (values.size < required || (!rest && values.size > required)) return false
    return values.withIndex().all { (index, value) ->
        val arg = args.getOrElse(index) { args.last() }
        // An item arrives as the value of its option, which may be longer than the name it was asked for by.
        (arg.item || value.length <= arg.maxLength) && arg.accepts(value)
    }
}

private val PLAIN_NUMBER = Regex("-?[0-9]+(\\.[0-9]+)?")

/** A finite number written as digits with an optional sign and fraction, else `null`: no `NaN`, exponent or hex. */
internal fun agentNumberOrNull(value: String): Double? =
    value.takeIf(PLAIN_NUMBER::matches)?.toDoubleOrNull()?.takeIf { it.isFinite() }

/** An argument that is a number as [agentNumberOrNull] reads it. Range and step are for the action to check. */
internal fun agentNumberArg(name: String, rest: Boolean = false): AgentArg =
    AgentArg(name, rest = rest, accepts = { agentNumberOrNull(it) != null })

// ---- options -------------------------------------------------------------------------------------------------------------------

/**
 * How the key of an option is written as an argument. The option's part has to publish it as its agent value
 * (`agentPart(value = agentItemValue(key))`), and its data as `AgentItem.value`: the bridge refuses an option without
 * one.
 */
internal fun agentItemValue(key: Any): String = key.toString()

/**
 * Runs [run] with the keys among [keys] that [values] stand for, in the order named and without repeats. Nothing runs
 * when a value stands for no key or for more than one, when a key is [disabled], or when there are several and the
 * component does not take [multiple].
 *
 * [keys] are what the component has now (its data, or its registered parts), never anything made from the argument.
 */
internal fun <K : Any> withAgentItems(
    values: List<String>,
    keys: Iterable<K>,
    disabled: (K) -> Boolean,
    multiple: Boolean,
    run: (List<K>) -> String?,
): String? {
    val known = keys.distinct().groupBy(::agentItemValue)
    val named = values.distinct().map { value ->
        val matches = known[value] ?: return AgentRefusal.NO_OPTION
        val key = matches.singleOrNull() ?: return AgentRefusal.AMBIGUOUS_OPTION
        if (disabled(key)) return AgentRefusal.DISABLED_OPTION
        key
    }
    if (!multiple && named.size > 1) return AgentRefusal.ONE_OPTION
    return run(named)
}

/** [withAgentItems] for an argument that names exactly one option. */
internal fun <K : Any> withAgentItem(value: String, keys: Iterable<K>, disabled: (K) -> Boolean, run: (K) -> String?): String? =
    withAgentItems(listOf(value), keys, disabled, multiple = false) { run(it.single()) }

/**
 * What replacing a multiple choice of [selected] by [chosen] may leave: a person cannot take a [disabled] option out of
 * it, so those stay.
 */
internal fun <K : Any> agentReplacement(selected: Iterable<K>, chosen: Iterable<K>, disabled: (K) -> Boolean): List<K> =
    (chosen + selected.filter(disabled)).distinct()

// ---- hidden options ------------------------------------------------------------------------------------------------------------

/** The identity of the option [key] of [component], an object of one instance, as `agentOption` takes it. */
private data class AgentOptionId(val component: Any, val key: Any)

/** Marks the element of the option [key] of [component], so that [agentHides] can tell that an agent does not see it. */
internal fun Modifier.agentOption(component: Any, key: Any): Modifier = agentOption(AgentOptionId(component, key))

/**
 * Whether the option [key] of [component] is hidden from the agent whose action runs. An action leaves such an option as
 * it is, like one a person cannot change.
 */
internal fun agentHides(component: Any, key: Any): Boolean = AgentOptionId(component, key) in hiddenAgentOptions()

// ---- outcome -------------------------------------------------------------------------------------------------------------------

/** An action's answer to a change: only a canceled one, controlled or not, is a failure. */
internal fun ChangeResult.agentAnswer(): String? = if (this == ChangeResult.Refused) AgentRefusal.CANCELED else null

/** Requests [newValue] as an agent's change and answers for the action. */
internal fun <T, R : Any> ControllableState<T, R>.agentRequest(newValue: T, reason: R): String? =
    request(newValue, reason, ChangeSource.Agent).agentAnswer()

/**
 * [agentAnswer] where the change is only reachable through a yes-or-no method, whose `false` also means "nothing to
 * change": with [isThere] already, nothing is called.
 */
internal fun agentChange(isThere: Boolean, change: () -> Boolean): String? = if (isThere || change()) null else AgentRefusal.CANCELED
