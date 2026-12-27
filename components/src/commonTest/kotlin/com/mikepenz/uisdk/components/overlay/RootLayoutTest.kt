package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.datepicker.DatePicker
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.hovercard.HoverCard
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.components.triggermenu.TriggerDefinition
import com.mikepenz.uisdk.components.triggermenu.TriggerItem
import com.mikepenz.uisdk.components.triggermenu.TriggerMenu
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test

/**
 * An overlay root is no layout node: in a `Column(spacedBy)` it takes no place of its own, closed or open. Only what the
 * app's own trigger or input takes is between the elements around it.
 */
@OptIn(ExperimentalTestApi::class)
class RootLayoutTest {
    private var open by mutableStateOf(false)

    /** [root] between two 20 dp boxes, 10 dp apart; [own] is the height of what the root's parts lay out in the column. */
    private fun check(own: Int?, root: @Composable () -> Unit) = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(20.dp))
                    root()
                    Box(Modifier.testTag("after").size(20.dp))
                }
            }
        }
        val after = (30 + if (own == null) 0 else own + 10).dp
        onNodeWithTag("after", useUnmergedTree = true).assertTopPositionInRootIsEqualTo(after)
        open = true
        waitForIdle()
        onNodeWithTag("content", useUnmergedTree = true).assertExists()
        onNodeWithTag("after", useUnmergedTree = true).assertTopPositionInRootIsEqualTo(after)
        open = false
        waitForIdle()
        onNodeWithTag("after", useUnmergedTree = true).assertTopPositionInRootIsEqualTo(after)
    }

    private val trigger = Modifier.size(80.dp, 30.dp)
    private val content = Modifier.testTag("content").size(100.dp)

    @Test
    fun dialog() = check(30) {
        Dialog(open = open) {
            DialogTrigger(trigger) {}
            DialogBackdrop {}
            DialogContent(content) {}
        }
    }

    @Test
    fun dialogWithoutTrigger() = check(null) {
        Dialog(open = open) { DialogViewport { DialogContent(content, keepMounted = false) {} } }
    }

    @Test
    fun alertDialog() = check(null) {
        AlertDialog(open = open) { AlertDialogContent(content) {} }
    }

    @Test
    fun drawer() = check(30) {
        Drawer(open = open) {
            DrawerTrigger(trigger) {}
            DrawerContent(content) {}
        }
    }

    @Test
    fun popover() = check(30) {
        Popover(open = open) {
            PopoverTrigger(trigger) {}
            PopoverContent(content) {}
        }
    }

    @Test
    fun tooltip() = check(30) {
        Tooltip(open = open) {
            TooltipTrigger(trigger) {}
            TooltipContent(content) {}
        }
    }

    @Test
    fun hoverCard() = check(30) {
        HoverCard(open = open) {
            HoverCardTrigger(trigger) {}
            HoverCardContent(content) {}
        }
    }

    @Test
    fun menu() = check(30) {
        Menu(open = open) {
            MenuTrigger(trigger) {}
            MenuContent(content) {}
        }
    }

    @Test
    fun select() = check(30) {
        Select(items = listOf(ListOption("a", "Apple")), open = open, announcement = { "one" }) {
            SelectTrigger(trigger) {}
            SelectContent(content) {}
        }
    }

    @Test
    fun combobox() = check(30) {
        Combobox(items = listOf(ListOption("a", "Apple")), open = open, announcement = { "one" }) {
            ComboboxInput(trigger)
            ComboboxContent(content) {}
        }
    }

    @Test
    fun autocomplete() = check(30) {
        Autocomplete(items = listOf(ListOption("a", "Apple")), open = open, announcement = { "one" }) {
            AutocompleteInput(trigger)
            AutocompleteContent(content) {}
        }
    }

    @Test
    fun datePicker() = check(30) {
        DatePicker(open = open) {
            DatePickerTrigger(trigger) {}
            DatePickerContent(content) {}
        }
    }

    @Test
    fun triggerMenu() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(20.dp))
                    TriggerMenu(triggers = listOf(TriggerDefinition("/", items = listOf(TriggerItem("a", "Apple"))))) {
                        TriggerMenuInput(trigger)
                        TriggerMenuContent(content) {}
                    }
                    Box(Modifier.testTag("after").size(20.dp))
                }
            }
        }
        onNodeWithTag("after", useUnmergedTree = true).assertTopPositionInRootIsEqualTo(70.dp)
    }
}
