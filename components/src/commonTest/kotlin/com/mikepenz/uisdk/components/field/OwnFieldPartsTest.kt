package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.hasFocus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.form.Form
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.components.listpopup.ownElement
import com.mikepenz.uisdk.components.listpopup.strayElement
import com.mikepenz.uisdk.components.listpopup.withheld
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OwnFieldPartsTest {
    @Test
    fun ownPartsOfAFieldNameAndDescribeItsControl() = runComposeUiTest {
        setContent {
            Form(render = ownElement("form")) {
                FieldSet(render = ownElement("set")) {
                    Column {
                        FieldLegend(render = ownElement("legend")) { BasicText("Account") }
                        FieldGroup(render = ownElement("group")) {
                            Field(invalid = true, render = ownElement("field")) {
                                Column {
                                    FieldLabel(text = "Name", render = ownElement("label")) { BasicText("Name") }
                                    Input(Modifier.testTag("input").size(100.dp, 24.dp))
                                    FieldDescription(text = "As on the card", render = ownElement("description")) { BasicText("d") }
                                    FieldError(message = "Required", render = ownElement("error")) { BasicText(it.message.orEmpty()) }
                                }
                            }
                        }
                    }
                }
            }
        }
        for ((tag, slot) in listOf(
            "form" to "form",
            "set" to "field-set",
            "legend" to "field-legend",
            "group" to "field-group",
            "field" to "field",
            "label" to "field-label",
            "description" to "field-description",
            "error" to "field-error",
        )) {
            assertEquals(slot, onNodeWithTag(tag).prop(UiSlotKey))
        }
        assertEquals(listOf("Name", "As on the card"), onNodeWithTag("input").prop(SemanticsProperties.ContentDescription))
        assertEquals("Required", onNodeWithTag("input").prop(SemanticsProperties.Error))
        onNodeWithTag("label").performMouseInput { click() }
        waitForIdle()
        assertTrue(onNodeWithTag("input").hasFocus())
    }

    @Test
    fun anOwnLabelAroundAControlStillLabelsIt() = runComposeUiTest {
        setContent {
            Column {
                Field {
                    FieldLabel(text = "Name", render = ownElement("label")) {
                        Row { Input(Modifier.testTag("input").size(100.dp, 24.dp)) }
                    }
                }
                Field { FieldLabel(Modifier.agentSecret(), render = strayElement("stray")) {} }
            }
        }
        assertEquals("field-label", onNodeWithTag("label").prop(UiSlotKey))
        assertEquals(listOf("Name"), onNodeWithTag("input").prop(SemanticsProperties.ContentDescription))
        onNodeWithTag("stray", useUnmergedTree = true).assert(withheld)
    }
}
