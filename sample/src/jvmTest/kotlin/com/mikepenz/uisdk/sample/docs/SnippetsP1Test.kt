package com.mikepenz.uisdk.sample.docs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.MultiCombobox
import com.mikepenz.uisdk.components.listpopup.AsyncPage
import com.mikepenz.uisdk.components.listpopup.rememberAsyncOptions
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuData
import com.mikepenz.uisdk.components.menu.MenuItems
import com.mikepenz.uisdk.components.menu.shortcutBindings
import com.mikepenz.uisdk.components.navigationmenu.NavigationMenu
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.compose.interaction.InputModalityProvider
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.ProvideIsApple
import com.mikepenz.uisdk.compose.platform.shortcuts
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.sample.press
import com.mikepenz.uisdk.sample.slot
import com.mikepenz.uisdk.sample.slots
import com.mikepenz.uisdk.sample.textExists
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Examples of the list popup, menu and navigation menu pages for presentation, popup content options, long lists, async
// options, creation, data-driven menus and the navigation viewport. Change a region and its page together.

@Composable
private fun P1Root(content: @Composable () -> Unit) {
    ProvideIsApple(false) { InputModalityProvider { PopupHost(Modifier.fillMaxSize()) { content() } } }
}

// region p1-select-sheet
@Composable
fun P1SelectSheet() {
    val items = remember { List(1_000) { ListOption(it, "Row $it") } }
    Select(items = items, presentation = Presentation.Auto) { // a bottom sheet on small touch screens
        SelectTrigger { SelectValue(placeholder = "Pick a row") }
        SelectContent { popup ->
            Column {
                if (popup.sheet) BasicText("Swipe down to close")
                SelectList(Modifier.height(240.dp)) { option ->
                    SelectItem(option.value) { SelectItemText() }
                }
            }
        }
    }
}
// endregion p1-select-sheet

// region p1-select-align
@Composable
fun P1SelectAlign() {
    val items = remember { List(40) { ListOption("$it", "Option $it") } }
    Select(items = items, defaultValue = "5") {
        SelectTrigger { SelectValue() }
        // The selected option opens over the trigger where there is room (not for touch).
        SelectContent(alignItemWithTrigger = true) {
            val scroll = rememberLazyListState()
            Column {
                SelectScrollUpArrow(scroll) { BasicText("▲") }
                SelectList(Modifier.height(200.dp), state = scroll) { option ->
                    SelectItem(option.value) { SelectItemText() }
                }
                SelectScrollDownArrow(scroll) { BasicText("▼") }
            }
        }
    }
}
// endregion p1-select-align

private val p1Fruit = listOf("Apple", "Apricot", "Banana", "Cherry", "Plum")

// region p1-combobox-async
private suspend fun p1Search(query: String, page: Int): AsyncPage<String> {
    delay(50) // your request; it is cancelled when a newer search replaces it
    val matches = p1Fruit.filter { it.contains(query, ignoreCase = true) }
    return AsyncPage(matches.drop(page * 2).take(2).map { ListOption(it, it) }, hasMore = matches.size > (page + 1) * 2)
}

@Composable
fun P1ComboboxAsync() {
    val options = rememberAsyncOptions(minLength = 1, loader = ::p1Search)
    Combobox(options) {
        ComboboxInput(Modifier.width(200.dp))
        ComboboxContent {
            Column {
                ComboboxList { option -> ComboboxItem(option.value) { ComboboxItemText() } }
                ComboboxEmpty { BasicText(if (it.loading) "Searching" else "Nothing found") }
                if (options.error != null) BasicText("Search failed")
            }
        }
    }
}
// endregion p1-combobox-async

// region p1-combobox-create
@Composable
fun P1ComboboxCreate() {
    var labels by remember { mutableStateOf(listOf("bug", "docs")) }
    var value by remember { mutableStateOf(setOf("bug", "docs")) }
    MultiCombobox(
        items = labels.map { ListOption(it, it) },
        value = value,
        onValueChange = { next, _ -> value = next },
    ) {
        Row {
            ComboboxChipsOverflow(
                chip = { key -> ComboboxChip(key, Modifier.padding(end = 4.dp)) { BasicText(it.label) } },
                modifier = Modifier.width(120.dp),
            ) { overflow -> BasicText("+${overflow.count}") }
            ComboboxInput(Modifier.width(160.dp))
        }
        ComboboxContent {
            Column {
                ComboboxList { option -> ComboboxItem(option.value) { ComboboxItemText() } }
                ComboboxCreate(
                    value = "__create__", // a key no option uses
                    onCreate = { name ->
                        labels = labels + name // save it, then select it
                        value = value + name
                    },
                ) { state -> BasicText(if (state.pending) "Creating ${state.query}" else "Create \"${state.query}\"") }
            }
        }
    }
}
// endregion p1-combobox-create

// region p1-menu-data
private val p1FileMenu = listOf(
    MenuData.Item("new", "New file", shortcut = "mod+n"),
    MenuData.Item("save", "Save", shortcut = "mod+s"),
    MenuData.Separator,
    MenuData.Checkbox("wrap", "Word wrap"),
    MenuData.Submenu("Export", listOf(MenuData.Item("pdf", "PDF"), MenuData.Item("png", "PNG"))),
)

@Composable
fun P1MenuData() {
    var last by remember { mutableStateOf("none") }
    val run = { value: String -> last = value }
    val bindings = remember { p1FileMenu.shortcutBindings(run) }
    // The bindings run the shortcuts while the menu is closed and focus is inside this column.
    Column(Modifier.shortcuts(*bindings.toTypedArray())) {
        BasicText("last: $last")
        Menu(
            onAction = { value, _ ->
                run(value)
                if (value == "save") delay(200) // "Save" stays open while pending
            },
        ) {
            MenuTrigger { BasicText("File") }
            MenuContent { Column { MenuItems(p1FileMenu) } }
        }
    }
}
// endregion p1-menu-data

// region p1-navigation-viewport
@Composable
fun P1NavigationViewport() {
    NavigationMenu {
        NavigationMenuList {
            Row {
                for (section in listOf("Products", "Company")) {
                    NavigationMenuItem(section) {
                        NavigationMenuTrigger(Modifier.padding(8.dp)) { BasicText(section) }
                        // Shown in the viewport below the trigger instead of here.
                        NavigationMenuContent(Modifier.padding(8.dp)) {
                            Column {
                                NavigationMenuLink({}) { BasicText("$section overview") }
                                NavigationMenuLink({}) { BasicText("$section news") }
                            }
                        }
                    }
                }
            }
        }
        NavigationMenuViewport()
    }
}
// endregion p1-navigation-viewport

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.p1Click(node: SemanticsNodeInteraction) {
    node.performMouseInput { click() }
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.p1Text(text: String): SemanticsNodeInteraction = onNode(hasText(text), useUnmergedTree = true)

@OptIn(ExperimentalTestApi::class)
class SnippetsP1Test {
    @Test
    fun longSelectComposesAsAListThatFollowsTheKeyboard() = runComposeUiTest {
        setContent { P1Root { P1SelectSheet() } }
        p1Click(slot("select-trigger"))
        assertTrue(slots("select-item").size < 100)
        press(Key.MoveEnd)
        assertTrue(textExists("Row 999"))
    }

    @Test
    fun selectedOptionOpensOverTheTriggerWithScrollArrows() = runComposeUiTest {
        setContent { P1Root { Box(Modifier.padding(top = 200.dp)) { P1SelectAlign() } } }
        p1Click(slot("select-trigger"))
        assertTrue(slots("select-scroll-down-arrow").isNotEmpty())
    }

    @Test
    fun asyncOptionsLoadWhatWasTyped() = runComposeUiTest {
        setContent { P1Root { P1ComboboxAsync() } }
        p1Click(slot("combobox-input"))
        slot("combobox-input").performTextInput("ap")
        mainClock.advanceTimeBy(400)
        waitForIdle()
        assertTrue(textExists("Apple") && textExists("Apricot") && !textExists("Banana"))
    }

    @Test
    fun typedLabelsAreCreatedAndSelected() = runComposeUiTest {
        setContent { P1Root { P1ComboboxCreate() } }
        p1Click(slot("combobox-input"))
        slot("combobox-input").performTextInput("idea")
        waitForIdle()
        p1Click(p1Text("Create \"idea\""))
        waitForIdle()
        assertTrue(textExists("idea"))
    }

    @Test
    fun dataMenuRunsShortcutsAndPendsOnSave() = runComposeUiTest {
        setContent { P1Root { P1MenuData() } }
        p1Click(slot("menu-trigger"))
        p1Click(p1Text("Save"))
        assertTrue(slots("menu-content").isNotEmpty(), "pending keeps it open")
        mainClock.advanceTimeBy(400)
        waitForIdle()
        assertTrue(slots("menu-content").isEmpty())
        assertTrue(textExists("last: save"))
        press(Key.N, ctrl = true)
        assertEquals(true, textExists("last: new"))
    }

    @Test
    fun navigationPanelsOpenInTheViewport() = runComposeUiTest {
        setContent { P1Root { P1NavigationViewport() } }
        p1Click(p1Text("Company"))
        mainClock.advanceTimeBy(200)
        waitForIdle()
        assertTrue(slots("navigation-menu-viewport").isNotEmpty())
        assertTrue(textExists("Company news"))
    }
}
