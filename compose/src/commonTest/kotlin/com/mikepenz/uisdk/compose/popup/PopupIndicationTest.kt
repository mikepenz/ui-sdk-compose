package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.core.popup.dialogPreset
import com.mikepenz.uisdk.core.popup.popoverPreset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A legacy [Indication] (like the old Compose Unstyled `NoIndication`): it only has the deprecated
 * `rememberUpdatedInstance`, which `clickable` calls and which throws here.
 */
private object LegacyIndication : Indication

/** A modern indication whose node cannot be created: anything that reaches for `LocalIndication` fails. */
private object ThrowingNodeIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = error("the SDK must not use LocalIndication")

    override fun hashCode(): Int = -1

    override fun equals(other: Any?): Boolean = other === this
}

@OptIn(ExperimentalTestApi::class)
class PopupIndicationTest {
    @Test
    fun popupTriggerOpensAndClosesUnderALegacyIndication() = runComposeUiTest {
        val log = ChangeLog()
        setContent { CompositionLocalProvider(LocalIndication provides LegacyIndication) { PopupScene(popoverPreset, log) } }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(onNodeWithTag("content").isDisplayedSafe())
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertEquals(listOf("true:trigger-press", "false:trigger-press"), log.entries)
    }

    @Test
    fun dialogTriggerAndContentWorkUnderALegacyIndication() = runComposeUiTest {
        val log = ChangeLog()
        setContent { CompositionLocalProvider(LocalIndication provides LegacyIndication) { PopupScene(dialogPreset, log) } }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(onNodeWithTag("content").isDisplayedSafe())
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    @Test
    fun popupTriggerWorksUnderAnIndicationWhoseNodeThrows() = runComposeUiTest {
        val log = ChangeLog()
        setContent { CompositionLocalProvider(LocalIndication provides ThrowingNodeIndication) { PopupScene(popoverPreset, log) } }
        onNodeWithTag("trigger").performMouseInput { click() }
        waitForIdle()
        assertTrue(onNodeWithTag("content").isDisplayedSafe())
        assertEquals(listOf("true:trigger-press"), log.entries)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.isDisplayedSafe(): Boolean =
        runCatching { assertExists() }.isSuccess
}
