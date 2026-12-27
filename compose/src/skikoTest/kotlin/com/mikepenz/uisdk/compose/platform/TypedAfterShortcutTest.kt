package com.mikepenz.uisdk.compose.platform

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.keys.optionComposes
import com.mikepenz.uisdk.compose.testKeyDown
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A desktop types a character with an event of its own after the key-down: when a shortcut took an Option press, what
 * Option composed is its too.
 */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
class TypedAfterShortcutTest {
    private var fired = 0
    private var typed = 0

    private val field = Modifier.testTag("field").size(20.dp)
        .onPreviewKeyEvent {
            if (it.type == KeyEventType.Unknown) typed++
            false
        }

    private fun run(content: @androidx.compose.runtime.Composable () -> Unit) = runComposeUiTest {
        val before = optionComposes
        optionComposes = true
        try {
            setContent { content() }
            onNodeWithTag("field").requestFocus()
            val typedEvent = KeyEvent(key = Key.Unknown, type = KeyEventType.Unknown, codePoint = 'å'.code, isAltPressed = true)
            onNodeWithTag("field").performKeyPress(testKeyDown(Key.A, codePoint = 'å'.code, shift = false, ctrl = false, alt = true, meta = false))
            onNodeWithTag("field").performKeyPress(typedEvent)
            waitForIdle()
            assertEquals(1, fired)
            assertEquals(0, typed, "the composed character reached the field")
        } finally {
            optionComposes = before
        }
    }

    @Test
    fun aHostShortcutTakesTheComposedCharacterWithIt() = run {
        ShortcutHost {
            rememberShortcut("alt+a") { fired++ }
            Box(field.shortcutInput().focusable())
        }
    }

    @Test
    fun anElementShortcutTakesTheComposedCharacterWithIt() = run {
        Box(Modifier.shortcut("alt+a") { fired++ }) { Box(field.focusable()) }
    }
}
