package com.mikepenz.uisdk.testing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.collapsible.Collapsible
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.compose.popup.popupRole
import kotlin.test.Test

/** A widget with a fault must be reported, naming the element and what is wrong with it. */
@OptIn(ExperimentalTestApi::class)
class BrokenWidgetsTest {
    private fun ComposeUiTest.failure(pattern: UiPattern): String = failureOf { checkPattern(tagged("root"), pattern) }

    private fun ComposeUiTest.content(widget: @Composable () -> Unit) {
        setContent { Page { Column(Modifier.testTag("root")) { widget() } } }
    }

    private fun Modifier.named(name: String): Modifier = semantics { contentDescription = name }

    @Test
    fun aRootThatMatchesNothing() = runComposeUiTest {
        content {}
        assertReports(failureOf { checkPattern(tagged("nowhere"), UiPattern.Checkbox) }, "the root matches no element")
    }

    @Test
    fun aRootWithoutTheWidget() = runComposeUiTest {
        content { Box(Modifier.size(20.dp).clickable {}) }
        assertReports(failure(UiPattern.Checkbox), "no element with Role.Checkbox")
    }

    @Test
    fun aCheckboxThatEnterToggles() = runComposeUiTest {
        content {
            var on by remember { mutableStateOf(false) }
            Box(Modifier.testTag("box").named("Terms").toggleable(on, role = Role.Checkbox) { on = it }.size(20.dp))
        }
        assertReports(failure(UiPattern.Checkbox), "Terms", "Enter changed it")
    }

    @Test
    fun aCheckboxWithoutNameOrState() = runComposeUiTest {
        content { Box(Modifier.testTag("box").clickable(role = Role.Checkbox) {}.size(20.dp)) }
        val message = failure(UiPattern.Checkbox)
        assertReports(message, "tag \"box\"", "has no name")
        assertReports(message, "tag \"box\"", "has no toggle state")
    }

    @Test
    fun aDisabledCheckboxThatStillToggles() = runComposeUiTest {
        content {
            var on by remember { mutableStateOf(false) }
            Box(
                Modifier.named("Locked").semantics {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(on)
                    disabled()
                }.pointerInput(Unit) { detectTapGestures { on = !on } }.size(20.dp),
            )
        }
        assertReports(failure(UiPattern.Checkbox), "Locked", "is disabled but a click still changed")
    }

    /** It takes focus when asked to, which is not the same as being in the Tab order. */
    @Test
    fun aCheckboxThatTabPassesBy() = runComposeUiTest {
        content {
            Box(Modifier.named("Elsewhere").focusable().size(20.dp))
            Box(
                Modifier.focusProperties {
                    onEnter = {
                        if (requestedFocusDirection == FocusDirection.Next || requestedFocusDirection == FocusDirection.Previous) {
                            cancelFocusChange()
                        }
                    }
                }.focusGroup(),
            ) {
                var on by remember { mutableStateOf(false) }
                Box(Modifier.named("Terms").toggleable(on, role = Role.Checkbox) { on = it }.size(20.dp))
            }
        }
        assertReports(failure(UiPattern.Checkbox), "Terms", "Tab never reaches it")
    }

    @Test
    fun aSwitchForThePointerOnly() = runComposeUiTest {
        content {
            var on by remember { mutableStateOf(false) }
            Box(
                Modifier.named("Wifi").semantics {
                    role = Role.Switch
                    toggleableState = ToggleableState(on)
                }.pointerInput(Unit) { detectTapGestures { on = !on } }.size(20.dp),
            )
        }
        assertReports(failure(UiPattern.Switch), "Wifi", "cannot take focus")
    }

    @Test
    fun aSwitchThatSpaceLeavesAlone() = runComposeUiTest {
        content {
            Box(
                Modifier.named("Wifi").semantics {
                    role = Role.Switch
                    toggleableState = ToggleableState.Off
                }.focusable().size(20.dp),
            )
        }
        val message = failure(UiPattern.Switch)
        assertReports(message, "Wifi", "Space should toggle it")
        assertReports(message, "Wifi", "a click should toggle it")
    }

    @Test
    fun aSliderWithoutKeys() = runComposeUiTest {
        content { Box(Modifier.named("Volume").semantics { progressBarRangeInfo = ProgressBarRangeInfo(0.5f, 0f..1f) }.focusable().size(20.dp)) }
        val message = failure(UiPattern.Slider)
        assertReports(message, "Volume", "Home and End should move it")
        assertReports(message, "Volume", "ArrowUp should raise the value")
        assertReports(message, "Volume", "no text reading")
        assertReports(message, "Volume", "no SetProgress")
    }

    @Test
    fun radiosThatAreNoGroup() = runComposeUiTest {
        content {
            var chosen by remember { mutableStateOf(0) }
            listOf("Small", "Large").forEachIndexed { index, name ->
                Box(Modifier.named(name).selectable(chosen == index, role = Role.RadioButton) { chosen = index }.size(20.dp))
            }
        }
        assertReports(failure(UiPattern.RadioGroup), "Large", "is a second Tab stop")
    }

    @Test
    fun tabsWithoutNameSelectionOrKeys() = runComposeUiTest {
        content {
            Row(Modifier.testTag("list")) {
                for (name in listOf("One", "Two")) Box(Modifier.named(name).selectable(false, role = Role.Tab) {}.size(20.dp))
            }
        }
        val message = failure(UiPattern.Tabs)
        assertReports(message, "the tab list has no name")
        assertReports(message, "no tab is selected")
        assertReports(message, "Two", "is a second Tab stop")
    }

    @Test
    fun aToolbarOfSeparateButtons() = runComposeUiTest {
        content { Row { for (name in listOf("Cut", "Copy")) Box(Modifier.named(name).clickable {}.size(20.dp)) } }
        assertReports(failure(UiPattern.Toolbar), "Copy", "is a second Tab stop")
    }

    @Test
    fun aListboxWithoutAHighlight() = runComposeUiTest {
        content {
            Column(Modifier.focusable()) {
                for (name in listOf("Apple", "Banana")) {
                    Box(Modifier.named(name).semantics { selected = false }.size(20.dp))
                }
            }
        }
        assertReports(failure(UiPattern.Listbox), "Apple", "highlights no option")
    }

    @Test
    fun aMenuThatEscapeLeavesOpen() = runComposeUiTest {
        content {
            Column(Modifier.testTag("menu").semantics { popupRole = "menu" }) {
                for (name in listOf("New", "Open")) Box(Modifier.testTag(name).clickable {}.size(60.dp, 20.dp)) { BasicText(name) }
            }
        }
        pressOn("New", Key.ShiftLeft)
        assertReports(failure(UiPattern.Menu), "tag \"menu\"", "Escape should close it")
    }

    @Test
    fun aMenuThatLosesFocusWhenItCloses() = runComposeUiTest {
        content {
            var open by remember { mutableStateOf(true) }
            Box(Modifier.testTag("elsewhere").named("Elsewhere").focusable().size(20.dp))
            if (open) {
                Column(
                    Modifier.testTag("menu").semantics { popupRole = "menu" }.onPreviewKeyEvent {
                        if (it.key == Key.Escape && it.type == KeyEventType.KeyDown) open = false
                        it.key == Key.Escape
                    },
                ) {
                    Box(Modifier.testTag("item").clickable {}.size(60.dp, 20.dp)) { BasicText("New") }
                }
            }
        }
        pressOn("item", Key.ShiftLeft)
        assertReports(failureOf { checkPattern(tagged("root"), UiPattern.Menu) }, "focus")
    }

    @Test
    fun aMenuWithoutFocusInIt() = runComposeUiTest {
        content {
            Column(Modifier.testTag("menu").semantics { popupRole = "menu" }) {
                Box(Modifier.clickable {}.size(60.dp, 20.dp)) { BasicText("New") }
            }
        }
        assertReports(failure(UiPattern.Menu), "tag \"menu\"", "focus is not in it")
    }

    @Test
    fun aMenubarOfSeparateButtons() = runComposeUiTest {
        content { Row { for (name in listOf("File", "Edit")) Box(Modifier.clickable {}.size(60.dp, 20.dp)) { BasicText(name) } } }
        assertReports(failure(UiPattern.Menubar), "Edit", "is a second Tab stop")
    }

    @Test
    fun aTreeThatOnlyTellsItsStateInText() = runComposeUiTest {
        content {
            Column {
                listOf("Source" to 0, "Main" to 1).forEach { (name, level) ->
                    Box(
                        Modifier.named(name).semantics {
                            selected = false
                            collectionItemInfo = CollectionItemInfo(level, 1, level, 1)
                            if (level == 0) stateDescription = "expanded"
                        }.focusable().size(20.dp),
                    )
                }
            }
        }
        val message = failure(UiPattern.Tree)
        assertReports(message, "Source", "only in text")
        assertReports(message, "Main", "is a second Tab stop")
    }

    @Test
    fun aDialogThatIsNoDialog() = runComposeUiTest {
        content {
            Column {
                Column(Modifier.testTag("dialog").semantics { paneTitle = "Settings" }) {
                    Box(Modifier.testTag("inside").named("Name").focusable().size(20.dp))
                }
                Box(Modifier.named("Behind").focusable().size(20.dp))
            }
        }
        pressOn("inside", Key.ShiftLeft)
        val message = failure(UiPattern.Dialog)
        assertReports(message, "tag \"dialog\"", "does not say it is modal")
        assertReports(message, "tag \"dialog\"", "Tab moved focus out of it")
        assertReports(message, "tag \"dialog\"", "Escape should close it")
    }

    @Test
    fun aDialogCheckedAsAnAlertDialog() = runComposeUiTest {
        content {
            Dialog(defaultOpen = true) {
                DialogContent(Modifier.testTag("dialog")) {
                    Column {
                        DialogTitle(text = "Delete item?") { Named("Delete item?") }
                        DialogClose { Named("Delete") }
                    }
                }
            }
        }
        val message = failureOf { checkPattern(tagged("dialog"), UiPattern.AlertDialog) }
        assertReports(message, "does not say it is an alert dialog")
        assertReports(message, "has no description")
    }

    @Test
    fun aDisclosureThatDoesNotSayItsState() = runComposeUiTest {
        content {
            var open by remember { mutableStateOf(false) }
            Box(Modifier.named("More").clickable(role = Role.Button) { open = !open }.size(20.dp))
            if (open) BasicText("Details")
        }
        assertReports(failure(UiPattern.Disclosure), "no element with an expanded or collapsed state")
    }

    @Test
    fun aDisclosureThatShowsNothing() = runComposeUiTest {
        content {
            var open by remember { mutableStateOf(false) }
            Box(
                Modifier.named("More")
                    .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
                    .clickable(role = Role.Button) { open = !open }
                    .size(20.dp),
            )
        }
        assertReports(failure(UiPattern.Disclosure), "More", "nothing appeared")
    }

    @Test
    fun aDisclosureWhoseKeysDoNothing() = runComposeUiTest {
        content { Box(Modifier.named("More").semantics { expand { false } }.focusable().size(20.dp)) }
        val message = failure(UiPattern.Disclosure)
        assertReports(message, "More", "Role.Button")
        assertReports(message, "More", "Enter should toggle it")
        assertReports(message, "More", "Space should toggle it")
        assertReports(message, "More", "a click should toggle it")
    }

    @Test
    fun anAccordionWithoutHeadings() = runComposeUiTest {
        content {
            Collapsible {
                Column {
                    CollapsibleTrigger { Named("Shipping") }
                    CollapsiblePanel { Named("Details") }
                }
            }
        }
        assertReports(failure(UiPattern.Accordion), "Shipping", "sits in no heading")
    }

    @Test
    fun aTextFieldThatIsNoCombobox() = runComposeUiTest {
        content { BasicTextField(rememberTextFieldState(), Modifier.named("Fruit").size(100.dp, 20.dp)) }
        val message = failure(UiPattern.Combobox)
        assertReports(message, "Fruit", "does not say whether its list is open")
        assertReports(message, "Fruit", "ArrowDown should open its list")
    }

    @Test
    fun aListWithAGridOfCollectionInfoIsStillChecked() = runComposeUiTest {
        content {
            Column(Modifier.semantics { collectionInfo = CollectionInfo(1, 1) }) {
                Box(Modifier.testTag("only").clickable {}.size(60.dp, 20.dp))
            }
        }
        pressOn("only", Key.ShiftLeft)
        val message = failure(UiPattern.Menu)
        assertReports(message, "tag \"only\"", "has no name")
        assertReports(message, "Escape should close it")
    }
}
