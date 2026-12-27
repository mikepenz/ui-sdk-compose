package com.mikepenz.uisdk.core.color

private fun clamp01(v: Double): Double = v.coerceIn(0.0, 1.0)

private fun hexDigit(c: Char): Int? = when (c) {
    in '0'..'9' -> c - '0'
    in 'a'..'f' -> c - 'a' + 10
    in 'A'..'F' -> c - 'A' + 10
    else -> null
}

/** Parses `#rgb`, `#rgba`, `#rrggbb` or `#rrggbbaa` (the leading `#` is optional); `null` for anything else. */
public fun parseHex(text: String): Color? {
    val body = text.trim().removePrefix("#")
    if (body.length !in listOf(3, 4, 6, 8)) return null
    val digits = body.map { hexDigit(it) ?: return null }
    val bytes = if (body.length <= 4) digits.map { it * 17 } else digits.chunked(2).map { it[0] * 16 + it[1] }
    val alpha = if (bytes.size == 4) bytes[3] / 255.0 else 1.0
    return Color.rgb(bytes[0], bytes[1], bytes[2], alpha)
}

private class Arg(val number: Double, val unit: String, val none: Boolean = false) {
    val percent: Boolean get() = unit == "%"
}

private fun parseArg(text: String): Arg? {
    if (text.equals("none", ignoreCase = true)) return Arg(0.0, "", none = true)
    var end = text.length
    while (end > 0 && (text[end - 1].isLetter() || text[end - 1] == '%')) end--
    val numberText = text.substring(0, end)
    val unit = text.substring(end).lowercase()
    if (numberText.isEmpty() || numberText == "-" || numberText == "+") return null
    var dots = 0
    for ((i, c) in numberText.withIndex()) {
        when {
            c in '0'..'9' -> Unit
            c == '.' -> dots++
            (c == '-' || c == '+') && i == 0 -> Unit
            (c == 'e' || c == 'E') -> return null
            else -> return null
        }
    }
    if (dots > 1) return null
    val number = numberText.toDoubleOrNull() ?: return null
    if (unit !in listOf("", "%", "deg", "rad", "grad", "turn")) return null
    return Arg(number, unit)
}

private fun Arg.degrees(): Double? = when (unit) {
    "", "deg" -> number
    "rad" -> number * 180.0 / kotlin.math.PI
    "grad" -> number * 0.9
    "turn" -> number * 360.0
    else -> null
}

private class Args(val values: List<Arg>, val alpha: Arg?)

private fun splitArgs(inner: String): Args? {
    val slash = inner.indexOf('/')
    val main = if (slash >= 0) inner.substring(0, slash) else inner
    val alphaText = if (slash >= 0) inner.substring(slash + 1).trim() else null
    val comma = main.contains(',')
    val parts = main.split(',', ' ', '\t', '\n').filter { it.isNotBlank() }.map { it.trim() }
    val args = ArrayList<Arg>()
    for (p in parts) args += parseArg(p) ?: return null
    if (alphaText != null) {
        val a = parseArg(alphaText) ?: return null
        return Args(args, a)
    }
    if (comma && args.size == 4) return Args(args.take(3), args[3])
    return Args(args, null)
}

private fun alphaOf(arg: Arg?): Double? = when {
    arg == null -> 1.0
    arg.none -> 0.0
    arg.percent -> clamp01(arg.number / 100.0)
    arg.unit.isEmpty() -> clamp01(arg.number)
    else -> null
}

/** Channel as a number where `100%` means [percentScale]; `none` gives `null`. */
private fun channel(arg: Arg, percentScale: Double): Pair<Boolean, Double?>? = when {
    arg.none -> true to null
    arg.percent -> true to arg.number / 100.0 * percentScale
    arg.unit.isEmpty() -> true to arg.number
    else -> null
}

private fun hue(arg: Arg): Pair<Boolean, Double?>? = if (arg.none) true to null else arg.degrees()?.let { h -> true to ((h % 360.0) + 360.0) % 360.0 }

private fun parseFunction(name: String, inner: String): Color? {
    val args = splitArgs(inner) ?: return null
    val values = args.values
    val alpha = alphaOf(args.alpha) ?: return null
    fun c(i: Int, scale: Double): Double? = channel(values[i], scale)?.second
    fun ok(i: Int, scale: Double): Boolean = channel(values[i], scale) != null
    return when (name) {
        "rgb", "rgba" -> {
            if (values.size != 3 || !(0..2).all { ok(it, 255.0) }) return null
            val p = (0..2).map { (c(it, 255.0) ?: 0.0) / 255.0 }
            Color(ColorSpace.Srgb, p.map { clamp01(it) }, alpha)
        }
        "hsl", "hsla", "hwb", "hsv" -> {
            if (values.size != 3) return null
            val h = hue(values[0])?.second
            if (hue(values[0]) == null || !ok(1, 100.0) || !ok(2, 100.0)) return null
            val s = (c(1, 100.0) ?: 0.0).coerceIn(0.0, 100.0)
            val l = (c(2, 100.0) ?: 0.0).coerceIn(0.0, 100.0)
            val space = when (name) {
                "hwb" -> ColorSpace.Hwb
                "hsv" -> ColorSpace.Hsv
                else -> ColorSpace.Hsl
            }
            Color(space, listOf(h, s, l), alpha)
        }
        "lab", "oklab" -> {
            if (values.size != 3) return null
            val ok = name == "oklab"
            val lScale = if (ok) 1.0 else 100.0
            val abScale = if (ok) 0.4 else 125.0
            if (!ok(0, lScale) || !ok(1, abScale) || !ok(2, abScale)) return null
            val l = c(0, lScale)?.coerceIn(0.0, lScale)
            Color(if (ok) ColorSpace.Oklab else ColorSpace.Lab, listOf(l, c(1, abScale), c(2, abScale)), alpha)
        }
        "lch", "oklch" -> {
            if (values.size != 3) return null
            val ok = name == "oklch"
            val lScale = if (ok) 1.0 else 100.0
            val cScale = if (ok) 0.4 else 150.0
            if (!ok(0, lScale) || !ok(1, cScale) || hue(values[2]) == null) return null
            val l = c(0, lScale)?.coerceIn(0.0, lScale)
            val chroma = c(1, cScale)?.coerceAtLeast(0.0)
            Color(if (ok) ColorSpace.Oklch else ColorSpace.Lch, listOf(l, chroma, hue(values[2])?.second), alpha)
        }
        else -> null
    }
}

private fun parseColorFunction(inner: String): Color? {
    val trimmed = inner.trim()
    val space = trimmed.substringBefore(' ').lowercase()
    val rest = trimmed.substringAfter(' ', "")
    val args = splitArgs(rest) ?: return null
    if (args.values.size != 3) return null
    val alpha = alphaOf(args.alpha) ?: return null
    val target = when (space) {
        "srgb" -> ColorSpace.Srgb
        "srgb-linear" -> ColorSpace.SrgbLinear
        "display-p3" -> ColorSpace.DisplayP3
        "xyz", "xyz-d65" -> ColorSpace.XyzD65
        "xyz-d50" -> ColorSpace.XyzD50
        else -> return null
    }
    val coords = args.values.map { channel(it, 1.0)?.second ?: if (it.none) null else return null }
    return Color(target, coords, alpha)
}

/**
 * Reads a CSS color: hex, named colors, `transparent`, `rgb()`, `hsl()`, `hwb()`, `lab()`, `lch()`, `oklab()`, `oklch()`
 * and `color()` in `srgb`, `srgb-linear`, `display-p3` and `xyz`; the legacy comma syntax works too. The color keeps the
 * space it was written in; out-of-range `rgb()`/`hsl()` values are clamped as CSS does; `none` becomes a `null`
 * channel. Returns `null` when [text] is not a CSS color.
 */
public fun parseColor(text: String): Color? {
    val t = text.trim()
    if (t.isEmpty()) return null
    if (t.startsWith("#")) return parseHex(t)
    val open = t.indexOf('(')
    if (open < 0) {
        if (t.equals("transparent", ignoreCase = true)) return Color.Transparent
        val rgb = namedColor(t) ?: return null
        return Color.rgb((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
    }
    if (!t.endsWith(")")) return null
    val name = t.substring(0, open).trim().lowercase()
    val inner = t.substring(open + 1, t.length - 1)
    return if (name == "color") parseColorFunction(inner) else parseFunction(name, inner)
}
