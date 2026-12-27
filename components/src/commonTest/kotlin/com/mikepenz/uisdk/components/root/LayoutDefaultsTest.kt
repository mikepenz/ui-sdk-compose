package com.mikepenz.uisdk.components.root

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.drawer.Drawer
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.hovercard.HoverCard
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.popover.Popover
import com.mikepenz.uisdk.components.select.Select
import com.mikepenz.uisdk.components.tabs.Tabs
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.compose.layer.PopupHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Containers lay their children out in a column (a tab list in a row) when the app does not. */
@OptIn(ExperimentalTestApi::class)
class LayoutDefaultsTest {
    @Composable
    private fun Two() {
        Box(Modifier.testTag("a").size(20.dp))
        Box(Modifier.testTag("b").size(20.dp))
    }

    private fun ComposeUiTest.bounds(tag: String): Rect = onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    private fun stacked(content: @Composable () -> Unit) = runComposeUiTest {
        setContent { PopupHost(Modifier.fillMaxSize()) { content() } }
        waitForIdle()
        assertEquals(bounds("a").left, bounds("b").left)
        assertEquals(bounds("a").bottom, bounds("b").top)
    }

    private fun sideBySide(content: @Composable () -> Unit) = runComposeUiTest {
        setContent { PopupHost(Modifier.fillMaxSize()) { content() } }
        waitForIdle()
        assertEquals(bounds("a").right, bounds("b").left)
        assertTrue(bounds("a").top == bounds("b").top)
    }

    @Test
    fun field() = stacked { Field { Two() } }

    @Test
    fun aRenderedElementLaysOutItsOwnChildren() = sideBySide {
        Field(render = { modifier, _, content -> Row(modifier) { content() } }) { Two() }
    }

    @Test
    fun dialog() = stacked { Dialog(defaultOpen = true) { DialogContent { Two() } } }

    @Test
    fun alertDialog() = stacked { AlertDialog(defaultOpen = true) { AlertDialogContent { Two() } } }

    @Test
    fun drawer() = stacked { Drawer(defaultOpen = true) { DrawerContent { Two() } } }

    @Test
    fun popover() = stacked { Popover(defaultOpen = true) { PopoverContent { Two() } } }

    @Test
    fun hoverCard() = stacked { HoverCard(defaultOpen = true) { HoverCardContent { Two() } } }

    @Test
    fun tooltip() = stacked { Tooltip(defaultOpen = true) { TooltipContent { Two() } } }

    @Test
    fun menu() = stacked { Menu(defaultOpen = true) { MenuContent { Two() } } }

    @Test
    fun select() = stacked { Select<String>(items = emptyList(), defaultOpen = true) { SelectContent { Two() } } }

    @Test
    fun horizontalTabList() = sideBySide { Tabs<String> { TabsList { Two() } } }

    @Test
    fun verticalTabList() = stacked { Tabs<String>(orientation = Orientation.Vertical) { TabsList { Two() } } }
}
