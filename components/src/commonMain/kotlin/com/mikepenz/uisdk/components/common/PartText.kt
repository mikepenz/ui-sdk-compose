package com.mikepenz.uisdk.components.common

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable

/** What a label, title, description or error part draws without a content of its own: the text, with no style. */
@Composable
internal fun PartText(text: String?) {
    if (!text.isNullOrEmpty()) BasicText(text)
}
