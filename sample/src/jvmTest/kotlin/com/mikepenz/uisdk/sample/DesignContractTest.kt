package com.mikepenz.uisdk.sample

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.center
import androidx.compose.ui.test.click
import androidx.compose.ui.test.moveTo
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.sample.design.DarkColors
import com.mikepenz.uisdk.sample.design.DsColors
import com.mikepenz.uisdk.sample.design.InteractionSpec
import com.mikepenz.uisdk.sample.design.LightColors
import com.mikepenz.uisdk.sample.design.colorFor
import com.mikepenz.uisdk.sample.design.toArgbLong
import com.mikepenz.uisdk.sample.design.visualState
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The design system's contract with the SDK: it styles purely from the part states, and its tokens are sound. */
@OptIn(ExperimentalTestApi::class)
class DesignContractTest {
    private val spec = InteractionSpec(
        base = Color(0xFF111111),
        hover = Color(0x22FFFFFF),
        pressed = Color(0x55000000),
        selected = Color(0xFF334455),
        focusRing = Color.Blue,
    )

    @Test
    fun interactionSpecResolvesStatesWithTheDocumentedPrecedence() {
        assertEquals("rest", visualState(InteractionState()))
        assertEquals("hovered", visualState(InteractionState(hovered = true)))
        assertEquals("pressed", visualState(InteractionState(hovered = true, pressed = true)))
        assertEquals("selected", visualState(InteractionState(selected = true)))
        assertEquals("hovered", visualState(InteractionState(selected = true, hovered = true)))
        assertEquals("disabled", visualState(InteractionState(disabled = true, hovered = true, pressed = true, selected = true)))
        assertEquals(spec.base, spec.colorFor(InteractionState()))
        assertEquals(spec.selected, spec.colorFor(InteractionState(selected = true)))
        assertNotEquals(spec.base, spec.colorFor(InteractionState(hovered = true)))
        assertNotEquals(spec.colorFor(InteractionState(hovered = true)), spec.colorFor(InteractionState(pressed = true)))
    }

    @Test
    fun aButtonIsStyledFromTheSdkInteractionStateOnly() = runComposeUiTest {
        launch()
        fun vs() = slots("dialog-trigger").first().allVs().first()
        fun paint() = slots("dialog-trigger").first().allPaints().first()
        assertEquals("rest", vs())
        val rest = paint()
        assertEquals(LightColors.accent.toArgbLong(), rest)
        slotAt("dialog-trigger", 0).performMouseInput { moveTo(center) }
        waitForIdle()
        assertEquals("hovered", vs())
        val hovered = paint()
        assertNotEquals(rest, hovered)
        slotAt("dialog-trigger", 0).performMouseInput { press() }
        waitForIdle()
        assertEquals("pressed", vs())
        val pressed = paint()
        assertTrue(pressed != rest && pressed != hovered)
        slotAt("dialog-trigger", 0).performMouseInput { moveTo(Offset(-400f, -400f)) }
        slotAt("dialog-trigger", 0).performMouseInput { release() }
        waitForIdle()
    }

    @Test
    fun theFocusRingShowsForKeyboardFocusOnlyAndSelectedAndDisabledAreStyled() = runComposeUiTest {
        launch()
        // Disabled: the Undo toolbar button has nothing to undo yet.
        assertEquals("disabled", slots("toolbar-button")[0].allVs().first())
        // Keyboard focus on the selected tab: Tab away and Shift+Tab back.
        slotAt("tabs-tab", 0).requestFocus()
        waitForIdle()
        press(Key.Tab)
        press(Key.Tab, shift = true)
        assertEquals("tabs-tab", focusedNode()?.slotName())
        assertEquals("selected+ring", slots("tabs-tab")[0].allVs().first(), "keyboard focus draws the ring on the selected tab")
        assertEquals("rest", slots("tabs-tab")[1].allVs().first())
        // A mouse click focuses without a ring.
        slotAt("tabs-tab", 1).performMouseInput { click() }
        waitForIdle()
        assertEquals("hovered", slots("tabs-tab")[1].allVs().first(), "mouse focus: no ring (the pointer still hovers it)")
        slotAt("tabs-tab", 1).performMouseInput { moveTo(Offset(-400f, -400f)) }
        waitForIdle()
        assertEquals("selected", slots("tabs-tab")[1].allVs().first(), "selected style, still no ring")
        assertEquals("rest", slots("tabs-tab")[0].allVs().first())
    }

    @Test
    fun darkAndLightTokensDifferEverywhereAndMeetContrast() {
        fun lum(c: Color): Double {
            fun ch(v: Float): Double = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
            return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
        }
        fun contrast(a: Color, b: Color): Double {
            val (hi, lo) = lum(a).coerceAtLeast(lum(b)) to lum(a).coerceAtMost(lum(b))
            return (hi + 0.05) / (lo + 0.05)
        }
        fun check(name: String, c: DsColors) {
            assertTrue(contrast(c.text, c.background) >= 7.0, "$name text/background")
            assertTrue(contrast(c.text, c.surface) >= 7.0, "$name text/surface")
            assertTrue(contrast(c.textMuted, c.surface) >= 4.5, "$name muted/surface")
            assertTrue(contrast(c.onAccent, c.accent) >= 4.5, "$name onAccent/accent")
            assertTrue(contrast(c.onDanger, c.danger) >= 4.5, "$name onDanger/danger")
            assertTrue(contrast(c.focusRing, c.background) >= 3.0, "$name focus ring/background")
            assertTrue(contrast(c.accent, c.surface) >= 3.0, "$name accent/surface")
        }
        check("light", LightColors)
        check("dark", DarkColors)
        assertNotEquals(LightColors.background, DarkColors.background)
        assertNotEquals(LightColors.text, DarkColors.text)
        assertNotEquals(LightColors.accent, DarkColors.accent)
    }
}
