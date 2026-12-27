package com.mikepenz.uisdk.core.color

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ColorOpsTest {
    private val white = Color.rgb(255, 255, 255)
    private val black = Color.rgb(0, 0, 0)

    @Test fun contrastExtremesAndSymmetry() {
        near(21.0, contrastRatio(black, white), 1e-9)
        near(21.0, contrastRatio(white, black), 1e-9)
        near(1.0, contrastRatio(white, white), 1e-9)
        near(4.48, contrastRatio(Color.rgb(119, 119, 119), white), 0.01)
        near(8.59, contrastRatio(Color.rgb(0, 0, 255), white), 0.01)
        assertTrue(contrastRatio(parseColor("#767676")!!, white) >= 4.5)
        assertTrue(contrastRatio(parseColor("#777777")!!, white) < 4.5)
    }

    @Test fun contrastIgnoresAlphaAndSpace() {
        near(contrastRatio(black, white), contrastRatio(black.copy(alpha = 0.1), white), 1e-12)
        near(21.0, contrastRatio(Color.oklab(0.0, 0.0, 0.0), Color.oklab(1.0, 0.0, 0.0)), 1e-3)
    }

    @Test fun compositeOverBlends() {
        val c = compositeOver(Color.rgb(255, 0, 0, 0.5), white)
        assertColor(listOf(1.0, 0.5, 0.5), c, 1e-9)
        assertEquals(1.0, c.alpha)
    }

    @Test fun distance() {
        near(0.0, colorDistance(Color.rgb(255, 0, 0), Color.rgb(255, 0, 0)), 1e-12)
        assertTrue(colorDistance(parseColor("red")!!, parseColor("#fe0000")!!) < 0.005)
        near(1.0, colorDistance(black, white), 1e-3)
        assertTrue(isSimilarColor(parseColor("red")!!, parseColor("#fe0000")!!))
        assertFalse(isSimilarColor(parseColor("red")!!, parseColor("blue")!!))
    }

    @Test fun gamutChecks() {
        assertTrue(isInGamut(Color.rgb(1, 2, 3)))
        assertFalse(isInGamut(Color.oklch(0.7, 0.4, 150.0)))
        assertFalse(isInGamut(Color.srgb(1.2, 0.0, 0.0)))
        assertTrue(isInGamut(Color.oklch(0.7, 0.4, 150.0).let { toGamut(it) }))
    }

    @Test fun toGamutKeepsLightnessAndHue() {
        val wild = Color.oklch(0.7, 0.4, 150.0)
        val fit = toGamut(wild)
        assertEquals(ColorSpace.Oklch, fit.space)
        assertTrue(isInGamut(fit))
        val lch = convertColor(fit, ColorSpace.Oklch)
        near(0.7, lch.coords[0], 0.03)
        near(150.0, lch.coords[2], 5.0)
        assertTrue(lch[1] < 0.4)
        assertTrue(lch[1] > 0.1)
    }

    @Test fun toGamutLeavesFittingColorsUntouched() {
        val c = Color.rgb(10, 200, 30)
        assertSame(c, toGamut(c))
    }

    @Test fun toGamutHandlesWhiteAndBlackLightness() {
        val bright = toGamut(Color.oklch(1.2, 0.3, 40.0))
        assertColor(listOf(1.0, 1.0, 1.0), convertColor(bright, ColorSpace.Srgb), 1e-6)
        val dark = toGamut(Color.oklch(-0.2, 0.3, 40.0))
        assertColor(listOf(0.0, 0.0, 0.0), convertColor(dark, ColorSpace.Srgb), 1e-6)
    }

    @Test fun toGamutP3() {
        val p3Red = Color(ColorSpace.DisplayP3, listOf(1.0, 0.0, 0.0))
        assertSame(p3Red, toGamut(p3Red, Gamut.P3))
        val fit = toGamut(p3Red, Gamut.Srgb)
        assertEquals(ColorSpace.DisplayP3, fit.space)
        assertTrue(isInGamut(fit, Gamut.Srgb))
        assertTrue(isInGamut(toGamut(Color.oklch(0.7, 0.45, 150.0), Gamut.P3), Gamut.P3))
    }

    @Test fun toGamutKeepsAlpha() {
        assertEquals(0.3, toGamut(Color.oklch(0.7, 0.4, 150.0, 0.3)).alpha)
    }

    @Test fun mixDefaultsToOklabMidpoint() {
        val m = mixColor(black, white, 0.5)
        assertEquals(ColorSpace.Oklab, m.space)
        near(0.5, m[0], 1e-6)
        assertColor(listOf(0.5, 0.0, 0.0), m, 1e-4)
        val start = mixColor(Color.rgb(255, 0, 0), Color.rgb(0, 0, 255), 0.0)
        assertTrue(colorDistance(start, Color.rgb(255, 0, 0)) < 1e-6)
        val end = mixColor(Color.rgb(255, 0, 0), Color.rgb(0, 0, 255), 1.0)
        assertTrue(colorDistance(end, Color.rgb(0, 0, 255)) < 1e-6)
    }

    @Test fun mixInSrgbGoesDarker() {
        val m = mixColor(Color.rgb(255, 0, 0), Color.rgb(0, 255, 0), 0.5, MixOptions(ColorSpace.Srgb))
        assertEquals(ColorSpace.Srgb, m.space)
        assertColor(listOf(0.5, 0.5, 0.0), m, 1e-9)
        val vivid = mixColor(Color.rgb(255, 0, 0), Color.rgb(0, 255, 0), 0.5, MixOptions(ColorSpace.Oklch))
        assertTrue(vivid.let { convertColor(it, ColorSpace.Oklab)[0] } > convertColor(m, ColorSpace.Oklab)[0])
    }

    @Test fun mixAmountIsClamped() {
        val m = mixColor(black, white, 7.0, MixOptions(ColorSpace.Srgb))
        assertColor(listOf(1.0, 1.0, 1.0), m, 1e-9)
    }

    @Test fun mixHueInterpolation() {
        val a = Color.oklch(0.6, 0.2, 30.0)
        val b = Color.oklch(0.6, 0.2, 300.0)
        near(345.0, mixColor(a, b, 0.5, MixOptions(ColorSpace.Oklch, HueInterpolation.Shorter)).coords[2], 1e-9)
        near(165.0, mixColor(a, b, 0.5, MixOptions(ColorSpace.Oklch, HueInterpolation.Longer)).coords[2], 1e-9)
        near(165.0, mixColor(a, b, 0.5, MixOptions(ColorSpace.Oklch, HueInterpolation.Increasing)).coords[2], 1e-9)
        near(345.0, mixColor(a, b, 0.5, MixOptions(ColorSpace.Oklch, HueInterpolation.Decreasing)).coords[2], 1e-9)
    }

    @Test fun mixWeightsByAlpha() {
        val m = mixColor(Color.srgb(1.0, 0.0, 0.0, 1.0), Color.srgb(0.0, 0.0, 1.0, 0.0), 0.5, MixOptions(ColorSpace.Srgb))
        assertColor(listOf(1.0, 0.0, 0.0), m, 1e-9)
        assertEquals(0.5, m.alpha)
    }

    @Test fun mixUsesPresentChannelWhenOtherIsMissing() {
        val a = Color.oklch(0.5, 0.2, null)
        val b = Color.oklch(0.9, 0.2, 100.0)
        near(100.0, mixColor(a, b, 0.5, MixOptions(ColorSpace.Oklch)).coords[2], 1e-9)
        val both = mixColor(Color.oklch(0.5, 0.0, null), Color.oklch(0.5, 0.0, null), 0.5, MixOptions(ColorSpace.Oklch))
        assertEquals(null, both.coords[2])
    }
}
