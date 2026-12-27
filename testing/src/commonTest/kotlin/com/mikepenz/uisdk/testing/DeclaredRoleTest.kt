package com.mikepenz.uisdk.testing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menubar.Menubar
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertFalse

/**
 * Where an element says what it is (`uiRole`), the patterns go by that: something else under the root that looks alike is
 * not taken for one of the widget's parts.
 */
@OptIn(ExperimentalTestApi::class)
class DeclaredRoleTest {
    private fun ComposeUiTest.content(widget: @Composable () -> Unit) {
        setContent { Page { Column(Modifier.testTag("root")) { widget() } } }
    }

    private fun passes(pattern: UiPattern, widget: @Composable () -> Unit) = runComposeUiTest {
        content(widget)
        checkPattern(tagged("root"), pattern)
    }

    /** A button next to the widget: a Tab stop of its own. */
    @Composable
    private fun Elsewhere() {
        Box(Modifier.clickable {}.size(80.dp, 24.dp)) { BasicText("Elsewhere") }
    }

    @Test
    fun aListboxIsItsOptions() = passes(UiPattern.Listbox) {
        val list = rememberOptionList(listOf(ListOption("a", "Apple"), ListOption("b", "Banana")))
        LazyColumn(Modifier.height(200.dp).optionList(list), list.listState) {
            optionListItems(list) { option -> Box(Modifier.optionListItem(list, option.value)) { Named(option.label) } }
        }
        // A filter chip says it is selected too.
        Box(Modifier.semantics { selected = true }.clickable {}.size(80.dp, 24.dp)) { BasicText("Fresh") }
    }

    @Test
    fun aTreeIsItsTreeItems() = passes(UiPattern.Tree) {
        Tree(items = listOf(TreeItemData("src", "Source", listOf(TreeItemData("main", "Main"))), TreeItemData("docs", "Docs"))) {
            TreeItems { state -> TreeItemLabel { Named(state.value) } }
        }
        Box(
            Modifier.semantics {
                selected = false
                collectionItemInfo = CollectionItemInfo(0, 1, 0, 1)
            }.clickable {}.size(80.dp, 24.dp),
        ) { BasicText("A grid cell") }
    }

    @Test
    fun aToolbarIsWhatIsInIt() = passes(UiPattern.Toolbar) {
        Toolbar(Modifier.uiRole(UiRole.Toolbar)) {
            ToolbarButton({}) { Named("Cut") }
            ToolbarButton({}) { Named("Copy") }
        }
        Elsewhere()
    }

    @Test
    fun aMenubarIsWhatIsInIt() = passes(UiPattern.Menubar) {
        Menubar(Modifier.uiRole(UiRole.Menubar)) {
            listOf("File", "Edit").forEach { name ->
                Menu {
                    MenuTrigger(label = name) { Named(name) }
                    MenuContent { Column { MenuItem("$name-one") { Named("$name one") } } }
                }
            }
        }
        Elsewhere()
    }

    @Test
    fun aSliderRoleLeavesOtherRangesAlone() = passes(UiPattern.Slider) {
        Slider(defaultValue = 40.0) {
            SliderControl(Modifier.width(200.dp).height(20.dp)) {
                SliderTrack(Modifier.width(200.dp).height(20.dp)) {
                    SliderThumb(Modifier.size(20.dp).semantics { contentDescription = "Volume" }, 0)
                }
            }
        }
        // A level meter that happens to take focus.
        Box(Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo(0.3f, 0f..1f) }.focusable().size(20.dp))
    }

    @Test
    fun aTreeItemIsNoDisclosure() = passes(UiPattern.Disclosure) {
        Collapsible {
            Column {
                CollapsibleTrigger { Named("More") }
                CollapsiblePanel { Named("Details") }
            }
        }
        Tree(items = listOf(TreeItemData("src", "Source", listOf(TreeItemData("main", "Main"))))) {
            TreeItems { state -> TreeItemLabel { Named(state.value) } }
        }
    }

    @Test
    fun aMenuIsNotTheCollectionBeforeIt() = runComposeUiTest {
        content {
            Box(Modifier.testTag("table").semantics { collectionInfo = CollectionInfo(1, 1) }.size(20.dp))
            Column(Modifier.testTag("menu").uiRole(UiRole.Menu)) {
                Box(Modifier.testTag("item").uiRole(UiRole.MenuItem).clickable {}.size(60.dp, 20.dp)) { BasicText("New") }
            }
        }
        pressOn("item", Key.ShiftLeft)
        val message = failureOf { checkPattern(tagged("root"), UiPattern.Menu) }
        assertReports(message, "tag \"menu\"", "Escape should close it")
        assertFalse("tag \"table\"" in message, message)
    }

    /** A combobox that is a button: no editable text, so only its role says what it is. */
    @Test
    fun aComboboxIsFoundByItsRole() = runComposeUiTest {
        content {
            var open by remember { mutableStateOf(false) }
            Box(
                Modifier.testTag("box").uiRole(UiRole.Combobox, label = "Fruit").clickable { open = !open }.size(80.dp, 24.dp),
            )
        }
        val message = failureOf { checkPattern(tagged("root"), UiPattern.Combobox) }
        assertReports(message, "tag \"box\"", "does not say whether its list is open")
        assertReports(message, "tag \"box\"", "ArrowDown should open its list")
    }

    @Test
    fun anAlertDialogRoleSaysItIsOne() = runComposeUiTest {
        content { Box(Modifier.testTag("dialog").uiRole(UiRole.AlertDialog, label = "Delete?").size(80.dp, 24.dp)) }
        val message = failureOf { checkPattern(tagged("root"), UiPattern.AlertDialog) }
        assertReports(message, "tag \"dialog\"", "does not say it is modal")
        assertFalse("is an alert dialog" in message, message)
    }
}
