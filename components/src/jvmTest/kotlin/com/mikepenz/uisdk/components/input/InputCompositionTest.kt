package com.mikepenz.uisdk.components.input

import androidx.compose.foundation.layout.size
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.focus
import com.mikepenz.uisdk.components.controlsupport.slot
import com.mikepenz.uisdk.core.token.SubmitShortcut
import kotlinx.coroutines.awaitCancellation
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class InputCompositionTest {
    @Test
    fun enterWhileAnInputMethodComposesDoesNotSubmit() = runComposeUiTest {
        var submits = 0
        var request: PlatformTextInputMethodRequest? = null
        setContent {
            InterceptPlatformTextInput({ r, _ ->
                request = r
                awaitCancellation()
            }) {
                Input(multiline = true, modifier = Modifier.size(200.dp, 60.dp), submitShortcut = SubmitShortcut.Enter, onSubmit = { submits++ })
            }
        }
        slot("input").focus()
        waitForIdle()
        runOnIdle { request!!.editText { setComposingText("ni", 1) } }
        slot("input").performKeyInput { pressKey(Key.Enter) }
        assertEquals(0, submits)
        runOnIdle { request!!.editText { finishComposingText() } }
        slot("input").performKeyInput { pressKey(Key.Enter) }
        assertEquals(1, submits)
    }
}
