package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.dialog.Dialog
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class PartTextTest {
    @Test
    fun textDrawsWithoutContent() = runComposeUiTest {
        setContent {
            Column {
                Field {
                    Column {
                        FieldLabel(text = "Email")
                        FieldDescription(text = "Work address")
                    }
                }
                FieldSet {
                    Column {
                        FieldLegend(text = "Contact")
                        FieldDescription(text = "How to reach you")
                    }
                }
                Field { FieldLabel(text = "Name") }
                Field { FieldLabel(text = "Phone") { BasicText("styled " + it.text) } }
                Dialog(defaultOpen = true) {
                    DialogContent {
                        Column {
                            DialogTitle(text = "Delete?")
                            DialogDescription(text = "For good.") { BasicText("styled $it") }
                        }
                    }
                }
            }
        }
        listOf("Email", "Work address", "Contact", "How to reach you", "Name", "styled Phone", "Delete?", "styled For good.")
            .forEach { onNodeWithText(it, useUnmergedTree = true).assertExists() }
    }
}
