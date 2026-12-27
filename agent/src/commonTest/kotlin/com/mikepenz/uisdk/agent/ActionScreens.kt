package com.mikepenz.uisdk.agent

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.AgentArg
import com.mikepenz.uisdk.compose.semantics.AgentPartRole
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentLabel
import com.mikepenz.uisdk.compose.semantics.agentPart

/** A board of the app's own, with the state its actions change. */
internal class Board {
    /** What the actions were run with. */
    val ran = mutableListOf<String>()

    var actions by mutableStateOf<List<AgentAction>?>(null)
    var value by mutableStateOf<String?>(null)

    /** What an action answers. */
    var answer: String? = null

    fun action(
        name: String,
        vararg args: AgentArg,
        label: String? = "Board action",
        confirm: Boolean = false,
        allItems: Boolean = false,
    ): AgentAction = AgentAction(AgentActionSpec(name, args.toList(), confirm, allItems), label) { values ->
        ran += "$name$values"
        answer
    }

    /** `moveCard(card,column)`: a card of the board, and one of two columns. */
    fun move(label: String = "Move card"): AgentAction =
        action("moveCard", AgentArg("card", item = true), AgentArg("column", accepts = { it == "todo" || it == "done" }), label = label)
}

/** A card: an option of the board, with the value its actions get. */
@Composable
internal fun Card(
    value: String?,
    label: String,
    modifier: Modifier = Modifier,
    component: String = "board",
    content: @Composable () -> Unit = {},
) {
    Box(
        modifier.clickable {}.customPart(AgentPartRole.Item, component).agentPart(value = value).agentLabel(label),
    ) {
        Column {
            BasicText(label)
            content()
        }
    }
}

/** The root of a custom component, declaring [actions]. */
@Composable
internal fun BoardRoot(
    actions: List<AgentAction>,
    modifier: Modifier = Modifier,
    component: String = "board",
    label: String = "Board",
    value: String? = null,
    content: @Composable () -> Unit = {},
) {
    Column(
        modifier.customPart(AgentPartRole.Region, component, "board")
            .agentLabel(label)
            .agentPart(value = value)
            .agentActions(actions),
    ) { content() }
}

internal fun runStep(on: String, action: String, vararg values: String): String = "{\"on\":\"$on\",\"do\":\"run\",\"action\":\"$action\"" +
    values.takeIf { it.isNotEmpty() }?.joinToString(",", ",\"value\":[", "]") { "\"$it\"" }.orEmpty() + "}"
