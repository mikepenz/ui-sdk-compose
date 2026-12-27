package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.CONFIRM_VALUE
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.popup.AbortSignal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class OverlayHostTest {
    private val asked = Overlays()
    private var hosted by mutableStateOf(true)
    private var second by mutableStateOf(false)
    private val answers = mutableListOf<String>()
    private var scope: CoroutineScope? = null

    @Composable
    private fun Host(of: Overlays) {
        OverlayHost(of) { options ->
            AlertDialogBackdrop(Modifier.testTag("backdrop").fillMaxSize()) {}
            AlertDialogContent(Modifier.testTag("content")) {
                Column {
                    AlertDialogTitle(text = options.title) { BasicText(options.title) }
                    options.description?.let { d -> AlertDialogDescription(text = d) { BasicText(d) } }
                    Row {
                        AlertDialogClose(Modifier.testTag("cancel")) { BasicText(options.cancelLabel ?: "Cancel") }
                        AlertDialogClose(Modifier.testTag("confirm"), value = CONFIRM_VALUE) {
                            BasicText((options.confirmLabel ?: "OK") + if (options.destructive) " !" else "")
                        }
                    }
                }
            }
        }
    }

    private fun ComposeUiTest.page(of: Overlays = asked) {
        setContent {
            scope = rememberCoroutineScope()
            PopupHost(Modifier.fillMaxSize()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.testTag("opener").size(20.dp).focusable())
                    if (hosted) Host(of)
                    if (second) Host(of)
                    Box(Modifier.testTag("after").size(20.dp))
                }
            }
        }
        waitForIdle()
    }

    private fun ComposeUiTest.ask(title: String, of: Overlays = asked, signal: AbortSignal? = null): Job {
        val job = scope!!.launch { answers += "$title=" + of.confirm(ConfirmOptions(title, "Gone for good.", "Delete"), signal) }
        waitForIdle()
        return job
    }

    private fun ComposeUiTest.click(tag: String) {
        onNodeWithTag(tag).performMouseInput { click() }
        waitForIdle()
    }

    @Test
    fun confirmAndCancelAnswerAndTheFocusComesBack() = runComposeUiTest {
        page()
        onNodeWithTag("opener").performSemanticsAction(SemanticsActions.RequestFocus)
        ask("one")
        onNodeWithText("one").assertExists()
        onNodeWithText("Delete").assertExists()
        onNodeWithTag("cancel").assertIsFocused()
        click("confirm")
        assertFalse(exists("content"))
        onNodeWithTag("opener").assertIsFocused()
        ask("two")
        click("cancel")
        assertEquals(listOf("one=true", "two=false"), answers)
    }

    @Test
    fun escapeAnswersFalseAndAnOutsidePressAnswersNothing() = runComposeUiTest {
        page()
        ask("one")
        onRoot().performMouseInput { click(bottomRight - center / 4f) }
        waitForIdle()
        assertTrue(exists("content"))
        assertEquals(emptyList(), answers)
        onNodeWithTag("cancel").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(listOf("one=false"), answers)
        assertFalse(exists("content"))
    }

    @Test
    fun aDestructiveQuestionReachesTheHost() = runComposeUiTest {
        page()
        scope!!.launch { asked.confirm(ConfirmOptions("Delete?", confirmLabel = "Delete", destructive = true)) }
        waitForIdle()
        onNodeWithText("Delete !").assertExists()
    }

    @Test
    fun aSecondQuestionWaitsForTheFirst() = runComposeUiTest {
        page()
        ask("one")
        ask("two")
        onNodeWithText("two").assertDoesNotExist()
        click("confirm")
        onNodeWithText("two").assertExists()
        click("cancel")
        assertEquals(listOf("one=true", "two=false"), answers)
    }

    @Test
    fun anAbortAndACanceledCallerWithdrawTheQuestion() = runComposeUiTest {
        page()
        val signal = AbortSignal()
        ask("one", signal = signal)
        runOnIdle { signal.abort() }
        waitForIdle()
        assertEquals(listOf("one=false"), answers)
        assertFalse(exists("content"))
        val job = ask("two")
        ask("three")
        runOnIdle { job.cancel() }
        waitForIdle()
        onNodeWithText("two").assertDoesNotExist()
        onNodeWithText("three").assertExists()
        click("confirm")
        assertEquals(listOf("one=false", "three=true"), answers)
    }

    @Test
    fun withoutAHostTheAnswerIsNoAndSoItIsWhenTheHostLeaves() = runComposeUiTest {
        hosted = false
        page()
        assertFalse(asked.hasHost)
        ask("nobody")
        hosted = true
        waitForIdle()
        assertTrue(asked.hasHost)
        ask("leaving")
        hosted = false
        waitForIdle()
        assertEquals(listOf("nobody=false", "leaving=false"), answers)
        assertFalse(exists("content"))
    }

    @Test
    fun aSecondHostShowsNothingUntilTheFirstLeavesAndThenTakesTheQuestionOver() = runComposeUiTest {
        second = true
        page()
        ask("one")
        onNodeWithText("one").assertExists() // once: two hosts would compose it twice
        hosted = false
        waitForIdle()
        assertEquals(emptyList(), answers)
        onNodeWithText("one").assertExists()
        click("confirm")
        assertEquals(listOf("one=true"), answers)
    }

    @Test
    fun theStandaloneConfirmUsesTheSharedOverlaysAndTheHostTakesNoRoom() = runComposeUiTest {
        page(overlays)
        onNodeWithTag("after", useUnmergedTree = true).assertTopPositionInRootIsEqualTo(30.dp)
        scope!!.launch { answers += "shared=" + confirm(ConfirmOptions("Sure?")) }
        waitForIdle()
        onNodeWithTag("after", useUnmergedTree = true).assertTopPositionInRootIsEqualTo(30.dp)
        click("confirm")
        assertEquals(listOf("shared=true"), answers)
    }

    @Test
    fun whatIsMountedShowsUntilItUnmounts() = runComposeUiTest {
        var closed = 0
        val show: @Composable (() -> Unit) -> Unit = { unmount ->
            Dialog(defaultOpen = true, onOpenChangeComplete = {
                if (!it) {
                    closed++
                    unmount()
                }
            }) {
                DialogContent(Modifier.testTag("mounted")) { DialogClose(Modifier.testTag("close")) { BasicText("Close") } }
            }
        }
        val early = asked.mount(show)
        page()
        assertTrue(exists("mounted"), "mounted before the host was there")
        click("close")
        assertFalse(exists("mounted"))
        assertEquals(1, closed)
        assertFalse(asked.unmount(early), "already gone")
        val later = asked.mount(show)
        assertNotEquals(early, later)
        waitForIdle()
        assertTrue(exists("mounted"))
        assertTrue(asked.unmount(later))
        waitForIdle()
        assertFalse(exists("mounted"))
    }
}
