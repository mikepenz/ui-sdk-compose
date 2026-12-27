package com.mikepenz.uisdk.compose.change

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeResult
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.CommitDetails
import com.mikepenz.uisdk.core.change.Controller
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private enum class Why { Click }

@OptIn(ExperimentalTestApi::class)
class ChangeTest {
    @Composable
    private fun Counter(
        controlled: Int?,
        onChange: ((Int, ChangeDetails<Why>) -> Unit)?,
        cancel: Boolean = false,
        results: MutableList<Boolean>? = null,
    ) {
        val state = rememberControllable(controlled, defaultValue = 10, onChange = { v, d ->
            if (cancel) d.cancel()
            onChange?.invoke(v, d)
        })
        val change = rememberChange(state) { ChangeSource.Mouse }
        Column {
            BasicText(state.value.toString(), Modifier.testTag("value"))
            Box(Modifier.testTag("inc").size(20.dp).clickable { val ok = change(state.value + 1, Why.Click); results?.add(ok) })
        }
    }

    @Test
    fun uncontrolledStartsAtDefaultAndWritesChanges() = runComposeUiTest {
        val calls = mutableListOf<Pair<Int, ChangeDetails<Why>>>()
        setContent { Counter(null, { v, d -> calls += v to d }) }
        onNodeWithTag("value").assertTextEquals("10")
        onNodeWithTag("inc").performClick()
        onNodeWithTag("value").assertTextEquals("11")
        onNodeWithTag("inc").performClick()
        onNodeWithTag("value").assertTextEquals("12")
        assertEquals(listOf(11, 12), calls.map { it.first })
        assertEquals(Why.Click, calls[0].second.reason)
        assertEquals(ChangeSource.Mouse, calls[0].second.source)
    }

    @Test
    fun canceledUncontrolledChangeIsNotWritten() = runComposeUiTest {
        val results = mutableListOf<Boolean>()
        setContent { Counter(null, null, cancel = true, results = results) }
        onNodeWithTag("inc").performClick()
        onNodeWithTag("value").assertTextEquals("10")
        assertEquals(listOf(false), results)
    }

    @Test
    fun canceledControlledChangeReportsItWasRefused() = runComposeUiTest {
        val results = mutableListOf<Boolean>()
        setContent { Counter(5, null, cancel = true, results = results) }
        onNodeWithTag("inc").performClick()
        onNodeWithTag("value").assertTextEquals("5")
        assertEquals(listOf(false), results)
    }

    @Test
    fun controlledNullIsTheCallersAndNotUncontrolled() = runComposeUiTest {
        var chosen: String? by mutableStateOf(null)
        var write by mutableStateOf(false)
        val asked = mutableListOf<String?>()
        lateinit var holder: ControllableState<String?, Why>
        setContent {
            holder = rememberControllable<String?, Why>(
                chosen,
                defaultValue = "default",
                onChange = { v, d ->
                    asked += v
                    if (v == "no") d.cancel() else if (write) chosen = v
                },
                controlled = true,
            )
            BasicText(holder.value ?: "none", Modifier.testTag("v"))
        }
        onNodeWithTag("v").assertTextEquals("none")
        runOnIdle {
            assertTrue(holder.isControlled)
            assertEquals(ChangeResult.Unchanged, holder.request(null, Why.Click))
            assertEquals(ChangeResult.Refused, holder.request("no", Why.Click))
            // Asked of the owner, who has not written it.
            assertEquals(ChangeResult.Requested, holder.request("a", Why.Click))
        }
        onNodeWithTag("v").assertTextEquals("none")
        runOnIdle { write = true }
        runOnIdle { assertEquals(ChangeResult.Requested, holder.request("b", Why.Click)) }
        onNodeWithTag("v").assertTextEquals("b")
        runOnIdle { chosen = null }
        onNodeWithTag("v").assertTextEquals("none")
        assertEquals(listOf<String?>("no", "a", "b"), asked)
    }

    @Test
    fun controlledOnlyReportsAndFollowsTheCaller() = runComposeUiTest {
        var external by mutableStateOf(5)
        val reported = mutableListOf<Int>()
        setContent { Counter(external, { v, _ -> reported += v }) }
        onNodeWithTag("value").assertTextEquals("5")
        onNodeWithTag("inc").performClick()
        // the caller did not accept the change: still 5
        onNodeWithTag("value").assertTextEquals("5")
        assertEquals(listOf(6), reported)
        runOnIdle { external = 42 }
        onNodeWithTag("value").assertTextEquals("42")
        onNodeWithTag("inc").performClick()
        assertEquals(listOf(6, 43), reported)
        onNodeWithTag("value").assertTextEquals("42")
    }

    @Test
    fun controlledChangeWrittenBackByCallerRecomposes() = runComposeUiTest {
        var external by mutableStateOf(1)
        setContent { Counter(external, { v, _ -> external = v }) }
        onNodeWithTag("inc").performClick()
        onNodeWithTag("value").assertTextEquals("2")
        onNodeWithTag("inc").performClick()
        onNodeWithTag("value").assertTextEquals("3")
    }

    @Test
    fun latestOnChangeIsUsedAfterRecomposition() = runComposeUiTest {
        var generation by mutableStateOf(0)
        val seen = mutableListOf<Int>()
        setContent {
            val g = generation
            Counter(null, { _, _ -> seen += g })
        }
        onNodeWithTag("inc").performClick()
        runOnIdle { generation = 1 }
        onNodeWithTag("inc").performClick()
        assertEquals(listOf(0, 1), seen)
    }

    @Test
    fun switchingFromControlledToUncontrolledKeepsValue() = runComposeUiTest {
        var external: Int? by mutableStateOf(7)
        setContent { Counter(external, null) }
        onNodeWithTag("value").assertTextEquals("7")
        runOnIdle { external = null }
        onNodeWithTag("value").assertTextEquals("7")
        onNodeWithTag("inc").performClick()
        onNodeWithTag("value").assertTextEquals("8")
    }

    @Test
    fun silentSetDoesNotCallOnChange() = runComposeUiTest {
        var holder: ControllableState<Int, Why>? = null
        val calls = mutableListOf<Int>()
        setContent {
            val s = rememberControllable<Int, Why>(null, 0, { v, _ -> calls += v })
            holder = s
            BasicText(s.value.toString(), Modifier.testTag("v"))
        }
        runOnIdle { holder!!.set(9) }
        onNodeWithTag("v").assertTextEquals("9")
        assertTrue(calls.isEmpty())
        assertFalse(holder!!.isControlled)
    }

    @Test
    fun commitReportsToLatestCallbackWithoutWriting() = runComposeUiTest {
        var tag by mutableStateOf("a")
        val commits = mutableListOf<String>()
        setContent {
            val t = tag
            val commit = rememberCommit<Int, Why>({ v, d: CommitDetails<Why> -> commits += "$t:$v:${d.reason}:${d.source}" })
            Box(Modifier.testTag("c").size(20.dp).clickable { commit(3, Why.Click, ChangeSource.Touch) })
        }
        onNodeWithTag("c").performClick()
        runOnIdle { tag = "b" }
        onNodeWithTag("c").performClick()
        assertEquals(listOf("a:3:Click:Touch", "b:3:Click:Touch"), commits)
    }

    @Test
    fun controllerAttachesWhileInCompositionAndDetachesOnLeaving() = runComposeUiTest {
        lateinit var controller: Controller<String>
        var show by mutableStateOf(true)
        var instance by mutableStateOf("one")
        setContent {
            val c = rememberController<String>()
            controller = c
            if (show) c.AttachEffect(instance)
        }
        runOnIdle {
            assertEquals("one", controller.target)
            assertEquals(3, controller.call { it.length })
            instance = "three"
        }
        runOnIdle { assertEquals("three", controller.target) }
        runOnIdle { show = false }
        runOnIdle {
            assertNull(controller.target)
            assertNull(controller.call { it.length })
        }
    }
}
