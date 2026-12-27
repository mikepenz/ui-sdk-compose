package com.mikepenz.uisdk.components.radio

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.ReplacedParts
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.roving.press
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RadioPartsTest {
    private val parts = ReplacedParts()
    private val heard = mutableListOf<Pair<String?, RadioGroupReason>>()
    private var held: RadioGroupApi<String>? = null

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent { Own() }
        with(parts) { assertReplaceable("radio-group", "radio", "radio-indicator") }
    }

    @Test
    fun ownRadiosJoinTheGroup() = runComposeUiTest {
        parts.own = true
        setContent { Own() }
        onAllNodes(hasSlot("radio")).onLast().performMouseInput { click() }
        onAllNodes(hasSlot("radio")).onLast().focus()
        press(Key.DirectionUp)
        assertEquals(listOf<Pair<String?, RadioGroupReason>>(
            "b" to RadioGroupReason.ItemPress,
            "a" to RadioGroupReason.ListNavigation,
        ), heard)
        runOnIdle { val _ = held?.setValue("b") }
        assertEquals("b" to RadioGroupReason.Imperative, heard.last())
    }

    @Test
    fun theIndicatorStateFollowsReadOnly() = runComposeUiTest {
        var readOnly by mutableStateOf(false)
        var seen: Boolean? = null
        setContent {
            RadioGroup<String>(defaultValue = "a", readOnly = readOnly) {
                Radio("a") { RadioIndicator { seen = it.readOnly } }
            }
        }
        assertEquals(false, seen)
        readOnly = true
        waitForIdle()
        assertEquals(true, seen)
    }

    @androidx.compose.runtime.Composable
    private fun Own() {
        RadioGroup<String>(
            modifier = parts.modifier("radio-group"),
            defaultValue = "a",
            onValueChange = { value, details -> heard += value to details.reason },
            render = parts.render("radio-group") { modifier, _, content -> Column(modifier) { content() } },
        ) {
            held = api
            for (value in listOf("a", "b")) {
                Radio(value, parts.modifier("radio").size(20.dp), render = parts.render("radio")) {
                    RadioIndicator(parts.modifier("radio-indicator"), keepMounted = true, render = parts.render("radio-indicator")) {
                        BasicText(api.value.orEmpty())
                    }
                }
            }
        }
    }
}
