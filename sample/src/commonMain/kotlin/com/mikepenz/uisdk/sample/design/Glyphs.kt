package com.mikepenz.uisdk.sample.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle

/**
 * Text that may contain the symbols the design system uses as icons (☰ ⚙ ↶ ✓ ⋯ …). Desktop leaves them to the system
 * fonts; the browser has no system fonts, so it draws the ones its bundled font lacks.
 */
@Composable
internal expect fun GlyphText(
    text: String,
    modifier: Modifier,
    style: TextStyle,
    maxLines: Int,
)
