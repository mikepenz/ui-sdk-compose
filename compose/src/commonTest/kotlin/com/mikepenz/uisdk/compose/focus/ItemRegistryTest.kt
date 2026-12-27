package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.typeahead.createTypeahead
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ItemRegistryTest {
    @Composable
    private fun Entry(r: ItemRegistry<String>, key: String, label: String, disabled: Boolean = false) {
        Box(Modifier.testTag(key).size(20.dp).registeredItem(r, key, label, disabled, focusable = true))
    }

    /** A slot based menu: rows live in a slot lambda, one is conditional, one sits in a nested slot. */
    @Composable
    private fun Menu(r: ItemRegistry<String>, showOpen: Boolean = false, saveDisabled: Boolean = false) {
        Column {
            Entry(r, "new", "New")
            if (showOpen) Entry(r, "open", "Open")
            Entry(r, "save", "Save", saveDisabled)
            Slot { Entry(r, "share", "Share") }
            Slot { Entry(r, "exit", "Exit") }
        }
    }

    @Composable
    private fun Slot(content: @Composable () -> Unit) = content()

    @Test
    fun snapshotListsKeysLabelsAndDisabledInOnScreenOrder() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent {
            r = rememberItemRegistry()
            Menu(r, saveDisabled = true)
        }
        waitForIdle()
        val s = r.snapshot()
        assertEquals(listOf("new", "save", "share", "exit"), s.keys)
        assertEquals(listOf("New", "Save", "Share", "Exit"), s.labels)
        assertEquals(listOf(false, true, false, false), s.disabled)
        assertEquals(4, s.size)
        assertEquals(2, s.indexOf("share"))
        assertEquals(-1, s.indexOf(null))
        assertTrue(s.isDisabled(1))
        assertFalse(s.isDisabled(9))
    }

    @Test
    fun conditionalItemsJoinAndLeaveAtTheirScreenPosition() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var show by mutableStateOf(false)
        setContent {
            r = rememberItemRegistry()
            Menu(r, showOpen = show)
        }
        waitForIdle()
        assertEquals(listOf("new", "save", "share", "exit"), r.snapshot().keys)
        show = true
        waitForIdle()
        assertEquals(listOf("new", "open", "save", "share", "exit"), r.snapshot().keys, "inserted in the middle")
        assertTrue(r.contains("open"))
        show = false
        waitForIdle()
        assertFalse(r.contains("open"))
        assertEquals(listOf("new", "save", "share", "exit"), r.snapshot().keys)
    }

    @Test
    fun compositionOrderAppendsLateItems() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var show by mutableStateOf(false)
        setContent {
            r = rememberItemRegistry(ItemOrder.Composition)
            Menu(r, showOpen = show)
        }
        waitForIdle()
        assertEquals(listOf("new", "save", "share", "exit"), r.snapshot().keys)
        show = true
        waitForIdle()
        assertEquals(listOf("new", "save", "share", "exit", "open"), r.snapshot().keys)
    }

    @Test
    fun rowsAreOrderedLeftToRight() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent {
            r = rememberItemRegistry()
            Row {
                Entry(r, "c", "C")
                Entry(r, "a", "A")
                Entry(r, "b", "B")
            }
        }
        waitForIdle()
        assertEquals(listOf("c", "a", "b"), r.snapshot().keys, "layout order, not alphabetical")
    }

    @Test
    fun labelAndDisabledUpdateWithTheLatestComposition() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var label by mutableStateOf("Cut")
        var off by mutableStateOf(false)
        setContent {
            r = rememberItemRegistry()
            Entry(r, "cut", label, off)
        }
        waitForIdle()
        label = "Clip"
        off = true
        waitForIdle()
        assertEquals(listOf("Clip"), r.snapshot().labels)
        assertEquals(listOf(true), r.snapshot().disabled)
    }

    @Test
    fun focusByKeyMovesRealFocus() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent {
            r = rememberItemRegistry()
            Menu(r)
        }
        waitForIdle()
        assertTrue(r.focus("share"))
        waitForIdle()
        onNodeWithTag("share").assertIsFocused()
        assertEquals("share", r.focusedKey)
        assertFalse(r.focus("nope"))
    }

    @Test
    fun focusIndexUsesTheCurrentOrder() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent {
            r = rememberItemRegistry()
            Menu(r, showOpen = true)
        }
        waitForIdle()
        assertTrue(r.focusIndex(1))
        waitForIdle()
        onNodeWithTag("open").assertIsFocused()
        assertFalse(r.focusIndex(99))
        assertFalse(r.focusIndex(-1))
    }

    @Test
    fun disabledItemsAreRefusedUnlessAllowed() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent {
            r = rememberItemRegistry()
            Menu(r, saveDisabled = true)
        }
        waitForIdle()
        assertFalse(r.focus("save"))
        waitForIdle()
        onNodeWithTag("save").assertIsNotFocused()
        assertTrue(r.focus("save", allowDisabled = true))
        waitForIdle()
        onNodeWithTag("save").assertIsFocused()
    }

    @Test
    fun customFocusActionReplacesTheRequester() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var called = 0
        setContent {
            r = rememberItemRegistry()
            Box(Modifier.testTag("x").size(20.dp).registeredItem(r, "x", "X", focus = { called++ }))
        }
        waitForIdle()
        assertTrue(r.focus("x"))
        assertEquals(1, called)
    }

    @Test
    fun relativeMovesSkipDisabledAndHonorLoop() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent {
            r = rememberItemRegistry()
            Menu(r, saveDisabled = true)
        }
        waitForIdle()
        assertEquals("new", r.focusFirst())
        waitForIdle()
        assertEquals("share", r.focusRelative(1), "save is disabled")
        waitForIdle()
        onNodeWithTag("share").assertIsFocused()
        assertEquals("new", r.focusRelative(-1))
        waitForIdle()
        assertNull(r.focusRelative(-1), "no wrap without loop")
        assertEquals("exit", r.focusRelative(-1, loop = true))
        waitForIdle()
        assertEquals("exit", r.focusLast())
        assertNull(r.focusRelative(1))
        assertEquals("new", r.focusRelative(1, loop = true))
    }

    @Test
    fun relativeFromNothingStartsAtTheEnds() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent {
            r = rememberItemRegistry()
            Menu(r)
        }
        waitForIdle()
        assertEquals("new", r.focusRelative(1))
        assertEquals("exit", r.focusRelative(-1, from = null))
    }

    @Test
    fun typeaheadFocusesTheMatchingItem() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var now = 0L
        setContent {
            r = rememberItemRegistry(typeahead = createTypeahead(clock = { now }))
            Menu(r, showOpen = true)
        }
        waitForIdle()
        assertEquals("open", r.typeahead('o'.code))
        waitForIdle()
        onNodeWithTag("open").assertIsFocused()
        now += 1000
        assertEquals("exit", r.typeahead('e'.code))
        waitForIdle()
        onNodeWithTag("exit").assertIsFocused()
        now += 1000
        assertNull(r.typeahead('z'.code))
    }

    @Test
    fun typeaheadCyclesAndSkipsDisabledItems() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var now = 0L
        setContent {
            r = rememberItemRegistry(typeahead = createTypeahead(clock = { now }))
            Column {
                Entry(r, "sa", "Save")
                Entry(r, "sb", "Save as", disabled = true)
                Entry(r, "sh", "Share")
                Entry(r, "se", "Select all")
            }
        }
        waitForIdle()
        assertEquals("sa", r.typeahead('s'.code))
        waitForIdle()
        now += 1000
        assertEquals("sh", r.typeahead('s'.code), "next match after the focused item, disabled skipped")
        waitForIdle()
        now += 1000
        assertEquals("se", r.typeahead('s'.code))
        waitForIdle()
        now += 1000
        assertEquals("sa", r.typeahead('s'.code), "wraps")
    }

    @Test
    fun multiCharacterQueriesNarrowTheMatch() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var now = 0L
        setContent {
            r = rememberItemRegistry(typeahead = createTypeahead(clock = { now }))
            Menu(r)
        }
        waitForIdle()
        assertEquals("save", r.typeahead('s'.code))
        waitForIdle()
        now += 100
        assertEquals("share", r.typeahead('h'.code))
        waitForIdle()
        onNodeWithTag("share").assertIsFocused()
    }

    @Test
    fun typeaheadSeesItemsThatAppearedLater() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var show by mutableStateOf(false)
        var now = 0L
        setContent {
            r = rememberItemRegistry(typeahead = createTypeahead(clock = { now }))
            Menu(r, showOpen = show)
        }
        waitForIdle()
        assertNull(r.typeahead('o'.code))
        now += 1000
        show = true
        waitForIdle()
        assertEquals("open", r.typeahead('o'.code))
    }

    @Test
    fun typeaheadContinuesFromAnExplicitCurrentKey() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent {
            r = rememberItemRegistry(typeahead = createTypeahead(clock = { 0L }))
            Column {
                Entry(r, "1", "Alpha")
                Entry(r, "2", "Alpine")
            }
        }
        waitForIdle()
        assertEquals("2", r.typeahead('a'.code, current = "1"))
    }

    @Test
    fun focusedKeyClearsWhenFocusLeaves() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        var show by mutableStateOf(true)
        setContent {
            r = rememberItemRegistry()
            Column {
                if (show) Entry(r, "a", "A")
                Entry(r, "b", "B")
            }
        }
        waitForIdle()
        r.focus("a")
        waitForIdle()
        assertEquals("a", r.focusedKey)
        show = false
        waitForIdle()
        assertNull(r.focusedKey)
        assertFalse(r.contains("a"))
    }

    @Test
    fun emptyRegistryResolvesNothing() = runComposeUiTest {
        lateinit var r: ItemRegistry<String>
        setContent { r = rememberItemRegistry() }
        waitForIdle()
        assertEquals(0, r.snapshot().size)
        assertNull(r.typeahead('a'.code))
        assertNull(r.focusFirst())
        assertNull(r.focusLast())
        assertFalse(r.focusIndex(0))
    }
}
