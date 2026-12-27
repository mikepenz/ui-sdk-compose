package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.toggle.ToggleGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** An item of a group honours the disabled `Field` that wraps that item alone. */
@OptIn(ExperimentalTestApi::class)
class ItemFieldDisabledTest {
    private val log = mutableListOf<Any?>()

    private fun itemIsDisabled(group: @Composable (item: Modifier, other: Modifier) -> Unit) = runComposeUiTest {
        setContent { Column { group(Modifier.testTag("off").size(30.dp), Modifier.testTag("on").size(30.dp)) } }
        click("off")
        assertEquals(emptyList(), log)
        assertTrue(SemanticsProperties.Disabled in onNodeWithTag("off").fetchSemanticsNode().config)
        click("on")
        assertEquals(1, log.size)
    }

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun radio() = itemIsDisabled { off, on ->
        RadioGroup<String>(onValueChange = { v, _ -> log += v }) {
            Column {
                Field(disabled = true) { this@RadioGroup.Radio("a", off) { Box(Modifier.size(10.dp)) } }
                Field { this@RadioGroup.Radio("b", on) { Box(Modifier.size(10.dp)) } }
            }
        }
    }

    @Test
    fun segmentedControl() = itemIsDisabled { off, on ->
        SegmentedControl<String>(onValueChange = { v, _ -> log += v }) {
            Column {
                Field(disabled = true) { this@SegmentedControl.SegmentedControlItem("a", off) { Box(Modifier.size(10.dp)) } }
                SegmentedControlItem("b", on) { Box(Modifier.size(10.dp)) }
            }
        }
    }

    @Test
    fun toggleGroup() = itemIsDisabled { off, on ->
        ToggleGroup<String>(onValueChange = { v, _ -> log.add(v) }) {
            Column {
                Field(disabled = true) { this@ToggleGroup.Toggle("a", off) { Box(Modifier.size(10.dp)) } }
                Toggle("b", on) { Box(Modifier.size(10.dp)) }
            }
        }
    }
}
