package com.mikepenz.uisdk.core.color

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ColorParseFormatTest {
    private fun rgb(text: String): List<Double?> = parseColor(text)!!.let { convertColor(it, ColorSpace.Srgb).coords.map { v -> v?.times(255.0) } }

    @Test fun hexVariants() {
        assertEquals(Color.rgb(255, 0, 0), parseColor("#f00"))
        assertEquals(Color.rgb(255, 0, 0), parseColor("#FF0000"))
        assertEquals(Color.rgb(255, 0, 0, 0.8), parseColor("#f00c"))
        assertEquals(Color.rgb(17, 34, 51, 128 / 255.0), parseColor("#11223380"))
        assertEquals(Color.rgb(255, 0, 0), parseHex("ff0000"))
        assertNull(parseColor("#ff"))
        assertNull(parseColor("#fffff"))
        assertNull(parseColor("#ggg"))
        assertNull(parseColor("#"))
    }

    @Test fun namedAndTransparent() {
        assertEquals(Color.rgb(255, 0, 0), parseColor("red"))
        assertEquals(Color.rgb(102, 51, 153), parseColor("RebeccaPurple"))
        assertEquals(Color.rgb(0, 128, 0), parseColor("green"))
        assertEquals(Color.Transparent, parseColor("transparent"))
        assertNull(parseColor("notacolor"))
        assertTrue(CssColorNames.size >= 147)
    }

    @Test fun rgbSyntaxes() {
        assertEquals(listOf(255.0, 0.0, 0.0), rgb("rgb(255 0 0)"))
        assertEquals(listOf(255.0, 0.0, 0.0), rgb("rgb(255, 0, 0)"))
        assertEquals(listOf(255.0, 0.0, 0.0), rgb("rgb(100% 0% 0%)"))
        assertEquals(listOf(255.0, 0.0, 0.0), rgb("rgb(300 -20 0)"))
        val a = parseColor("rgba(255, 0, 0, 0.5)")!!
        assertEquals(0.5, a.alpha)
        assertEquals(0.25, parseColor("rgb(0 0 0 / 25%)")!!.alpha)
        assertEquals(1.0, parseColor("rgb(0 0 0 / 5)")!!.alpha)
        assertNull(parseColor("rgb(1 2)"))
        assertNull(parseColor("rgb(1 2 x)"))
        assertNull(parseColor("rgb(1 2 3"))
    }

    @Test fun hslAndHwb() {
        assertEquals(ColorSpace.Hsl, parseColor("hsl(120 100% 50%)")!!.space)
        assertEquals(listOf<Double?>(120.0, 100.0, 50.0), parseColor("hsl(120deg, 100%, 50%)")!!.coords)
        assertEquals(listOf<Double?>(180.0, 50.0, 50.0), parseColor("hsl(0.5turn 50% 50%)")!!.coords)
        assertEquals(listOf<Double?>(90.0, 100.0, 100.0), parseColor("hsl(100grad 150% 100%)")!!.coords)
        near(180.0, parseColor("hsl(3.14159265rad 50% 50%)")!!.coords[0], 1e-4)
        assertEquals(listOf<Double?>(0.0, 20.0, 30.0), parseColor("hwb(360 20% 30%)")!!.coords)
        assertEquals(listOf<Double?>(null, 50.0, 50.0), parseColor("hsl(none 50% 50%)")!!.coords)
    }

    @Test fun labFamily() {
        val lab = parseColor("lab(50% 40 59.5)")!!
        assertEquals(ColorSpace.Lab, lab.space)
        assertEquals(listOf<Double?>(50.0, 40.0, 59.5), lab.coords)
        assertEquals(listOf<Double?>(50.0, 62.5, -125.0), parseColor("lab(50 50% -100%)")!!.coords)
        val lch = parseColor("lch(50% 100% 120deg / 0.5)")!!
        assertEquals(listOf<Double?>(50.0, 150.0, 120.0), lch.coords)
        assertEquals(0.5, lch.alpha)
        val ok = parseColor("oklch(70% 0.1 200)")!!
        assertEquals(listOf<Double?>(0.7, 0.1, 200.0), ok.coords.map { it?.let { v -> kotlin.math.round(v * 1e9) / 1e9 } })
        assertEquals(listOf<Double?>(0.5, 0.4, 0.0), parseColor("oklab(0.5 100% none)")!!.coords.let { listOf(it[0], it[1], 0.0) })
        assertEquals(1.0, parseColor("oklch(2 0 0)")!!.coords[0], "lightness clamps")
    }

    @Test fun colorFunction() {
        val p3 = parseColor("color(display-p3 1 0 0)")!!
        assertEquals(ColorSpace.DisplayP3, p3.space)
        assertEquals(listOf<Double?>(1.0, 0.0, 0.0), p3.coords)
        assertEquals(ColorSpace.SrgbLinear, parseColor("color(srgb-linear 0.5 0.5 0.5)")!!.space)
        assertEquals(ColorSpace.XyzD65, parseColor("color(xyz 0.1 0.2 0.3)")!!.space)
        assertEquals(ColorSpace.XyzD50, parseColor("color(xyz-d50 0.1 0.2 0.3 / 0.5)")!!.space)
        assertEquals(listOf<Double?>(0.5, 0.5, 1.0), parseColor("color(srgb 50% 0.5 1)")!!.coords)
        assertNull(parseColor("color(rec2020 1 0 0)"))
        assertNull(parseColor("color(srgb 1 0)"))
    }

    @Test fun garbage() {
        for (bad in listOf("", "  ", "rgb", "foo(1 2 3)", "rgb(1e2 0 0)", "rgb()", "hsl(1 2% 3% 4% 5%)")) assertNull(parseColor(bad), bad)
        assertNotNull(parseColor("  RGB( 1 2 3 )  "))
    }

    @Test fun formatHex() {
        assertEquals("#ff0000", formatColor(Color.rgb(255, 0, 0), ColorFormat.Hex))
        assertEquals("#ff000080", formatColor(Color.rgb(255, 0, 0, 0.5), ColorFormat.Hex))
        assertEquals("#0a141e", formatColor(Color.rgb(10, 20, 30), ColorFormat.Hex))
        assertEquals("#ff0000", formatColor(Color.hsl(0.0, 100.0, 50.0), ColorFormat.Hex))
        assertEquals("#ffffff", formatColor(Color.oklab(1.0, 0.0, 0.0), ColorFormat.Hex))
    }

    @Test fun formatFunctions() {
        val c = Color.rgb(255, 0, 0)
        assertEquals("rgb(255 0 0)", formatColor(c))
        assertEquals("rgb(255 0 0 / 0.5)", formatColor(Color.rgb(255, 0, 0, 0.5)))
        assertEquals("hsl(0 100% 50%)", formatColor(c, ColorFormat.Hsl))
        assertEquals("hsl(0 100% 100%)".replace("100% 100%", "100% 50%"), formatColor(Color.hsv(0.0, 100.0, 100.0), ColorFormat.Hsv))
        assertEquals("hwb(0 0% 0%)", formatColor(c, ColorFormat.Hwb))
        assertEquals("oklch(0.628 0.2577 29.23)", formatColor(c, ColorFormat.Oklch))
        assertEquals("color(display-p3 0.9175 0.2003 0.1386)", formatColor(c, ColorFormat.DisplayP3))
        assertEquals("color(srgb-linear 1 0 0)", formatColor(c, ColorFormat.SrgbLinear))
        assertEquals("lab(54.29 80.8 69.89)", formatColor(c, ColorFormat.Lab))
        assertEquals("oklab(0.628 0.2249 0.1258)", formatColor(c, ColorFormat.Oklab))
    }

    @Test fun formatPrecision() {
        val c = Color.oklch(0.62796, 0.25768, 29.2339)
        assertEquals("oklch(0.628 0.2577 29.23)", formatColor(c))
        assertEquals("oklch(0.6 0.3 29)", formatColor(c, precision = 2))
        assertEquals("rgb(127.5 0 0)", formatColor(Color.srgb(0.5, 0.0, 0.0)))
        assertEquals("rgb(127.5 0 0)", formatColor(Color.srgb(0.5, 0.0, 0.0), precision = 5))
        assertEquals("rgb(128 0 0)", formatColor(Color.srgb(0.5, 0.0, 0.0), precision = 3))
    }

    @Test fun missingChannelsWriteNone() {
        assertEquals("oklch(0.5 0 none)", formatColor(Color(ColorSpace.Oklch, listOf(0.5, 0.0, null))))
    }

    @Test fun srgbOnlyFormatsClipWiderColors() {
        val p3Red = Color(ColorSpace.DisplayP3, listOf(1.0, 0.0, 0.0))
        assertEquals("#ff0000", formatColor(p3Red, ColorFormat.Hex))
        assertEquals("rgb(255 0 0)", formatColor(p3Red, ColorFormat.Srgb))
        assertTrue(formatColor(p3Red, ColorFormat.Hsl).startsWith("hsl("))
        assertEquals("color(display-p3 1 0 0)", formatColor(p3Red))
    }

    @Test fun parseFormatRoundTrip() {
        for (text in listOf("#336699", "hsl(210 50% 40%)", "oklch(0.7 0.1 200)", "color(display-p3 0.2 0.4 0.6)", "lab(50 20 -30)", "rgb(10 20 30 / 0.5)")) {
            val c = parseColor(text)!!
            assertEquals(c.space, parseColor(formatColor(c))!!.space)
            val again = parseColor(formatColor(c))!!
            assertTrue(colorDistance(c, again) < 1e-3, text)
        }
    }
}
