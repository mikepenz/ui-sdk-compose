package com.mikepenz.uisdk.compose.focus

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.list.rememberVirtualizer
import com.mikepenz.uisdk.compose.nav.press
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Keyboard entry into a group whose tab stop is not on screen: a list of 100 rows of 20dp in a 100dp window, with a
 * focusable element before and after it.
 */
@OptIn(ExperimentalTestApi::class)
class RovingFocusEntryTest {
    private val keys = (0 until 100).map { "k$it" }

    private lateinit var list: LazyListState
    private lateinit var scope: CoroutineScope
    private lateinit var controller: RovingFocusHandle<String>
    private val focused = ArrayList<String>()
    private val listRequester = FocusRequester()

    private enum class Reveal { None, ToStart, Minimal }

    @Composable
    private fun Screen(
        reveal: Reveal,
        preferred: String? = null,
        disabled: (String) -> Boolean = { false },
        focusable: (String) -> Boolean = { true },
        container: Modifier = Modifier,
        custom: (suspend (Int) -> Unit)? = null,
    ) {
        list = rememberLazyListState()
        scope = rememberCoroutineScope()
        val virtualizer = rememberVirtualizer(list)
        val c = rememberRovingFocus(
            keys,
            preferred = preferred,
            disabled = disabled,
            focusable = focusable,
            reveal = custom ?: when (reveal) {
                Reveal.None -> null
                Reveal.ToStart -> ({ list.scrollToItem(it) })
                Reveal.Minimal -> ({ virtualizer.scrollToIndex(it) })
            },
        )
        controller = c
        Column {
            Box(Modifier.testTag("before").size(20.dp).focusable())
            LazyColumn(Modifier.height(100.dp).focusRequester(listRequester).then(container).rovingFocusGroup(c), state = list) {
                items(keys, key = { it }) { k ->
                    Box(Modifier.testTag(k).fillMaxWidth().height(20.dp).rovingFocusItem(c, k, onFocus = { focused.add(k) }))
                }
            }
            Box(Modifier.testTag("after").size(20.dp).focusable())
        }
    }

    private fun ComposeUiTest.scrollTo(index: Int) {
        runOnIdle { scope.launch { list.scrollToItem(index) } }
        waitForIdle()
    }

    private fun ComposeUiTest.focusOn(tag: String) {
        onNodeWithTag(tag).requestFocus().assertIsFocused()
        focused.clear()
    }

    private fun ComposeUiTest.assertWindowStartsAt(index: Int) = runOnIdle {
        assertEquals(index to 0, list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset)
    }

    @Test
    fun tabRevealsTheStopAndTabAgainLeaves() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart) }
        focusOn("before")
        scrollTo(60)
        onNodeWithTag("k0").assertDoesNotExist()
        press(Key.Tab)
        onNodeWithTag("k0").assertIsFocused()
        runOnIdle { assertEquals(listOf("k0"), focused, "the stand-in passes focus on without saying it had it") }
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("k0").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun aStopThatScrolledBackIsTheOnlyOne() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart) }
        focusOn("after")
        repeat(3) {
            scrollTo(60)
            scrollTo(0)
        }
        press(Key.Tab, shift = true)
        onNodeWithTag("k0").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun tabWrappingAroundEntersTheListToo() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart) }
        focusOn("after")
        scrollTo(60)
        press(Key.Tab) // wraps to "before"
        onNodeWithTag("before").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("k0").assertIsFocused()
    }

    @Test
    fun shiftTabRevealsTheStopAndShiftTabAgainLeaves() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart) }
        focusOn("after")
        scrollTo(60)
        press(Key.Tab, shift = true)
        onNodeWithTag("k0").assertIsFocused()
        runOnIdle { assertEquals("k0", controller.tabStop) }
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun withoutRevealAnItemOnScreenTakesOver() = runComposeUiTest {
        setContent { Screen(Reveal.None) }
        focusOn("before")
        scrollTo(60)
        press(Key.Tab)
        onNodeWithTag("k60").assertIsFocused()
        assertWindowStartsAt(60)
        runOnIdle {
            assertEquals("k60", controller.tabStop)
            assertEquals(listOf("k60"), focused)
        }
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("k60").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun shiftTabWithoutRevealAlsoTakesOverAndLeaves() = runComposeUiTest {
        setContent { Screen(Reveal.None) }
        focusOn("after")
        scrollTo(60)
        press(Key.Tab, shift = true)
        onNodeWithTag("k60").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun aStopOnScreenKeepsTheTraversalOrder() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart) }
        focusOn("k0")
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        onNodeWithTag("k2").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("k2").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("k2").assertIsFocused()
        assertWindowStartsAt(0)
    }

    @Test
    fun scrollingTheStopAwayNeitherScrollsNorTakesFocus() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart) }
        focusOn("before")
        scrollTo(60)
        onNodeWithTag("before").assertIsFocused()
        assertWindowStartsAt(60)
        runOnIdle {
            assertNull(controller.focusedKey)
            assertEquals("k0", controller.tabStop)
            assertEquals(emptyList(), focused)
        }
    }

    @Test
    fun aRequestForAnItemOnScreenDoesNotRevealTheStop() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart) }
        focusOn("before")
        scrollTo(60)
        onNodeWithTag("k60").requestFocus().assertIsFocused()
        assertWindowStartsAt(60)
        runOnIdle { assertEquals("k60", controller.tabStop) }
    }

    @Test
    fun aRequestForTheListDoesNotRevealTheStop() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart) }
        focusOn("before")
        scrollTo(60)
        runOnIdle { listRequester.requestFocus() }
        waitForIdle()
        onNodeWithTag("k60").assertIsFocused()
        assertWindowStartsAt(60)
    }

    @Test
    fun aVirtualizerRevealScrollsUpOnlyUntilTheStopShows() = runComposeUiTest {
        setContent { Screen(Reveal.Minimal) }
        focusOn("k0")
        repeat(10) { press(Key.DirectionDown) }
        press(Key.Tab)
        scrollTo(60)
        press(Key.Tab, shift = true)
        onNodeWithTag("k10").assertIsFocused()
        assertWindowStartsAt(10)
    }

    @Test
    fun aVirtualizerRevealScrollsDownOnlyUntilTheStopShows() = runComposeUiTest {
        // The preferred row has never been composed.
        setContent { Screen(Reveal.Minimal, preferred = "k50") }
        focusOn("before")
        press(Key.Tab)
        onNodeWithTag("k50").assertIsFocused()
        assertWindowStartsAt(46)
    }

    @Test
    fun withoutRevealTheFirstFullyVisibleItemTakesOver() = runComposeUiTest {
        setContent { Screen(Reveal.None) }
        focusOn("before")
        scrollTo(60)
        runOnIdle { scope.launch { list.scrollToItem(60, 15) } }
        waitForIdle()
        press(Key.Tab)
        onNodeWithTag("k61").assertIsFocused()
        runOnIdle { assertEquals(60 to true, list.firstVisibleItemIndex to (list.firstVisibleItemScrollOffset > 0)) }
    }

    @Test
    fun thePreferredItemStandsInWhenItShows() = runComposeUiTest {
        setContent { Screen(Reveal.None, preferred = "k62") }
        focusOn("k0") // k0 becomes the stop.
        press(Key.Tab)
        scrollTo(60)
        press(Key.Tab, shift = true)
        onNodeWithTag("k62").assertIsFocused()
    }

    @Test
    fun disabledItemsAreStandInsOnlyWhenNothingElseIs() = runComposeUiTest {
        var all by mutableStateOf(false)
        setContent { Screen(Reveal.None, disabled = { all || it == "k60" }) }
        focusOn("before")
        scrollTo(60)
        press(Key.Tab)
        onNodeWithTag("k61").assertIsFocused()
        // Every item disabled: the group is still entered, like one whose disabled stop is on screen.
        press(Key.Tab, shift = true)
        runOnIdle { all = true }
        scrollTo(20)
        press(Key.Tab)
        onNodeWithTag("k20").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun aGroupWithNothingFocusableIsPassedBy() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart, focusable = { false }) }
        focusOn("before")
        scrollTo(60)
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun aGroupTakenOutOfTraversalStaysOut() = runComposeUiTest {
        setContent { Screen(Reveal.ToStart, container = Modifier.focusProperties { onEnter = { cancelFocusChange() } }) }
        focusOn("before")
        scrollTo(60)
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        assertWindowStartsAt(60)
    }

    @Test
    fun aRevealThatShowsNothingLeavesTheStandInAsTheStop() = runComposeUiTest {
        setContent { Screen(Reveal.None, custom = { }) }
        focusOn("before")
        scrollTo(60)
        press(Key.Tab)
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onNodeWithTag("k60").assertIsFocused()
        runOnIdle {
            assertEquals("k60", controller.tabStop)
            assertEquals(listOf("k60"), focused)
        }
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
    }

    @Test
    fun focusThatLeftWhileRevealingIsNotTakenBack() = runComposeUiTest {
        val gate = CompletableDeferred<Unit>()
        setContent { Screen(Reveal.None, custom = { gate.await(); list.scrollToItem(it) }) }
        focusOn("before")
        scrollTo(60)
        press(Key.Tab)
        onNodeWithTag("k60").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        runOnIdle { gate.complete(Unit) }
        waitForIdle()
        onNodeWithTag("after").assertIsFocused()
        runOnIdle { assertEquals("k0", controller.tabStop) }
    }

    @Test
    fun aRevealCutShortByAnotherScrollEndsWithTheStandIn() = runComposeUiTest {
        setContent { Screen(Reveal.None, custom = { throw CancellationException("a finger took the scroll") }) }
        focusOn("before")
        scrollTo(60)
        press(Key.Tab)
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onNodeWithTag("k60").assertIsFocused()
        runOnIdle { assertEquals("k60", controller.tabStop) }
    }

    @Test
    fun aStopThatIsComposedButNotPlacedIsStoodInFor() = runComposeUiTest {
        var placeFirst by mutableStateOf(true)
        setContent {
            val c = rememberRovingFocus(keys.take(3))
            controller = c
            Column {
                Box(Modifier.testTag("before").size(20.dp).focusable())
                Layout(
                    content = { keys.take(3).forEach { k -> Box(Modifier.testTag(k).size(20.dp).rovingFocusItem(c, k)) } },
                    modifier = Modifier.rovingFocusGroup(c),
                ) { measurables, constraints ->
                    val placeables = measurables.map { it.measure(constraints) }
                    layout(100, 100) {
                        placeables.forEachIndexed { i, p -> if (i > 0 || placeFirst) p.place(0, i * 20) }
                    }
                }
                Box(Modifier.testTag("after").size(20.dp).focusable())
            }
        }
        focusOn("after")
        runOnIdle { placeFirst = false }
        waitForIdle()
        runOnIdle { placeFirst = true }
        waitForIdle()
        // Placed again, the stop (k0) is the only one: nothing stands in for it.
        press(Key.Tab, shift = true)
        onNodeWithTag("k0").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
        runOnIdle { placeFirst = false }
        waitForIdle()
        press(Key.Tab)
        onNodeWithTag("k1").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        // Placed again, the stop it now is (k1) is the only one.
        runOnIdle { placeFirst = true }
        waitForIdle()
        press(Key.Tab, shift = true)
        onNodeWithTag("k1").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
    }

    @Test
    fun anItemMarkedAfterItWasPlacedCountsAsOnScreen() = runComposeUiTest {
        var marked by mutableStateOf(false)
        setContent {
            val c = rememberRovingFocus(keys.take(3))
            Column {
                Box(Modifier.testTag("before").size(20.dp).focusable())
                Column(Modifier.rovingFocusGroup(c)) {
                    keys.take(3).forEach { k ->
                        // The stop (k0) gets its modifier late: nothing may stand in for it then.
                        val item = if (k != "k0" || marked) Modifier.rovingFocusItem(c, k) else Modifier
                        Box(Modifier.testTag(k).size(20.dp).then(item))
                    }
                }
                Box(Modifier.testTag("after").size(20.dp).focusable())
            }
        }
        waitForIdle()
        runOnIdle { marked = true }
        waitForIdle()
        focusOn("before")
        press(Key.Tab)
        onNodeWithTag("k0").assertIsFocused()
        press(Key.Tab)
        onNodeWithTag("after").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("k0").assertIsFocused()
        press(Key.Tab, shift = true)
        onNodeWithTag("before").assertIsFocused()
        onNodeWithTag("k1").assertIsNotFocused()
    }

    @Test
    fun aStandInSeesFocusOnlyForAMoment() = runComposeUiTest {
        val seen = ArrayList<String>()
        setContent {
            list = rememberLazyListState()
            scope = rememberCoroutineScope()
            val c = rememberRovingFocus(keys, reveal = { list.scrollToItem(it) })
            Column {
                Box(Modifier.testTag("before").size(20.dp).focusable())
                LazyColumn(Modifier.height(100.dp).rovingFocusGroup(c), state = list) {
                    items(keys, key = { it }) { k ->
                        Box(
                            Modifier.testTag(k).fillMaxWidth().height(20.dp)
                                .onFocusChanged { if (it.isFocused) seen.add(k) }
                                .rovingFocusItem(c, k),
                        )
                    }
                }
            }
        }
        onNodeWithTag("before").requestFocus()
        scrollTo(60)
        press(Key.Tab)
        onNodeWithTag("k0").assertIsFocused()
        runOnIdle { assertEquals(listOf("k60", "k0"), seen) }
    }
}
