package com.mikepenz.uisdk.core.color

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal fun near(expected: Double, actual: Double?, eps: Double = 1e-3, message: String = "") {
    assertNotNull(actual, "expected $expected got null $message")
    assertTrue(kotlin.math.abs(expected - actual) <= eps, "expected $expected but was $actual $message")
}

internal fun assertColor(expected: List<Double?>, actual: Color, eps: Double = 1e-3) {
    for (i in 0..2) {
        val e = expected[i]
        val a = actual.coords[i]
        if (e == null) assertNull(a, "channel $i should be missing") else near(e, a, eps, "channel $i of $actual")
    }
}

class ColorConvertTest {
    private val red = Color.rgb(255, 0, 0)

    @Test fun sameSpaceReturnsSameObject() {
        assertSame(red, convertColor(red, ColorSpace.Srgb))
    }

    @Test fun redInEverySpace() {
        assertColor(listOf(0.0, 100.0, 50.0), convertColor(red, ColorSpace.Hsl), 1e-6)
        assertColor(listOf(0.0, 100.0, 100.0), convertColor(red, ColorSpace.Hsv), 1e-6)
        assertColor(listOf(0.0, 0.0, 0.0), convertColor(red, ColorSpace.Hwb), 1e-6)
        assertColor(listOf(0.627955, 0.224863, 0.125846), convertColor(red, ColorSpace.Oklab), 2e-4)
        assertColor(listOf(0.627955, 0.257683, 29.2339), convertColor(red, ColorSpace.Oklch), 2e-3)
        assertColor(listOf(54.2917, 80.8125, 69.8851), convertColor(red, ColorSpace.Lab), 2e-2)
        assertColor(listOf(0.9175, 0.2003, 0.1386), convertColor(red, ColorSpace.DisplayP3), 2e-3)
        assertColor(listOf(1.0, 0.0, 0.0), convertColor(red, ColorSpace.SrgbLinear), 1e-9)
        assertColor(listOf(0.4124, 0.2126, 0.0193), convertColor(red, ColorSpace.XyzD65), 1e-4)
        assertColor(listOf(0.4361, 0.2225, 0.0139), convertColor(red, ColorSpace.XyzD50), 1e-3)
    }

    @Test fun whiteAndBlack() {
        val white = Color.rgb(255, 255, 255)
        assertColor(listOf(1.0, 0.0, 0.0), convertColor(white, ColorSpace.Oklab), 1e-4)
        assertColor(listOf(100.0, 0.0, 0.0), convertColor(white, ColorSpace.Lab), 1e-2)
        assertColor(listOf(null, 0.0, 100.0), convertColor(white, ColorSpace.Hsl), 1e-6)
        assertColor(listOf(0.0, 0.0, 0.0), convertColor(Color.rgb(0, 0, 0), ColorSpace.Oklab), 1e-9)
    }

    @Test fun greyHasMissingHue() {
        val grey = Color.rgb(128, 128, 128)
        assertNull(convertColor(grey, ColorSpace.Hsl).coords[0])
        assertNull(convertColor(grey, ColorSpace.Hsv).coords[0])
        assertNull(convertColor(grey, ColorSpace.Oklch).coords[2])
        assertNull(convertColor(grey, ColorSpace.Lch).coords[2])
        assertNull(convertColor(grey, ColorSpace.Hwb).coords[0])
    }

    @Test fun missingChannelCountsAsZeroWhenConverting() {
        val c = Color(ColorSpace.Hsl, listOf(null, 100.0, 50.0))
        assertColor(listOf(1.0, 0.0, 0.0), convertColor(c, ColorSpace.Srgb), 1e-9)
    }

    @Test fun roundTripsThroughEverySpace() {
        val samples = listOf(Color.rgb(12, 200, 99), Color.rgb(250, 128, 5), Color.rgb(3, 3, 250), Color.rgb(77, 77, 90))
        for (c in samples) {
            for (space in ColorSpace.entries) {
                val there = convertColor(c, space)
                val back = convertColor(there, ColorSpace.Srgb)
                assertColor(listOf(c[0], c[1], c[2]), back, 2e-4)
            }
        }
    }

    @Test fun alphaIsKept() {
        val c = Color.rgb(10, 20, 30, 0.4)
        for (space in ColorSpace.entries) assertEquals(0.4, convertColor(c, space).alpha)
    }

    @Test fun hueBasedConversions() {
        assertColor(listOf(120.0, 100.0, 25.098), convertColor(Color.rgb(0, 128, 0), ColorSpace.Hsl), 1e-2)
        assertColor(listOf(0.0, 128 / 255.0, 0.0), convertColor(Color.hsl(120.0, 100.0, 25.098), ColorSpace.Srgb), 1e-3)
        assertColor(listOf(240.0, 100.0, 100.0), convertColor(Color.rgb(0, 0, 255), ColorSpace.Hsv), 1e-6)
        assertColor(listOf(1.0, 1.0, 0.0), convertColor(Color.hsv(60.0, 100.0, 100.0), ColorSpace.Srgb), 1e-9)
        val hwb = Color(ColorSpace.Hwb, listOf(0.0, 20.0, 20.0))
        assertColor(listOf(0.8, 0.2, 0.2), convertColor(hwb, ColorSpace.Srgb), 1e-9)
        val gray = Color(ColorSpace.Hwb, listOf(0.0, 60.0, 60.0))
        assertColor(listOf(0.5, 0.5, 0.5), convertColor(gray, ColorSpace.Srgb), 1e-9)
    }

    @Test fun hueIsNormalized() {
        val c = convertColor(Color.hsl(-120.0, 100.0, 50.0), ColorSpace.Srgb)
        assertColor(listOf(0.0, 0.0, 1.0), c, 1e-9)
        val back = convertColor(Color.rgb(0, 0, 255), ColorSpace.Hsl)
        near(240.0, back.coords[0], 1e-6)
    }

    @Test fun polarRectangularPairs() {
        val oklch = Color.oklch(0.7, 0.1, 200.0)
        val oklab = convertColor(oklch, ColorSpace.Oklab)
        val back = convertColor(oklab, ColorSpace.Oklch)
        assertColor(listOf(0.7, 0.1, 200.0), back, 1e-9)
    }

    @Test fun oklchLightnessKeepsHue() {
        val a = convertColor(Color.oklch(0.4, 0.1, 250.0), ColorSpace.Srgb)
        val b = convertColor(Color.oklch(0.8, 0.1, 250.0), ColorSpace.Srgb)
        near(250.0, convertColor(a, ColorSpace.Oklch).coords[2], 1e-3)
        near(250.0, convertColor(b, ColorSpace.Oklch).coords[2], 1e-3)
    }

    @Test fun p3IsWiderThanSrgb() {
        val p3Red = Color(ColorSpace.DisplayP3, listOf(1.0, 0.0, 0.0))
        assertFalse(isInGamut(p3Red, Gamut.Srgb))
        assertTrue(isInGamut(p3Red, Gamut.P3))
        assertTrue(isInGamut(red, Gamut.Srgb))
        assertTrue(isInGamut(red, Gamut.P3))
    }
}
