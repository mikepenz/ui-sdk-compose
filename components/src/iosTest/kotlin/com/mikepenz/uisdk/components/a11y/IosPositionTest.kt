package com.mikepenz.uisdk.components.a11y

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.segmentedcontrol.SegmentedControl
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals

/** VoiceOver has no position of its own for these, so the items of the components say it. */
@OptIn(ExperimentalTestApi::class)
class IosPositionTest {
    private val fruit = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana"))

    @Test
    fun itemsSayWhereTheyAre() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    Tabs<String>(defaultValue = "a") {
                        TabsList { Column { listOf("a", "b").forEach { TabsTab(it, Modifier.size(40.dp, 20.dp)) {} } } }
                    }
                    RadioGroup<String>(defaultValue = "a") { Column { listOf("a", "b").forEach { Radio(it, Modifier.size(20.dp)) {} } } }
                    SegmentedControl<String>(defaultValue = "a") {
                        listOf("a", "b").forEach { SegmentedControlItem(it, Modifier.size(40.dp, 20.dp)) {} }
                    }
                    val options = rememberOptionList(fruit)
                    LazyColumn(Modifier.height(100.dp).optionList(options), options.listState) {
                        optionListItems(options) { Box(Modifier.size(40.dp, 20.dp).testTag("option").optionListItem(options, it.value)) }
                    }
                    Select(items = fruit, defaultOpen = true) {
                        SelectContent { Column { fruit.forEach { SelectItem(it.value, Modifier.size(40.dp, 20.dp)) {} } } }
                    }
                }
            }
        }
        assertPositions("tabs-tab", "radio", "segmented-control-item", "select-item")
    }

    /** On its own: an open menu hides the content of a popup under it. */
    @Test
    fun menuItemsSayWhereTheyAre() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Menu(defaultOpen = true) {
                    MenuContent { Column { listOf("new", "open").forEach { MenuItem(it, Modifier.size(40.dp, 20.dp)) {} } } }
                }
            }
        }
        assertPositions("menu-item")
    }

    private fun ComposeUiTest.assertPositions(vararg slots: String) {
        for (slot in slots) {
            val said = onAllNodes(hasSlot(slot)).fetchSemanticsNodes().map { it.config.getOrNull(SemanticsProperties.StateDescription) }
            assertEquals(listOf<String?>("1 of 2", "2 of 2"), said, slot)
        }
    }
}
