package com.mikepenz.uisdk.compose.semantics

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class UiRoleTest {
    private fun androidx.compose.ui.test.ComposeUiTest.config(modifier: Modifier): SemanticsConfiguration {
        setContent { Box(Modifier.testTag("n").then(modifier)) }
        return onNodeWithTag("n").fetchSemanticsNode().config
    }

    private fun <T> SemanticsConfiguration.prop(key: androidx.compose.ui.semantics.SemanticsPropertyKey<T>): T? =
        getOrNull(key)

    @Test
    fun listboxIsAGroupWithCollectionInfo() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Listbox, count = 4, label = "Fruit"))
        val info = c.prop(SemanticsProperties.CollectionInfo)!!
        assertEquals(4, info.rowCount)
        assertEquals(1, info.columnCount)
        assertEquals(listOf("Fruit"), c.prop(SemanticsProperties.ContentDescription))
        assertTrue(c.contains(SemanticsProperties.SelectableGroup))
    }

    @Test
    fun optionCarriesSelectedAndItemInfo() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Option, selected = true, index = 2, count = 5))
        assertEquals(true, c.prop(SemanticsProperties.Selected))
        val item = c.prop(SemanticsProperties.CollectionItemInfo)!!
        assertEquals(2, item.rowIndex)
        assertEquals(0, item.columnIndex)
        assertNull(c.prop(SemanticsProperties.Role))
    }

    @Test
    fun unselectedOptionReportsFalse() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Option, selected = false))
        assertEquals(false, c.prop(SemanticsProperties.Selected))
        assertNull(c.prop(SemanticsProperties.CollectionItemInfo))
    }

    @Test
    fun tabUsesTabRoleAndSelected() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Tab, selected = true))
        assertEquals(Role.Tab, c.prop(SemanticsProperties.Role))
        assertEquals(true, c.prop(SemanticsProperties.Selected))
    }

    @Test
    fun tabListIsASelectableGroup() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.TabList))
        assertTrue(c.contains(SemanticsProperties.SelectableGroup))
        assertNull(c.prop(SemanticsProperties.Role))
    }

    @Test
    fun menuItemIsAButtonAndOptionallyCheckable() = runComposeUiTest {
        val plain = config(Modifier.uiRole(UiRole.MenuItem))
        assertEquals(Role.Button, plain.prop(SemanticsProperties.Role))
        assertNull(plain.prop(SemanticsProperties.ToggleableState))
    }

    @Test
    fun checkableMenuItemExposesToggleState() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.MenuItem, checked = true))
        assertEquals(ToggleableState.On, c.prop(SemanticsProperties.ToggleableState))
    }

    @Test
    fun treeAndTreeItem() = runComposeUiTest {
        val tree = config(Modifier.uiRole(UiRole.Tree, count = 7))
        assertEquals(7, tree.prop(SemanticsProperties.CollectionInfo)!!.rowCount)
    }

    @Test
    fun treeItemDescribesExpansionAndLevel() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.TreeItem, selected = false, expanded = true, level = 2, index = 3))
        assertEquals("Expanded, Level 2", c.prop(SemanticsProperties.StateDescription))
        assertEquals(3, c.prop(SemanticsProperties.CollectionItemInfo)!!.rowIndex)
        assertEquals(false, c.prop(SemanticsProperties.Selected))
    }

    @Test
    fun collapsedTreeItemAndCustomText() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.TreeItem, expanded = false, collapsedText = "Zugeklappt"))
        assertEquals("Zugeklappt", c.prop(SemanticsProperties.StateDescription))
    }

    @Test
    fun sliderMapsToProgressRange() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Slider, valueNow = 30f, valueRange = 0f..100f, steps = 9, stateDescription = "30 percent"))
        assertEquals(ProgressBarRangeInfo(30f, 0f..100f, 9), c.prop(SemanticsProperties.ProgressBarRangeInfo))
        assertEquals("30 percent", c.prop(SemanticsProperties.StateDescription))
    }

    @Test
    fun sliderValueIsClampedIntoTheRange() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Slider, valueNow = 500f, valueRange = 0f..100f))
        assertEquals(100f, c.prop(SemanticsProperties.ProgressBarRangeInfo)!!.current)
    }

    @Test
    fun switchMapsToSwitchRoleAndToggleState() = runComposeUiTest {
        val on = config(Modifier.uiRole(UiRole.Switch, checked = true))
        assertEquals(Role.Switch, on.prop(SemanticsProperties.Role))
        assertEquals(ToggleableState.On, on.prop(SemanticsProperties.ToggleableState))
    }

    @Test
    fun uncheckedSwitchIsOff() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Switch, checked = false))
        assertEquals(ToggleableState.Off, c.prop(SemanticsProperties.ToggleableState))
    }

    @Test
    fun checkboxSupportsMixedState() = runComposeUiTest {
        val mixed = config(Modifier.uiRole(UiRole.Checkbox, mixed = true))
        assertEquals(Role.Checkbox, mixed.prop(SemanticsProperties.Role))
        assertEquals(ToggleableState.Indeterminate, mixed.prop(SemanticsProperties.ToggleableState))
    }

    @Test
    fun radioIsARadioButtonWithSelected() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Radio, selected = true))
        assertEquals(Role.RadioButton, c.prop(SemanticsProperties.Role))
        assertEquals(true, c.prop(SemanticsProperties.Selected))
    }

    @Test
    fun radioGroupIsASelectableGroup() = runComposeUiTest {
        assertTrue(config(Modifier.uiRole(UiRole.RadioGroup)).contains(SemanticsProperties.SelectableGroup))
    }

    @Test
    fun dialogUsesPaneTitle() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Dialog, label = "Delete file?"))
        assertEquals("Delete file?", c.prop(SemanticsProperties.PaneTitle))
        assertNull(c.prop(SemanticsProperties.ContentDescription))
    }

    @Test
    fun alertIsAnAssertiveLiveRegionAndStatusIsPolite() = runComposeUiTest {
        assertEquals(LiveRegionMode.Assertive, config(Modifier.uiRole(UiRole.Alert)).prop(SemanticsProperties.LiveRegion))
    }

    @Test
    fun statusIsAPoliteLiveRegion() = runComposeUiTest {
        assertEquals(LiveRegionMode.Polite, config(Modifier.uiRole(UiRole.Status)).prop(SemanticsProperties.LiveRegion))
    }

    @Test
    fun buttonIsAButtonRoleWithoutAClick() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Button, label = "Add"))
        assertEquals(Role.Button, c.prop(SemanticsProperties.Role))
        assertEquals(listOf("Add"), c.prop(SemanticsProperties.ContentDescription))
        assertFalse(c.contains(SemanticsActions.OnClick))
    }

    @Test
    fun spinnerIsAValuePickerWithItsRange() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.Spinner, valueNow = 120f, valueRange = 0f..100f, stateDescription = "22:30"))
        assertEquals(Role.ValuePicker, c.prop(SemanticsProperties.Role))
        assertEquals(ProgressBarRangeInfo(100f, 0f..100f, 0), c.prop(SemanticsProperties.ProgressBarRangeInfo))
        assertEquals("22:30", c.prop(SemanticsProperties.StateDescription))
    }

    @Test
    fun alertDialogUsesPaneTitle() = runComposeUiTest {
        val c = config(Modifier.uiRole(UiRole.AlertDialog, label = "Delete file?"))
        assertEquals("Delete file?", c.prop(SemanticsProperties.PaneTitle))
        assertNull(c.prop(SemanticsProperties.ContentDescription))
    }

    @Test
    fun everyRoleIsWrittenToTheKey() = runComposeUiTest {
        setContent { Column { UiRole.entries.forEach { Box(Modifier.testTag(it.name).uiRole(it)) } } }
        UiRole.entries.forEach { assertEquals(it, onNodeWithTag(it.name).fetchSemanticsNode().config.getOrNull(UiRoleKey), it.name) }
    }

    @Test
    fun rolesWithoutAComposeRoleSetNone() = runComposeUiTest {
        val roles = listOf(UiRole.Group, UiRole.Toolbar, UiRole.Menubar, UiRole.Combobox)
        setContent { Column { roles.forEach { Box(Modifier.testTag(it.name).uiRole(it, label = it.name)) } } }
        roles.forEach {
            val c = onNodeWithTag(it.name).fetchSemanticsNode().config
            assertNull(c.getOrNull(SemanticsProperties.Role), it.name)
            assertEquals(listOf(it.name), c.getOrNull(SemanticsProperties.ContentDescription), it.name)
        }
    }

    @Test
    fun disabledFlagIsExposed() = runComposeUiTest {
        // One scene: Android allows setContent only once.
        setContent {
            Column {
                Box(Modifier.testTag("disabled").uiRole(UiRole.Tab, disabled = true))
                Box(Modifier.testTag("enabled").uiRole(UiRole.Tab, selected = false))
            }
        }
        assertTrue(onNodeWithTag("disabled").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled))
        assertFalse(onNodeWithTag("enabled").fetchSemanticsNode().config.contains(SemanticsProperties.Disabled))
    }
}
