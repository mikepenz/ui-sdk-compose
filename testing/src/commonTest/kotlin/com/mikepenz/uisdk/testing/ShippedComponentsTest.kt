package com.mikepenz.uisdk.testing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.accordion.Accordion
import com.mikepenz.uisdk.components.accordion.AccordionScope
import com.mikepenz.uisdk.components.accordion.MultiAccordion
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.checkbox.Checkbox
import com.mikepenz.uisdk.components.checkbox.CheckboxGroup
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuSub
import com.mikepenz.uisdk.components.menubar.Menubar
import com.mikepenz.uisdk.components.overlay.OverlayModal
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.slider.RangeSlider
import com.mikepenz.uisdk.components.slider.Slider
import com.mikepenz.uisdk.components.slider.SliderScope
import com.mikepenz.uisdk.components.slider.SliderState
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.tabs.TabsActivation
import com.mikepenz.uisdk.components.toggle.Toggle
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.components.tree.Tree
import com.mikepenz.uisdk.compose.list.optionList
import com.mikepenz.uisdk.compose.list.optionListItem
import com.mikepenz.uisdk.compose.list.optionListItems
import com.mikepenz.uisdk.compose.list.rememberOptionList
import com.mikepenz.uisdk.compose.selection.rememberSelection
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.number.CheckedState
import com.mikepenz.uisdk.core.tree.TreeItemData
import kotlin.test.Test
import kotlin.test.assertEquals

@Composable
private fun RangeOrSingle(values: DoubleArray, content: @Composable SliderScope.(SliderState) -> Unit) {
    if (values.size == 1) {
        Slider(Modifier.testTag("root"), defaultValue = values.single(), content = content)
    } else {
        RangeSlider(Modifier.testTag("root"), defaultValue = values.toList(), content = content)
    }
}

private fun Modifier.named(name: String): Modifier = semantics { contentDescription = name }

private val fruits = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana"), ListOption("cherry", "Cherry"))

/** Every pattern passes on the component ui-sdk-compose ships for it. */
@OptIn(ExperimentalTestApi::class)
class ShippedComponentsTest {
    @Test
    fun checkbox() = runComposeUiTest {
        setContent {
            Page {
                Column(Modifier.testTag("root")) {
                    Checkbox(Modifier.testTag("one")) { Named("Terms") }
                    Checkbox(defaultChecked = CheckedState.Indeterminate) { Named("Some") }
                    Checkbox(disabled = true) { Named("Locked") }
                    CheckboxGroup<String> {
                        Column {
                            Checkbox(parent = true) { Named("All") }
                            Checkbox(value = "a") { Named("First") }
                            Checkbox(value = "b") { Named("Second") }
                        }
                    }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Checkbox)
        assertEquals(ToggleableState.Off, tagged("one").fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
    }

    @Test
    fun switch() = runComposeUiTest {
        setContent {
            Page {
                Column(Modifier.testTag("root")) {
                    Switch(Modifier.testTag("one")) { Named("Wifi") }
                    Switch(disabled = true, defaultChecked = true) { Named("Locked") }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Switch)
        assertEquals(ToggleableState.Off, tagged("one").fetchSemanticsNode().config[SemanticsProperties.ToggleableState])
    }

    private fun sliderTest(vertical: Boolean, vararg values: Double) = runComposeUiTest {
        setContent {
            Page {
                RangeOrSingle(values) {
                    val control = if (vertical) Modifier.height(200.dp).width(20.dp) else Modifier.width(200.dp).height(20.dp)
                    SliderControl(control) {
                        SliderTrack(control) {
                            values.indices.forEach { SliderThumb(Modifier.size(20.dp).named("Value $it"), it) }
                        }
                    }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Slider)
        val after = onAllNodes(hasSlot("slider-thumb")).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ProgressBarRangeInfo].current.toDouble() }
        assertEquals(values.toList(), after)
    }

    @Test
    fun slider() = sliderTest(vertical = false, 40.0)

    @Test
    fun sliderAtItsEnd() = sliderTest(vertical = false, 100.0)

    @Test
    fun sliderVertical() = sliderTest(vertical = true, 40.0)

    @Test
    fun sliderWithTwoThumbs() = sliderTest(vertical = false, 20.0, 80.0)

    @Test
    fun radioGroup() = runComposeUiTest {
        setContent {
            Page {
                RadioGroup<String>(Modifier.testTag("root"), defaultValue = "b") {
                    Column {
                        Radio("a") { Named("Small") }
                        Radio("b", Modifier.testTag("b")) { Named("Medium") }
                        Radio("c", disabled = true) { Named("Huge") }
                        Radio("d") { Named("Large") }
                    }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.RadioGroup)
        assertEquals(true, tagged("b").fetchSemanticsNode().config[SemanticsProperties.Selected])
    }

    private fun tabsTest(activation: TabsActivation) = runComposeUiTest {
        setContent {
            Page {
                Tabs<String>(Modifier.testTag("root"), defaultValue = "a", activation = activation) {
                    TabsList(Modifier.named("Settings")) {
                        Row {
                            TabsTab("a", Modifier.testTag("a")) { Named("Account") }
                            TabsTab("b") { Named("Password") }
                            TabsTab("c", disabled = true) { Named("Billing") }
                            TabsTab("d") { Named("Team") }
                        }
                    }
                    TabsPanel("a") { Named("Account settings") }
                    TabsPanel("b") { Named("Password settings") }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Tabs)
        assertEquals(true, tagged("a").fetchSemanticsNode().config[SemanticsProperties.Selected])
    }

    @Test
    fun tabsAutomatic() = tabsTest(TabsActivation.Automatic)

    @Test
    fun tabsManual() = tabsTest(TabsActivation.Manual)

    @Test
    fun toolbar() = runComposeUiTest {
        setContent {
            Page {
                Toolbar(Modifier.testTag("root")) {
                    ToolbarButton({}) { Named("Cut") }
                    ToolbarButton({}) { Named("Copy") }
                    ToolbarSeparator(Modifier.size(2.dp, 24.dp))
                    ToolbarButton({}, disabled = true) { Named("Paste") }
                    Toggle(Modifier.testTag("bold")) { Named("Bold") }
                    ToolbarLink({}) { Named("Help") }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Toolbar)
    }

    @Test
    fun disclosure() = runComposeUiTest {
        setContent {
            Page {
                Collapsible(Modifier.testTag("root")) {
                    Column {
                        CollapsibleTrigger { Named("More") }
                        CollapsiblePanel { Named("Details") }
                    }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Disclosure)
    }

    private fun accordionTest(multiple: Boolean, collapsible: Boolean, open: List<String>) = runComposeUiTest {
        setContent {
            Page {
                val items: @Composable AccordionScope<String>.() -> Unit = {
                    listOf("a", "b", "c").forEach { value ->
                        AccordionItem(value) {
                            Column {
                                AccordionHeader { AccordionTrigger(Modifier.testTag("t-$value")) { Named("Section $value") } }
                                AccordionPanel { Named("Panel $value") }
                            }
                        }
                    }
                }
                if (multiple) {
                    MultiAccordion<String>(Modifier.testTag("root"), defaultValue = open.toSet()) { items() }
                } else {
                    Accordion<String>(Modifier.testTag("root"), defaultValue = open.firstOrNull(), collapsible = collapsible) { items() }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Accordion)
        val expanded = onAllNodes(hasSlot("accordion-panel"), useUnmergedTree = true).fetchSemanticsNodes().size
        assertEquals(open.size, expanded)
    }

    @Test
    fun accordion() = accordionTest(multiple = false, collapsible = true, open = emptyList())

    @Test
    fun accordionThatKeepsOneOpen() = accordionTest(multiple = false, collapsible = false, open = listOf("b"))

    @Test
    fun accordionWithSeveralOpen() = accordionTest(multiple = true, collapsible = true, open = listOf("a", "c"))

    private fun optionListTest(multiple: Boolean) = runComposeUiTest {
        setContent {
            Page {
                val options = fruits + ListOption("date", "Date", disabled = true) + ListOption("fig", "Fig")
                val selection = rememberSelection(options.map { it.value }, multiple = multiple, defaultValue = listOf("banana"))
                val list = rememberOptionList(options, selection = selection)
                LazyColumn(Modifier.testTag("root").height(400.dp).optionList(list), list.listState) {
                    optionListItems(list) { option ->
                        Box(Modifier.testTag(option.value).optionListItem(list, option.value)) { Named(option.label) }
                    }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Listbox)
        val selected = listOf("apple", "banana", "cherry", "date", "fig")
            .filter { tagged(it).fetchSemanticsNode().config[SemanticsProperties.Selected] == true }
        assertEquals(listOf("banana"), selected)
    }

    @Test
    fun optionList() = optionListTest(multiple = false)

    @Test
    fun optionListMultiple() = optionListTest(multiple = true)

    @Test
    fun listboxOfASelect() = runComposeUiTest {
        setContent {
            Page {
                Select(items = fruits, defaultValue = "banana") {
                    SelectTrigger(Modifier.testTag("trigger")) { Named("Fruit") }
                    SelectContent(Modifier.testTag("content")) {
                        Column { fruits.forEach { SelectItem(it.value) { _ -> Named(it.label) } } }
                    }
                }
            }
        }
        pressOn("trigger", Key.Enter)
        checkPattern(tagged("content"), UiPattern.Listbox)
        tagged("content").assertExists()
    }

    @Test
    fun menu() = runComposeUiTest {
        setContent {
            Page {
                Menu {
                    MenuTrigger(Modifier.testTag("trigger")) { Named("File") }
                    MenuContent(Modifier.testTag("content")) {
                        Column {
                            MenuItem("new") { Named("New") }
                            MenuItem("open") { Named("Open") }
                            MenuItem("archive", disabled = true) { Named("Archive") }
                            MenuSub {
                                MenuSubTrigger(label = "Share") { Named("Share") }
                                MenuSubContent { Column { MenuItem("mail") { Named("Mail") } } }
                            }
                            MenuCheckboxItem("Hidden files") { Named("Hidden files") }
                        }
                    }
                }
            }
        }
        pressOn("trigger", Key.Enter)
        checkPattern(tagged("content"), UiPattern.Menu)
    }

    /** A modal menu takes the page, and with it the trigger, away from screen readers while it is open. */
    @Test
    fun modalMenu() = runComposeUiTest {
        setContent {
            Page {
                Menu(modal = OverlayModal.True) {
                    MenuTrigger(Modifier.testTag("trigger")) { Named("File") }
                    MenuContent(Modifier.testTag("content")) {
                        Column { MenuItem("new") { Named("New") }; MenuItem("open") { Named("Open") } }
                    }
                }
            }
        }
        pressOn("trigger", Key.Enter)
        checkPattern(tagged("content"), UiPattern.Menu)
    }

    /** A context menu's area is no button, so it opens again by its expand action. */
    @Test
    fun contextMenu() = runComposeUiTest {
        setContent {
            Page {
                Menu {
                    MenuContextTrigger(Modifier.testTag("area")) { Named("Canvas") }
                    MenuContent(Modifier.testTag("content")) {
                        Column { MenuItem("new") { Named("New") }; MenuItem("open") { Named("Open") } }
                    }
                }
            }
        }
        tagged("area").performSemanticsAction(SemanticsActions.Expand)
        waitForIdle()
        checkPattern(tagged("content"), UiPattern.Menu)
    }

    @Test
    fun menubar() = runComposeUiTest {
        setContent {
            Page {
                Menubar(Modifier.testTag("root")) {
                    listOf("File", "Edit", "View").forEach { name ->
                        Menu {
                            MenuTrigger(Modifier.testTag(name), label = name) { Named(name) }
                            MenuContent { Column { MenuItem("$name-one") { Named("$name one") } } }
                        }
                    }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Menubar)
    }

    @Test
    fun tree() = runComposeUiTest {
        val data = listOf(
            TreeItemData("src", "Source", listOf(TreeItemData("main", "Main"), TreeItemData("util", "Util"))),
            TreeItemData("docs", "Docs", listOf(TreeItemData("guide", "Guide"))),
            TreeItemData("readme", "Readme"),
        )
        setContent {
            Page {
                Tree(items = data, modifier = Modifier.testTag("root")) {
                    TreeItems { state ->
                        TreeItemLabel(Modifier.testTag(state.value)) {
                            Row {
                                TreeItemIndicator(Modifier.size(10.dp)) {}
                                BasicText(state.value, Modifier.height(20.dp))
                            }
                        }
                    }
                }
            }
        }
        checkPattern(tagged("root"), UiPattern.Tree)
        assertEquals(3, onAllNodes(hasSlot("tree-item")).fetchSemanticsNodes().size)
    }

    private fun rightToLeft(pattern: UiPattern, content: @Composable () -> Unit) = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Page { Box(Modifier.testTag("root")) { content() } }
            }
        }
        checkPattern(tagged("root"), pattern)
    }

    @Test
    fun sliderRightToLeft() = rightToLeft(UiPattern.Slider) {
        Slider(defaultValue = 40.0) {
            SliderControl(Modifier.width(200.dp).height(20.dp)) {
                SliderTrack(Modifier.width(200.dp).height(20.dp)) { SliderThumb(Modifier.size(20.dp).named("Volume"), 0) }
            }
        }
    }

    @Test
    fun tabsRightToLeft() = rightToLeft(UiPattern.Tabs) {
        Tabs<String>(defaultValue = "a") {
            TabsList(Modifier.named("Settings")) {
                Row { listOf("a", "b", "c").forEach { value -> TabsTab(value) { Named(value) } } }
            }
        }
    }

    @Test
    fun treeRightToLeft() = rightToLeft(UiPattern.Tree) {
        Tree(items = listOf(TreeItemData("src", "Source", listOf(TreeItemData("main", "Main"))), TreeItemData("docs", "Docs"))) {
            TreeItems { state -> TreeItemLabel { Named(state.value) } }
        }
    }

    private fun disabled(pattern: UiPattern, content: @Composable () -> Unit) = runComposeUiTest {
        setContent { Page { Box(Modifier.testTag("root")) { content() } } }
        checkPattern(tagged("root"), pattern)
    }

    @Test
    fun aDisabledSlider() = disabled(UiPattern.Slider) {
        Slider(defaultValue = 40.0, disabled = true) {
            SliderControl(Modifier.width(200.dp).height(20.dp)) {
                SliderTrack(Modifier.width(200.dp).height(20.dp)) { SliderThumb(Modifier.size(20.dp).named("Volume"), 0) }
            }
        }
    }

    @Test
    fun aDisabledRadioGroup() = disabled(UiPattern.RadioGroup) {
        RadioGroup<String>(defaultValue = "a", disabled = true) {
            Column {
                Radio("a") { Named("Small") }
                Radio("b") { Named("Large") }
            }
        }
    }

    @Test
    fun aDisabledCombobox() = disabled(UiPattern.Combobox) {
        Combobox(items = fruits, disabled = true) {
            ComboboxInput(Modifier.width(160.dp).height(30.dp).named("Fruit"))
            ComboboxContent {
                Column { fruits.forEach { ComboboxItem(it.value) { _ -> Named(it.label) } } }
            }
        }
    }

    @Test
    fun aDisabledAccordion() = disabled(UiPattern.Accordion) {
        Accordion<String>(disabled = true) {
            AccordionItem("a") {
                Column {
                    AccordionHeader { AccordionTrigger { Named("Section") } }
                    AccordionPanel { Named("Panel") }
                }
            }
        }
    }

    @Test
    fun dialog() = runComposeUiTest {
        setContent {
            Page {
                Dialog {
                    DialogTrigger(Modifier.testTag("trigger")) { Named("Edit") }
                    DialogContent(Modifier.testTag("content")) {
                        Column {
                            DialogTitle(text = "Edit profile") { Named("Edit profile") }
                            Checkbox { Named("Public") }
                            DialogClose { Named("Close") }
                        }
                    }
                }
            }
        }
        pressOn("trigger", Key.Enter)
        checkPattern(tagged("content"), UiPattern.Dialog)
        tagged("content").assertExists()
    }

    @Test
    fun alertDialog() = runComposeUiTest {
        setContent {
            Page {
                AlertDialog {
                    AlertDialogTrigger(Modifier.testTag("trigger")) { Named("Delete") }
                    AlertDialogContent(Modifier.testTag("content")) {
                        Column {
                            AlertDialogTitle(text = "Delete item?") { Named("Delete item?") }
                            AlertDialogDescription(text = "This cannot be undone") { Named("This cannot be undone") }
                            AlertDialogClose { Named("Cancel") }
                            AlertDialogClose { Named("Confirm") }
                        }
                    }
                }
            }
        }
        pressOn("trigger", Key.Enter)
        checkPattern(tagged("content"), UiPattern.AlertDialog)
        tagged("content").assertExists()
    }

    @Test
    fun combobox() = runComposeUiTest {
        setContent {
            Page {
                Combobox(items = fruits) {
                    ComboboxInput(Modifier.testTag("input").width(160.dp).height(30.dp).named("Fruit"))
                    ComboboxContent {
                        Column(Modifier.fillMaxWidth()) { fruits.forEach { ComboboxItem(it.value) { _ -> Named(it.label) } } }
                    }
                }
            }
        }
        checkPattern(tagged("input"), UiPattern.Combobox)
        tagged("input").assertIsFocused()
    }
}
