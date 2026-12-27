package com.mikepenz.uisdk.compose

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test

/**
 * A Compose runtime bug (1.9.0 through 1.14.0-alpha03, `GapComposer.insertIfMissing`; not seen with the link buffer
 * composer), with no library code. A scope inside a skipped caller is invalidated by a write made during composition. If a
 * later write in the same pass changes what one of its derived states reads, but not the derived value, the scope is
 * skipped and the first write is lost. One state that the scope reads both directly and through the derived state is
 * enough for it.
 *
 * It is why no scope here reads a `derivedStateOf` whose sources are written while composing. When the first test fails,
 * the runtime is fixed.
 */
@OptIn(ExperimentalTestApi::class)
class DerivedStateInvalidationTest {
    @Test
    fun writesDuringCompositionLoseTheFirstOne() = runComposeUiTest {
        var value by mutableStateOf("a")
        setContent {
            val shown = rememberUpdatedState(value) // written while composing, first
            val source = rememberUpdatedState(value) // then the derived state's source
            Skipped(shown, source)
        }
        onNodeWithText("a1").assertExists()
        value = "b"
        waitForIdle()
        onNodeWithText("a1").assertExists() // should be "b1"
    }

    @Test
    fun writesOutsideCompositionAreBothSeen() = runComposeUiTest {
        val shown = mutableStateOf("a")
        val source = mutableStateOf("a")
        setContent { Reader(shown, source) }
        shown.value = "b"
        source.value = "b"
        waitForIdle()
        onNodeWithText("b1").assertExists()
    }

    /** Skipped on recomposition, so the runtime decides by itself whether the invalidated reader inside runs. */
    @Composable
    private fun Skipped(shown: State<String>, source: State<String>) {
        Reader(shown, source)
    }

    @Composable
    private fun Reader(shown: State<String>, source: State<String>) {
        val length by remember { derivedStateOf { source.value.length } }
        BasicText(shown.value + length)
    }
}
