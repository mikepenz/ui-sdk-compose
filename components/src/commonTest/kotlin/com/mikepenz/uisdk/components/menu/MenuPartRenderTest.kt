package com.mikepenz.uisdk.components.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiSlotKey
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.prop
import com.mikepenz.uisdk.components.menubar.Menubar
import com.mikepenz.uisdk.components.overlay.OverlayPage
import com.mikepenz.uisdk.components.overlay.assertPassThroughChangesNothing
import com.mikepenz.uisdk.components.overlay.inherited
import com.mikepenz.uisdk.components.overlay.inside
import com.mikepenz.uisdk.components.overlay.passThrough
import com.mikepenz.uisdk.components.overlay.rogue
import com.mikepenz.uisdk.components.overlay.tagged
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.semantics.AgentConfirmKey
import com.mikepenz.uisdk.compose.semantics.AgentOpensKey
import com.mikepenz.uisdk.compose.semantics.AgentSecretKey
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.compose.semantics.agentSecret
import kotlin.test.Test
import kotlin.test.assertEquals

private fun <S> pass(rendered: Boolean): PartRender<S>? = if (rendered) passThrough() else null

/** An item of the app's own, written as an extension of the scope. */
@Composable
private fun MenuContentScope.DesignItem(value: String, tag: String) =
    MenuItem(value, render = tagged(tag)) { BasicText("$value ${api.isOpen}") }

@OptIn(ExperimentalTestApi::class)
class MenuPartRenderTest {
    @Test
    fun menuWithPassThroughElements() = assertPassThroughChangesNothing(
        "menu-trigger", "menu-context-trigger", "menu-content", "menu-item", "menu-item-icon", "menu-shortcut",
        "menu-checkbox-item", "menu-item-indicator", "menu-radio-group", "menu-radio-item", "menu-group", "menu-group-label",
        "menu-separator", "menu-arrow", "menu-sub-trigger", "menu-sub-content",
    ) { rendered ->
        OverlayPage {
            // Switching the elements takes focus off the old ones, which closes a menu that is not refusing.
            Menu(defaultOpen = true, onOpenChange = { _, details -> details.cancel() }) {
                MenuTrigger(render = pass(rendered)) { BasicText("Open") }
                MenuContextTrigger(Modifier.size(20.dp), render = pass(rendered)) { BasicText("Area") }
                MenuContent(Modifier.width(160.dp), render = pass(rendered)) {
                    Column {
                        MenuArrow(render = pass(rendered)) { BasicText("^") }
                        MenuGroup(render = pass(rendered)) {
                            MenuGroupLabel(render = pass(rendered)) { BasicText("Group") }
                            MenuItem("new", render = pass(rendered)) {
                                MenuItemIcon(render = pass(rendered)) { _ -> BasicText("+") }
                                BasicText("New")
                                MenuShortcut(render = pass(rendered)) { BasicText("N") }
                            }
                        }
                        MenuSeparator(Modifier.size(2.dp), render = pass(rendered))
                        MenuCheckboxItem("grid", defaultChecked = true, render = pass(rendered)) {
                            MenuItemIndicator(render = pass(rendered)) { BasicText("v") }
                            BasicText("Grid")
                        }
                        MenuRadioGroup(defaultValue = "a", render = pass(rendered)) {
                            MenuRadioItem("a", render = pass(rendered)) { BasicText("A") }
                            MenuRadioItem("b", render = pass(rendered)) { BasicText("B") }
                        }
                        MenuSub(defaultOpen = true, onOpenChange = { _, details -> details.cancel() }) {
                            MenuSubTrigger(label = "share", render = pass(rendered)) { BasicText("Share") }
                            MenuSubContent(render = pass(rendered)) { BasicText("Sub") }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun menubarWithPassThroughElements() = assertPassThroughChangesNothing("menubar", "menu-trigger") { rendered ->
        PopupHost(Modifier.fillMaxSize()) {
            Menubar(render = pass(rendered)) {
                Menu {
                    MenuTrigger(render = pass(rendered), label = "File") { BasicText("File") }
                    MenuContent { }
                }
                Menu {
                    MenuTrigger(render = pass(rendered), label = "Edit") { BasicText("Edit") }
                    MenuContent { }
                }
            }
        }
    }

    @Test
    fun itemsOfTheAppAreReachedByKeysAndPointerWithTheSameReports() = runComposeUiTest {
        val log = MenuLog()
        setContent {
            OverlayPage {
                Menu(
                    onOpenChange = { open, details -> log.opens += "$open:${details.reason.id}" },
                    onAction = { value, _ -> log.actions += value },
                    onCheckedChange = { checked, details -> log.checked += "${details.value}:$checked" },
                ) {
                    MenuTrigger(render = tagged("trigger")) { BasicText("Open") }
                    MenuContent {
                        Column {
                            DesignItem("new", "new")
                            MenuCheckboxItem("grid", render = tagged("grid")) { BasicText("Grid") }
                            MenuSub {
                                MenuSubTrigger(label = "share", render = tagged("share")) { BasicText("Share") }
                                MenuSubContent {
                                    Column { MenuItem("email", render = tagged("email")) { BasicText("Email") } }
                                }
                            }
                        }
                    }
                }
            }
        }
        onNodeWithTag("trigger").focus()
        press(Key.Enter)
        onNodeWithTag("new").assertIsFocused()
        assertEquals("menu-item", onNodeWithTag("new").prop(UiSlotKey))
        press(Key.DirectionDown)
        press(Key.Spacebar)
        assertEquals(listOf("grid:true"), log.checked)
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        onNodeWithTag("email").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithTag("share").assertIsFocused()
        press(Key.DirectionDown)
        onNodeWithTag("new").assertIsFocused()
        press(Key.Enter)
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("new").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("new", "new"), log.actions)
        assertEquals(
            listOf("true:trigger-press", "false:item-press", "true:trigger-press", "false:item-press"),
            log.opens,
        )
    }

    @Test
    fun aDroppedWiringCannotLeaveTheMarks() = runComposeUiTest {
        setContent {
            OverlayPage {
                Column {
                    Menu(defaultOpen = true, onOpenChange = { _, details -> details.cancel() }) {
                        MenuTrigger(Modifier.agentSecret(), render = rogue("trigger")) { }
                        MenuContextTrigger(Modifier.agentConfirm("Area?"), render = rogue("area")) { }
                        MenuContent {
                            Column {
                                MenuItem("delete", Modifier.agentConfirm("Delete?"), render = rogue("item")) { }
                                MenuSub {
                                    MenuSubTrigger("share", Modifier.agentSecret(), render = rogue("sub")) { }
                                    MenuSubContent { }
                                }
                            }
                        }
                    }
                }
            }
        }
        onNode(hasTestTag("trigger") and inside(AgentSecretKey)).assertExists()
        onNode(hasTestTag("area") and inside(AgentConfirmKey)).assertExists()
        onNode(hasTestTag("item") and inside(AgentConfirmKey)).assertExists()
        onNode(hasTestTag("sub") and inside(AgentSecretKey)).assertExists()
        // The trigger, the context trigger and the submenu's trigger still say which popup they open.
        onAllNodes(
            (SemanticsMatcher.keyIsDefined(AgentSecretKey) or SemanticsMatcher.keyIsDefined(AgentConfirmKey)) and
                SemanticsMatcher.keyIsDefined(AgentOpensKey),
            useUnmergedTree = true,
        ).fetchSemanticsNodes().let { assertEquals(3, it.size) }
    }

    @Test
    fun aSurfaceOfTheAppStaysInTheMenuAndTakesItsSize() = runComposeUiTest {
        setContent {
            OverlayPage {
                Menu(defaultOpen = true) {
                    MenuTrigger { BasicText("Open") }
                    MenuContent(Modifier.width(150.dp), render = tagged("surface")) { BasicText("Empty") }
                }
            }
        }
        onNodeWithTag("surface").assertWidthIsEqualTo(150.dp)
        val node = onNodeWithTag("surface").fetchSemanticsNode()
        assertEquals("menu-content", node.inherited(UiSlotKey))
    }
}
