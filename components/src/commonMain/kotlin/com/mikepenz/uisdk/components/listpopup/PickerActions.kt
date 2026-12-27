package com.mikepenz.uisdk.components.listpopup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import com.mikepenz.uisdk.components.common.AgentRefusal
import com.mikepenz.uisdk.components.common.agentHides
import com.mikepenz.uisdk.components.common.agentReplacement
import com.mikepenz.uisdk.components.common.withAgentItems
import com.mikepenz.uisdk.compose.semantics.AgentAction

/**
 * The named actions of a component whose root is no layout node, and which of its parts declares them. The bridge offers
 * a name only if one part declares it, so of the parts that are composed only the first of the lowest rank does.
 */
@Stable
internal class ActionHost {
    /** What the declaring part publishes; set before the parts compose. */
    var actions: List<AgentAction> = emptyList()

    private class Claim(val rank: Int)

    private val claims = mutableStateListOf<Claim>()

    /** For a part that may declare: [actions] while it is the one that does, else nothing. */
    @Composable
    fun actionsFor(rank: Int): List<AgentAction> {
        val claim = remember(rank) { Claim(rank) }
        DisposableEffect(claim) {
            claims.add(claim)
            onDispose { val _ = claims.remove(claim) }
        }
        return if (claims.minByOrNull { it.rank } === claim) actions else emptyList()
    }

    /** Whether a part of one of [ranks] is composed. */
    fun has(vararg ranks: Int): Boolean = claims.any { it.rank in ranks }
}

/**
 * What an agent's replacing choice of [values] leaves of [selected], handed to [run]: keys of [options] only, none of
 * them disabled, and with [multiple] the disabled ones already chosen stay. No [values] empties the choice. An option of
 * [picker] that its data hides from the agent cannot be named; one whose element is hidden counts as disabled. Neither
 * is taken out of a multiple choice, and a single choice of one is not emptied.
 */
internal fun <K : Any> agentReplace(
    picker: Picker<K>,
    options: List<Pair<K, Boolean>>,
    values: List<String>,
    selected: List<K>,
    multiple: Boolean,
    run: (List<K>) -> String?,
): String? {
    val disabled = options.filter { it.second }.mapTo(HashSet()) { it.first }
    fun hidden(key: K): Boolean = picker.hidesFromAgent(key) || agentHides(picker.list, key)
    fun fixed(key: K): Boolean = key in disabled || hidden(key)
    if (!multiple && values.isEmpty() && selected.any(::hidden)) return AgentRefusal.UNAVAILABLE
    return withAgentItems(values, options.map { it.first }.filterNot(picker::hidesFromAgent), ::fixed, multiple) { chosen ->
        run(if (multiple) agentReplacement(selected, chosen, ::fixed) else chosen)
    }
}

/** Every option of the data with whether it is disabled, as [agentReplace] takes them. */
internal fun <K : Any> Picker<K>.agentOptions(): List<Pair<K, Boolean>> = allOptions().map { it.value to it.disabled }
