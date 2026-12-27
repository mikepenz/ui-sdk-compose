package com.mikepenz.uisdk.components.listpopup

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.combobox.Combobox
import com.mikepenz.uisdk.components.combobox.MultiCombobox
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.list.ListOption
import com.mikepenz.uisdk.core.list.noFilter
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration

@OptIn(ExperimentalTestApi::class)
class AsyncOptionsTest {
    private class Server {
        val requests = mutableListOf<Pair<String, Int>>()
        var cancelled = 0
        var fail = false
        var gate: CompletableDeferred<Unit>? = null

        suspend fun search(query: String, page: Int): AsyncPage<String> {
            requests += query to page
            try {
                gate?.await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                cancelled++
                throw e
            }
            check(!fail) { "down" }
            return AsyncPage(listOf(ListOption("$query$page", "$query page $page")), hasMore = page == 0)
        }
    }

    @Test
    fun typingIsDebouncedCancelledPagedAndReloaded() = runComposeUiTest {
        val server = Server()
        lateinit var options: AsyncOptions<String>
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                options = rememberAsyncOptions(minLength = 2, loader = server::search)
                Combobox(
                    items = options.items,
                    filter = noFilter(),
                    status = options.status,
                    onQueryChange = { q, _ -> options.setQuery(q) },
                    onLoadMore = options::loadMore,
                ) {
                    ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    ComboboxContent {
                        ComboboxList { o -> ComboboxItem(o.value, Modifier.testTag(o.value).size(200.dp, 30.dp)) { ComboboxItemText() } }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("a")
        mainClock.advanceTimeBy(500)
        assertTrue(server.requests.isEmpty(), "shorter than minLength")
        onNodeWithTag("input").performTextInput("b")
        mainClock.advanceTimeBy(100)
        assertEquals(OptionsStatus.Loading, options.status)
        assertTrue(server.requests.isEmpty(), "still typing")
        server.gate = CompletableDeferred()
        mainClock.advanceTimeBy(150)
        assertEquals(listOf("ab" to 0), server.requests)
        onNodeWithTag("input").performTextInput("c")
        mainClock.advanceTimeBy(250)
        assertEquals(1, server.cancelled, "the replaced request is cancelled")
        server.gate?.complete(Unit)
        waitForIdle()
        assertTrue(hasTag("abc0") && !hasTag("ab0"))
        assertEquals(OptionsStatus.Idle, options.status)

        // Reaching the last option asks for the next page, which is appended.
        press(Key.DirectionDown)
        mainClock.advanceTimeBy(100)
        assertTrue(hasTag("abc0") && hasTag("abc1"), "${server.requests}")
        assertEquals(false, options.hasMore)

        server.fail = true
        options.reload()
        mainClock.advanceTimeBy(100)
        assertEquals(OptionsStatus.Error, options.status)
        assertEquals("down", options.error?.message)
        assertTrue(hasTag("abc0"), "previous results stay")
        server.fail = false
        options.reload()
        mainClock.advanceTimeBy(100)
        assertEquals(OptionsStatus.Idle, options.status)
        assertEquals(null, options.error)
    }

    @Test
    fun aComboboxSearchesWhatWasTypedNotTheChosenLabel() = runComposeUiTest {
        val server = Server()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                Combobox(rememberAsyncOptions(debounce = Duration.ZERO, loader = server::search)) {
                    ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    ComboboxContent {
                        ComboboxList { o -> ComboboxItem(o.value, Modifier.testTag(o.value).size(200.dp, 30.dp)) { ComboboxItemText() } }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("a")
        waitForIdle()
        onNodeWithTag("a0").performMouseInput { click() }
        waitForIdle()
        onNodeWithTag("input").performMouseInput { click() }
        press(Key.DirectionDown)
        waitForIdle()
        assertTrue(server.requests.none { it.first == "a page 0" }, "${server.requests}")
        assertEquals("", server.requests.last().first)
    }

    @Test
    fun aMultiComboboxKeepsTheLabelOfASelectionTheNextSearchDrops() = runComposeUiTest {
        val server = Server()
        setContent {
            PopupHost(Modifier.fillMaxSize()) {
                MultiCombobox(rememberAsyncOptions(debounce = Duration.ZERO, loader = server::search)) {
                    ComboboxValue { s -> BasicText(s.labels.joinToString(), Modifier.testTag("labels")) }
                    ComboboxInput(Modifier.testTag("input").size(200.dp, 30.dp))
                    ComboboxContent {
                        ComboboxList { o -> ComboboxItem(o.value, Modifier.testTag(o.value).size(200.dp, 30.dp)) { ComboboxItemText() } }
                    }
                }
            }
        }
        onNodeWithTag("input").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("a")
        waitForIdle()
        onNodeWithTag("a0").performMouseInput { click() }
        onNodeWithTag("input").performTextInput("b")
        waitForIdle()
        assertTrue(!hasTag("a0") && hasTag("b0"))
        onNodeWithTag("labels").assertTextEquals("a page 0")
    }

    @Test
    fun immediateLoadsTheStartingQuery() = runComposeUiTest {
        val server = Server()
        lateinit var options: AsyncOptions<String>
        setContent { options = rememberAsyncOptions(query = "q", immediate = true, loader = server::search) }
        waitForIdle()
        assertEquals(listOf("q" to 0), server.requests)
        assertEquals(1, options.items.size)
    }
}
