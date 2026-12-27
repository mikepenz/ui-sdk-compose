package com.mikepenz.uisdk.sample.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val DRAWN = "☰▤⚙↶↷⊘⌘⌃⇧▾▴▸⋮⋯●○✓✕☑▣☐"

@Composable
internal actual fun GlyphText(
    text: String,
    modifier: Modifier,
    style: TextStyle,
    maxLines: Int,
) {
    if (text.none { it in DRAWN }) {
        BasicText(text, modifier, style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        return
    }
    val annotated = buildAnnotatedString {
        for (c in text) if (c in DRAWN) appendInlineContent(c.toString(), c.toString()) else append(c)
    }
    val icons = text.filter { it in DRAWN }.toSet().associate { c ->
        c.toString() to InlineTextContent(Placeholder(if (c == '⋮') 0.5.em else 1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
            Canvas(Modifier.fillMaxSize()) { drawGlyph(c, style.color) }
        }
    }
    BasicText(annotated, modifier, style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, inlineContent = icons)
}

/** Draws [glyph] on a 16 x 16 grid scaled to the placeholder. */
private fun DrawScope.drawGlyph(glyph: Char, color: Color) {
    val unit = size.height / 16f
    // The vertical ellipsis sits in a half-width box so that the pair of them reads as a drag grip.
    scale(unit, unit, pivot = Offset.Zero) {
        val line = Stroke(width = 1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun stroke(vararg points: Float, close: Boolean = false) {
            val path = Path()
            path.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
            if (close) path.close()
            drawPath(path, color, style = line)
        }
        fun fill(vararg points: Float) {
            val path = Path()
            path.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
            path.close()
            drawPath(path, color)
        }
        fun dot(x: Float, y: Float, radius: Float = 1.4f) = drawCircle(color, radius, Offset(x, y))
        fun ring(radius: Float, x: Float = 8f, y: Float = 8f) = drawCircle(color, radius, Offset(x, y), style = line)
        fun box() = stroke(2.5f, 2.5f, 13.5f, 2.5f, 13.5f, 13.5f, 2.5f, 13.5f, close = true)
        when (glyph) {
            '☰' -> for (y in listOf(4f, 8f, 12f)) stroke(2.5f, y, 13.5f, y)
            '▤' -> {
                box()
                for (y in listOf(6f, 9.5f)) stroke(5f, y, 11f, y)
            }
            '⚙' -> {
                ring(4f)
                ring(1.2f)
                for (i in 0 until 8) {
                    val a = i * PI.toFloat() / 4f
                    stroke(8f + 4.5f * cos(a), 8f + 4.5f * sin(a), 8f + 6.5f * cos(a), 8f + 6.5f * sin(a))
                }
            }
            '↶', '↷' -> scale(if (glyph == '↶') 1f else -1f, 1f, pivot = Offset(8f, 8f)) {
                drawArc(color, 180f, 230f, useCenter = false, topLeft = Offset(3f, 3.5f), size = Size(10f, 10f), style = line)
                stroke(0.8f, 6f, 3f, 8.8f, 5.8f, 6.6f)
            }
            '⊘' -> {
                ring(5.5f)
                stroke(4.2f, 11.8f, 11.8f, 4.2f)
            }
            '⌘' -> {
                stroke(6f, 6f, 10f, 6f, 10f, 10f, 6f, 10f, close = true)
                for (x in listOf(4f, 12f)) for (y in listOf(4f, 12f)) ring(2f, x, y)
            }
            '⌃' -> stroke(4f, 8f, 8f, 4f, 12f, 8f)
            '⇧' -> stroke(8f, 2.5f, 13.5f, 8.5f, 10.5f, 8.5f, 10.5f, 13.5f, 5.5f, 13.5f, 5.5f, 8.5f, 2.5f, 8.5f, close = true)
            '▾' -> fill(4f, 6f, 12f, 6f, 8f, 11f)
            '▴' -> fill(4f, 10f, 12f, 10f, 8f, 5f)
            '▸' -> fill(6f, 4f, 11f, 8f, 6f, 12f)
            '⋮' -> for (y in listOf(4f, 8f, 12f)) dot(4f, y, 1.2f)
            '⋯' -> for (x in listOf(3f, 8f, 13f)) dot(x, 8f)
            '●' -> dot(8f, 8f, 4.5f)
            '○' -> ring(4.2f)
            '✓' -> stroke(3f, 8.5f, 6.5f, 12f, 13f, 4.5f)
            '✕' -> {
                stroke(4f, 4f, 12f, 12f)
                stroke(4f, 12f, 12f, 4f)
            }
            '☐' -> box()
            '☑' -> {
                box()
                stroke(5f, 8f, 7.2f, 10.5f, 11f, 5.5f)
            }
            '▣' -> {
                box()
                fill(5.5f, 5.5f, 10.5f, 5.5f, 10.5f, 10.5f, 5.5f, 10.5f)
            }
        }
    }
}
