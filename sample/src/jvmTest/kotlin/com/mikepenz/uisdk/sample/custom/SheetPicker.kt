package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.overlay.TrapFocus
import com.mikepenz.uisdk.components.overlay.sheetSwipe
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.popupInside
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.AgentAction
import com.mikepenz.uisdk.compose.semantics.AgentActionSpec
import com.mikepenz.uisdk.compose.semantics.agentActions
import com.mikepenz.uisdk.compose.semantics.agentBusy
import com.mikepenz.uisdk.compose.semantics.agentOption
import com.mikepenz.uisdk.compose.semantics.hiddenAgentOptions
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.popup.PopupReason
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.popoverPreset

// A consumer's own picker: a popover, shown as a sheet that swipes away, with a clear button beside its trigger.

/** Picks several of [options]; [onPayload] hears which section the trigger asked for. */
@Composable
fun SheetPicker(
    options: List<String>,
    selected: Set<String>,
    onSelectedChange: (Set<String>) -> Unit,
    busy: Boolean = false,
    onOpenChange: (Boolean, ChangeDetails<PopupReason>) -> Unit = { _, _ -> },
    onPayload: (Any?) -> Unit = {},
) {
    val popup = rememberPopup(
        popoverPreset,
        presentation = Presentation.Sheet,
        onOpenChange = onOpenChange,
        onPayloadChange = { payload, _ -> onPayload(payload) },
    )
    val component = remember { Any() }
    val selectAll = AgentAction(AgentActionSpec("selectAll", allItems = true), label = "Select all") {
        // What is hidden from the agent stays as it is.
        onSelectedChange(selected + options.filter { (component to it) !in hiddenAgentOptions() })
        null
    }
    Column(
        Modifier.agentActions(listOf(selectAll))
            .then(if (busy) Modifier.agentBusy().semantics { stateDescription = "Loading" } else Modifier),
    ) {
        Box(Modifier.testTag("trigger").size(80.dp, 30.dp).popupTrigger(popup, payload = "all")) { BasicText("Pick") }
        Box(Modifier.testTag("clear").popupInside(popup).size(80.dp, 30.dp).press { onSelectedChange(emptySet()) }) { BasicText("Clear") }
    }
    PopupContent(popup) {
        TrapFocus(popup) {
            Column(Modifier.testTag("panel").sheetSwipe(popup).size(300.dp, 200.dp)) {
                options.forEach { option ->
                    Box(
                        Modifier.testTag(option).size(100.dp, 30.dp)
                            .agentOption(component to option)
                            .semantics { this.selected = option in selected }
                            .press { onSelectedChange(if (option in selected) selected - option else selected + option) },
                    ) { BasicText(option) }
                }
            }
        }
    }
}
