package com.mikepenz.uisdk.components.a11y

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.autocomplete.Autocomplete
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.controlsupport.hasSlot
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menubar.Menubar
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.toolbar.Toolbar
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.UiRoleKey
import com.mikepenz.uisdk.core.list.ListOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The shipped widgets say what they are with `uiRole`, and none claims Compose's drop-down list role. */
@OptIn(ExperimentalTestApi::class)
class ShippedRolesTest {
    private val fruit = listOf(ListOption("apple", "Apple"), ListOption("banana", "Banana"))

    private fun ComposeUiTest.role(slot: String): UiRole? = slot(slot).fetchSemanticsNode().config.getOrNull(UiRoleKey)

    private fun ComposeUiTest.composeRole(slot: String): Role? =
        slot(slot).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role)

    @Test
    fun aSelectTriggerIsAComboboxAndAButton() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Select(items = fruit) {
                    SelectTrigger(Modifier.testTag("trigger").size(120.dp, 30.dp)) { BasicText("Fruit") }
                    SelectContent { Column { SelectList { o -> SelectItem(o.value) { BasicText(o.label) } } } }
                }
            }
        }
        assertEquals(UiRole.Combobox, role("select-trigger"))
        assertEquals(Role.Button, composeRole("select-trigger"))
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertNull(composeRole("select-content"))
        assertEquals(2, slot("select-content").fetchSemanticsNode().config[SemanticsProperties.CollectionInfo].rowCount)
    }

    @Test
    fun theTextFieldsOfThePickersAreComboboxesWithoutAComposeRole() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    Combobox(items = fruit) { ComboboxInput(Modifier.size(120.dp, 30.dp)) }
                    Autocomplete(items = fruit) { AutocompleteInput(Modifier.size(120.dp, 30.dp)) }
                    Command(items = listOf(CommandAction("copy", "Copy"))) { CommandInput(Modifier.size(120.dp, 30.dp)) }
                }
            }
        }
        for (input in listOf("combobox-input", "autocomplete-input", "command-input")) {
            assertEquals(UiRole.Combobox, role(input), input)
            assertNull(composeRole(input), input)
        }
    }

    @Test
    fun toolbarAndMenubarRoots() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    Toolbar { ToolbarButton({}) { BasicText("Cut") } }
                    Menubar {
                        Menu { MenuTrigger(label = "File") { BasicText("File") } }
                    }
                }
            }
        }
        assertEquals(UiRole.Toolbar, role("toolbar"))
        assertEquals(UiRole.Menubar, role("menubar"))
    }

    @Test
    fun anAlertDialogIsNotAPlainDialog() = runComposeUiTest {
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Column {
                    Dialog(defaultOpen = true) { DialogContent { BasicText("Edit") } }
                    AlertDialog(defaultOpen = true) { AlertDialogContent { BasicText("Delete?") } }
                }
            }
        }
        // The dialog under the alert is hidden from screen readers: on web that leaves it in the unmerged tree only.
        val under = onNode(hasSlot("dialog-content"), useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(UiRole.Dialog, under.config.getOrNull(UiRoleKey))
        assertEquals(UiRole.AlertDialog, role("alert-dialog-content"))
    }
}
