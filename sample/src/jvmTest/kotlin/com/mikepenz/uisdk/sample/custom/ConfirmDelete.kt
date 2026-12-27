package com.mikepenz.uisdk.sample.custom

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.components.primitive.PartFocus
import com.mikepenz.uisdk.components.primitive.PartPress
import com.mikepenz.uisdk.components.primitive.PrimitiveBuilder
import com.mikepenz.uisdk.components.primitive.UiPrimitive
import com.mikepenz.uisdk.components.primitive.uiPart
import com.mikepenz.uisdk.compose.popup.PopupContent
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.core.popup.dialogPreset

// A consumer's own confirmation dialog, written with public API only: a button that opens a modal popup, whose two
// buttons answer and close it.

object ConfirmDeleteParts {
    private val builder = PrimitiveBuilder("confirm-delete")
    val root = builder.part()

    // The trigger is the one Tab stop of the closed component; the answers are Tab stops of their own.
    val trigger = builder.part(
        "trigger", role = UiRole.Button, focus = PartFocus.TabStop, press = PartPress.Press, labelRequired = true,
    )
    val cancel = builder.part(
        "cancel", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press, labelRequired = true,
    )
    val confirm = builder.part(
        "confirm", role = UiRole.Button, focus = PartFocus.TabStopEach, press = PartPress.Press, labelRequired = true,
    )
    val definition = builder.build()
}

@Composable
fun ConfirmDelete(
    label: String,
    question: String,
    cancelLabel: String?,
    confirmLabel: String,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    button: @Composable (text: String) -> Unit,
) {
    UiPrimitive(ConfirmDeleteParts.definition) {
        val popup = rememberPopup(dialogPreset)
        Column(modifier.uiPart(ConfirmDeleteParts.root)) {
            Column(
                Modifier.uiPart(
                    ConfirmDeleteParts.trigger,
                    label = label,
                    expanded = popup.open,
                    onPress = {
                        val _ = popup.open()
                    },
                ),
            ) { button(label) }
            PopupContent(popup, title = question) {
                Column {
                    Column(
                        Modifier.uiPart(
                            ConfirmDeleteParts.cancel,
                            label = cancelLabel,
                            onPress = {
                                val _ = popup.close()
                            },
                        ),
                    ) { button(cancelLabel.orEmpty()) }
                    Column(
                        Modifier.uiPart(
                            ConfirmDeleteParts.confirm,
                            label = confirmLabel,
                            onPress = {
                                onDelete()
                                val _ = popup.close()
                            },
                        ),
                    ) { button(confirmLabel) }
                }
            }
        }
    }
}
