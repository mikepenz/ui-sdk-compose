package com.mikepenz.uisdk.sample.design

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow

@Composable
internal actual fun GlyphText(
    text: String,
    modifier: Modifier,
    style: TextStyle,
    maxLines: Int,
) {
    BasicText(text, modifier, style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}
