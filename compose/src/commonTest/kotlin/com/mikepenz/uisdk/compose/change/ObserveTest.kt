package com.mikepenz.uisdk.compose.change

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.drag.ReorderHandle
import com.mikepenz.uisdk.compose.drag.rememberReorder
import com.mikepenz.uisdk.compose.drag.reorderItem
import com.mikepenz.uisdk.compose.runSynchronously
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeObserver
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.ObservedChange
import com.mikepenz.uisdk.core.change.withSource
import com.mikepenz.uisdk.core.history.HistoryRecorder
import com.mikepenz.uisdk.core.history.REDACTED_VALUE
import com.mikepenz.uisdk.core.layer.ChangeReason
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private object Press : ChangeReason {
    override val id: String = "trigger-press"
}

@OptIn(ExperimentalTestApi::class)
class ObserveTest {
    private class Log : ChangeObserver {
        val changes = mutableListOf<ObservedChange>()
        val removed = mutableListOf<String>()

        override fun onChange(change: ObservedChange) {
            changes += change
        }

        override fun onRemoved(ref: String) {
            removed += ref
        }

        fun lines(): List<String> = changes.map { "${it.label}:${it.previous}->${it.value}:${it.reasonId}:${it.source}" }
    }

    @Test
    fun acceptedChangesAreReportedCanceledOnesAreNotAndUndoPutsThemBack() = runComposeUiTest {
        val log = Log()
        val outer = Log()
        val recorder = HistoryRecorder()
        lateinit var state: ControllableState<Int, ChangeReason>
        var shown by mutableStateOf(true)
        var cancel = false
        setContent {
            ObserveChanges(outer) {
                ObserveChanges(
                    object : ChangeObserver {
                        override fun onChange(change: ObservedChange) {
                            log.onChange(change)
                            recorder.onChange(change)
                        }

                        override fun onRemoved(ref: String) = recorder.onRemoved(ref)
                    },
                ) {
                    if (shown) {
                        ChangeScope(ref = "count", label = "Count", component = "stepper") {
                            state = rememberControllable<Int, ChangeReason>(
                                value = null,
                                defaultValue = 0,
                                onChange = { _, details -> if (cancel) details.cancel() },
                            )
                        }
                    }
                }
            }
        }
        runOnIdle { state.change(1, Press) }
        runOnIdle { withSource(ChangeSource.Agent) { state.change(2, Press) } }
        runOnIdle {
            cancel = true
            state.change(3, Press)
            state.change(2, Press)
            cancel = false
        }
        runOnIdle {
            assertEquals(
                listOf("Count:0->1:trigger-press:Programmatic", "Count:1->2:trigger-press:Agent"),
                log.lines(),
            )
            assertEquals(log.lines(), outer.lines())
            assertEquals("stepper", log.changes.first().component)
            runSynchronously { recorder.undoSource(ChangeSource.Agent) }
            assertEquals(1, state.value)
            runSynchronously { recorder.undo() }
        }
        runOnIdle { shown = false }
        runOnIdle { assertEquals(listOf("count"), outer.removed) }
    }

    @Test
    fun controlledAndRedactedControlsAreReportedWithoutTheirSecrets() = runComposeUiTest {
        val log = Log()
        var value by mutableStateOf("a")
        lateinit var state: ControllableState<String, ChangeReason>
        setContent {
            ObserveChanges(log) {
                ChangeScope(label = "Password", redacted = true) {
                    state = rememberControllable(value, "", { next, _ -> value = next })
                }
            }
        }
        runOnIdle { state.change("secret", Press) }
        runOnIdle {
            val change = log.changes.single()
            assertEquals("secret", value)
            assertEquals(REDACTED_VALUE, change.value)
            assertEquals(REDACTED_VALUE, change.previous)
            assertNull(change.restore)
            assertTrue(change.ref.startsWith("control-"))
        }
    }

    @Test
    fun aKeyboardReorderIsReportedWithItsKeyEventAndCanBeUndone() = runComposeUiTest {
        val log = Log()
        val recorder = HistoryRecorder()
        val events = mutableListOf<Any?>()
        lateinit var handle: ReorderHandle
        setContent {
            ObserveChanges(recorder) {
                ObserveChanges(log) {
                    val reorder = rememberReorder(
                        defaultValue = listOf("a", "b"),
                        onValueChange = { _, details: ChangeDetails<*> -> events += details.event },
                    )
                    handle = reorder
                    Column {
                        for (k in reorder.order) key(k) { Box(Modifier.testTag(k).size(50.dp).reorderItem(reorder, k)) }
                    }
                }
            }
        }
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput {
            pressKey(Key.Spacebar)
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        runOnIdle {
            assertEquals(listOf("b", "a"), handle.order)
            val change = log.changes.single()
            assertEquals(listOf("a", "b"), change.previous)
            assertEquals(listOf("b", "a"), change.value)
            assertEquals(ChangeSource.Keyboard, change.source)
            assertTrue(events.single() is androidx.compose.ui.input.key.KeyEvent)
            runSynchronously { recorder.undo() }
        }
        runOnIdle {
            assertEquals(listOf("a", "b"), handle.order)
            runSynchronously { recorder.redo() }
        }
        runOnIdle { assertEquals(listOf("b", "a"), handle.order) }
    }

    @Test
    fun aScopeInsideARedactedOneRenamesAndNeverLiftsIt() = runComposeUiTest {
        val log = Log()
        var withheld by mutableStateOf(false)
        lateinit var state: ControllableState<String, ChangeReason>
        setContent {
            ObserveChanges(log) {
                ChangeScope(label = "Card", redacted = withheld) {
                    ChangeScope(ref = "number", label = "Number") {
                        ChangeScope(redacted = false) {
                            ChangeScope(ref = "number", label = "Number") {
                                state = rememberControllable(null, "", null)
                            }
                        }
                    }
                }
            }
        }
        runOnIdle { state.change("open", Press) }
        withheld = true
        runOnIdle { state.change("4111", Press) }
        runOnIdle {
            assertEquals(listOf(false, true), log.changes.map { it.redacted })
            val change = log.changes.last()
            assertEquals("number", change.ref)
            assertEquals("Number", change.label)
            assertEquals(REDACTED_VALUE, change.value)
            assertEquals(REDACTED_VALUE, change.previous)
            assertNull(change.restore)
        }
    }
}
