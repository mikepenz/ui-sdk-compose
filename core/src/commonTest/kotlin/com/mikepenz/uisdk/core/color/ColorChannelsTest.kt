package com.mikepenz.uisdk.core.color

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.number.BoundEnd
import com.mikepenz.uisdk.core.number.StepKey
import com.mikepenz.uisdk.core.number.StepKeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ColorChannelsTest {
    private val hsvChannels = ColorChannel.of(ColorSpace.Hsv)
    private val hue = hsvChannels[0]
    private val sat = hsvChannels[1]
    private val value = hsvChannels[2]

    @Test fun channelDescriptions() {
        assertEquals(listOf("hue", "saturation", "brightness"), hsvChannels.map { it.id })
        assertTrue(hue.isHue)
        assertFalse(sat.isHue)
        assertTrue(ColorChannel.Alpha.isAlpha)
        assertTrue(ColorChannel.of(ColorSpace.Oklch)[2].isHue)
        assertEquals(listOf("red", "green", "blue"), ColorChannel.of(ColorSpace.Srgb).map { it.id })
        assertEquals(3, ColorChannel.of(ColorSpace.Lab).size)
    }

    @Test fun channelValuesConvertSpaces() {
        val red = Color.rgb(255, 0, 0)
        near(0.0, channelValue(red, hue))
        near(100.0, channelValue(red, sat))
        near(100.0, channelValue(red, value))
        near(0.5, channelValue(red.copy(alpha = 0.5), ColorChannel.Alpha))
        near(0.6280, channelValue(red, ColorChannel.of(ColorSpace.Oklch)[0]), 1e-3)
    }

    @Test fun withChannelClampsAndConverts() {
        val c = withChannel(Color.rgb(255, 0, 0), sat, 150.0)
        assertEquals(ColorSpace.Hsv, c.space)
        near(100.0, c[1])
        near(0.0, withChannel(c, sat, -5.0)[1])
        assertEquals(0.25, withChannel(c, ColorChannel.Alpha, 0.25).alpha)
        near(0.0, withChannel(c, sat, Double.NaN)[1])
    }

    @Test fun fractionMapping() {
        val c = Color.hsv(180.0, 50.0, 25.0)
        near(0.5, channelFraction(c, hue))
        near(0.5, channelFraction(c, sat))
        near(0.25, channelFraction(c, value))
        near(270.0, colorAtChannelFraction(c, hue, 0.75)[0])
        near(0.0, colorAtChannelFraction(c, hue, -3.0)[0])
        near(360.0, colorAtChannelFraction(c, hue, 9.0)[0])
    }

    @Test fun areaMapping() {
        val c = Color.hsv(120.0, 0.0, 0.0)
        val picked = colorAtArea(c, sat, value, 0.25, 0.1)
        near(25.0, picked[1])
        near(90.0, picked[2])
        val (fx, fy) = areaPosition(picked, sat, value)
        near(0.25, fx)
        near(0.1, fy)
        near(1.0, areaPosition(Color.hsv(0.0, 0.0, 0.0), sat, value).second)
        near(0.0, areaPosition(Color.hsv(0.0, 0.0, 100.0), sat, value).second)
    }

    // ---- picker state ----

    private class Log {
        val changes = mutableListOf<Pair<Color, ColorPickerReason>>()
        val commits = mutableListOf<Color>()
        var cancel = false
    }

    private fun picker(
        initial: Color = Color.hsv(200.0, 50.0, 50.0),
        space: ColorSpace = ColorSpace.Hsv,
        log: Log = Log(),
        gamut: Gamut? = Gamut.Srgb,
        disabled: Boolean = false,
        readOnly: Boolean = false,
    ) = ColorPickerMachine(
        initial, space, gamut, disabled, readOnly,
        onValueChange = { c, d: ChangeDetails<ColorPickerReason> ->
            log.changes += c to d.reason
            if (log.cancel) d.cancel()
        },
        onValueCommit = { c, _ -> log.commits += c },
    )

    @Test fun initialColorIsConvertedToWorkingSpace() {
        val p = picker(Color.rgb(255, 0, 0))
        assertEquals(ColorSpace.Hsv, p.color.space)
        assertColor(listOf(0.0, 100.0, 100.0), p.color, 1e-6)
        assertEquals("hsl(0 100% 50%)", p.valueText())
        assertEquals("#ff0000", p.valueText(ColorFormat.Hex))
    }

    @Test fun areaPressAndDragReasons() {
        val log = Log()
        val p = picker(log = log)
        assertTrue(p.pressArea(sat, value, 0.8, 0.2))
        assertTrue(p.dragging)
        assertColor(listOf(200.0, 80.0, 80.0), p.color, 1e-9)
        assertTrue(p.pressArea(sat, value, 0.5, 0.5, drag = true))
        p.endDrag()
        assertFalse(p.dragging)
        assertEquals(listOf(ColorPickerReason.TrackPress, ColorPickerReason.Drag), log.changes.map { it.second })
        assertEquals(1, log.commits.size)
    }

    @Test fun sliderPress() {
        val p = picker()
        p.pressSlider(hue, 0.5)
        near(180.0, p.color[0])
        p.pressSlider(ColorChannel.Alpha, 0.4, drag = true)
        near(0.4, p.color.alpha)
    }

    @Test fun huePersistsWhenSaturationDropsToZero() {
        val p = picker(Color.hsv(200.0, 50.0, 50.0))
        p.pressArea(sat, value, 0.0, 0.5)
        near(200.0, p.color[0])
        p.pressArea(sat, value, 0.7, 0.5, drag = true)
        near(200.0, p.color[0])
        near(70.0, p.color[1])
    }

    @Test fun greyTextKeepsLastHue() {
        val p = picker(Color.hsv(200.0, 50.0, 50.0))
        assertTrue(p.commitText("#808080"))
        near(200.0, p.color[0], 1e-9, "hue memory")
        assertTrue(p.commitText("hsl(10 100% 50%)"))
        near(10.0, p.color[0], 1e-6)
    }

    @Test fun keyboardOnSlider() {
        val log = Log()
        val p = picker(Color.hsv(100.0, 50.0, 50.0), log = log)
        assertTrue(p.onSliderKey(hue, StepKeyEvent(StepKey.ArrowRight)))
        near(101.0, p.color[0])
        assertTrue(p.onSliderKey(hue, StepKeyEvent(StepKey.ArrowDown)))
        near(100.0, p.color[0])
        assertTrue(p.onSliderKey(hue, StepKeyEvent(StepKey.ArrowUp, shift = true)))
        near(110.0, p.color[0])
        assertTrue(p.onSliderKey(hue, StepKeyEvent(StepKey.PageUp)))
        near(146.0, p.color[0])
        assertTrue(p.onSliderKey(hue, StepKeyEvent(StepKey.PageDown)))
        near(110.0, p.color[0])
        assertTrue(p.onSliderKey(hue, StepKeyEvent(StepKey.Home)))
        near(0.0, p.color[0])
        assertTrue(p.onSliderKey(hue, StepKeyEvent(StepKey.End)))
        near(360.0, p.color[0])
        assertEquals(ColorPickerReason.StepKey, log.changes.last().second)
        assertEquals(7, log.commits.size)
    }

    @Test fun keyboardOnArea() {
        val p = picker(Color.hsv(100.0, 50.0, 50.0))
        p.onAreaKey(sat, value, StepKeyEvent(StepKey.ArrowRight))
        near(51.0, p.color[1])
        p.onAreaKey(sat, value, StepKeyEvent(StepKey.ArrowUp))
        near(51.0, p.color[2])
        p.onAreaKey(sat, value, StepKeyEvent(StepKey.ArrowDown, shift = true))
        near(41.0, p.color[2])
        p.onAreaKey(sat, value, StepKeyEvent(StepKey.ArrowLeft))
        near(50.0, p.color[1])
        p.onAreaKey(sat, value, StepKeyEvent(StepKey.End))
        near(100.0, p.color[2])
    }

    @Test fun keyboardUnrelatedKeyNotHandled() {
        val p = picker()
        assertFalse(p.onSliderKey(hue, StepKeyEvent(StepKey.ArrowUp, composing = true)))
    }

    @Test fun commitTextRejectsGarbage() {
        val log = Log()
        val p = picker(log = log)
        val before = p.color
        assertFalse(p.commitText("not a color"))
        assertEquals(before, p.color)
        assertTrue(p.commitText("rebeccapurple"))
        assertEquals(ColorPickerReason.InputCommit, log.changes.last().second)
        assertEquals(1, log.commits.size)
        assertEquals("#663399", p.valueText(ColorFormat.Hex))
    }

    @Test fun swatchEyeDropperResetRestore() {
        val log = Log()
        val p = picker(log = log)
        p.selectSwatch(Color.rgb(1, 2, 3))
        p.pickWithEyeDropper(Color.rgb(4, 5, 6))
        p.reset(Color.rgb(7, 8, 9))
        p.restore(Color.rgb(10, 11, 12))
        p.setColor(Color.rgb(13, 14, 15))
        assertEquals(
            listOf(ColorPickerReason.ItemPress, ColorPickerReason.EyeDropperPick, ColorPickerReason.Reset, ColorPickerReason.Restore, ColorPickerReason.Imperative),
            log.changes.map { it.second },
        )
    }

    @Test fun cancelRefusesChange() {
        val log = Log().also { it.cancel = true }
        val p = picker(log = log)
        val before = p.color
        assertFalse(p.selectSwatch(Color.rgb(1, 2, 3)))
        assertEquals(before, p.color)
    }

    @Test fun disabledAndReadOnly() {
        for (p in listOf(picker(disabled = true), picker(readOnly = true))) {
            val before = p.color
            assertFalse(p.pressArea(sat, value, 0.1, 0.1))
            assertFalse(p.dragging)
            assertTrue(p.onSliderKey(hue, StepKeyEvent(StepKey.ArrowUp)), "key still consumed")
            assertFalse(p.commitText("red") && p.color != before)
            assertEquals(before, p.color)
        }
    }

    @Test fun outOfGamutFlag() {
        val p = picker(Color.oklch(0.7, 0.1, 150.0), ColorSpace.Oklch)
        assertFalse(p.outOfGamut)
        p.pressSlider(p.channels[1], 1.0)
        assertTrue(p.outOfGamut)
        assertTrue(isInGamut(p.value))
        p.endDrag()
        assertFalse(p.outOfGamut)
        assertFalse(picker(Color.oklch(0.7, 0.4, 150.0), ColorSpace.Oklch, gamut = null).outOfGamut)
        assertTrue(picker(Color.oklch(0.7, 0.4, 150.0), ColorSpace.Oklch, gamut = Gamut.Srgb).outOfGamut)
        assertTrue(p.valueText(ColorFormat.Hex).startsWith("#"))
    }

    @Test fun adjustAndBounds() {
        val p = picker(Color.hsv(100.0, 50.0, 50.0))
        assertTrue(p.adjust(sat, 3))
        near(53.0, p.color[1])
        assertTrue(p.adjust(sat, -5))
        near(48.0, p.color[1])
        assertTrue(p.toBound(sat, BoundEnd.Max))
        near(100.0, p.color[1])
        assertTrue(p.toBound(sat, BoundEnd.Min))
        near(0.0, p.color[1])
    }

    @Test fun syncColorDoesNotNotify() {
        val log = Log()
        val p = picker(log = log)
        p.syncColor(Color.rgb(0, 255, 0))
        assertTrue(log.changes.isEmpty())
        near(120.0, p.color[0], 1e-6)
    }

    @Test fun otherPickerSpaces() {
        val srgb = picker(Color.hsv(0.0, 100.0, 100.0), ColorSpace.Srgb)
        assertColor(listOf(1.0, 0.0, 0.0), srgb.color, 1e-9)
        srgb.onSliderKey(srgb.channels[1], StepKeyEvent(StepKey.ArrowUp))
        near(1.0 / 255.0, srgb.color[1], 1e-9)
        assertEquals("rgb(255 1 0)", srgb.valueText())
        val hsl = picker(Color.rgb(0, 0, 255), ColorSpace.Hsl)
        assertColor(listOf(240.0, 100.0, 50.0), hsl.color, 1e-6)
    }
}
