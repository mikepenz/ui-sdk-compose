package com.mikepenz.uisdk.compose.typeahead

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.onPreviewKeyEvent
import com.mikepenz.uisdk.compose.keys.isKeyDown
import com.mikepenz.uisdk.compose.keys.typedCodePoint
import com.mikepenz.uisdk.core.platform.monotonicMillis
import com.mikepenz.uisdk.core.typeahead.DEFAULT_TYPEAHEAD_DELAY
import com.mikepenz.uisdk.core.typeahead.Typeahead
import com.mikepenz.uisdk.core.typeahead.createTypeahead
import kotlin.time.Duration

/**
 * Remembers a core [Typeahead] buffer (ui-sdk `createTypeahead`). Characters typed within [delay] of each other form
 * one query. The [clock] is injectable for deterministic tests.
 */
@Composable
public fun rememberTypeahead(
    delay: Duration = DEFAULT_TYPEAHEAD_DELAY,
    clock: () -> Long = ::monotonicMillis,
): Typeahead = remember(delay) { createTypeahead(delay, clock) }

/**
 * Type-to-select for a listbox/menu-like composite (ui-sdk `typeahead` behavior), implemented with
 * `onPreviewKeyEvent` on the Unicode code point the key produced. Key events that report no code point (the Compose
 * test keyboard, some platforms) fall back to a US-layout character derived from the key for letters, digits, Space
 * and common punctuation (see [typedCodePoint]).
 *
 * On a key-down that [Typeahead.accepts] (a printable character without Ctrl/Meta/Alt; Space only while a query is
 * active), the buffer is fed with [labels] and [currentIndex] (`-1` for none). A hit calls [onMatch] with the index,
 * skipping items [isDisabled] reports. Accepted keys are consumed so they do not bubble (e.g. Space does not
 * activate the item); everything else is left alone.
 *
 * Apply it to (an ancestor of) the element that holds focus. Do not apply it above an editable text field: accepted
 * characters are consumed, so the field would not receive them (text-input components never use it).
 */
public fun Modifier.typeaheadTarget(
    state: Typeahead,
    labels: List<String>,
    currentIndex: Int,
    isDisabled: (Int) -> Boolean = { false },
    disabled: Boolean = false,
    onMatch: (Int) -> Unit,
): Modifier = if (disabled) {
    this
} else {
    onPreviewKeyEvent { event ->
        if (!event.isKeyDown) return@onPreviewKeyEvent false
        val cp = event.typedCodePoint
        if (!state.accepts(cp, ctrl = event.isCtrlPressed, meta = event.isMetaPressed, alt = event.isAltPressed)) {
            return@onPreviewKeyEvent false
        }
        val index = state.type(cp, labels, currentIndex, isDisabled)
        if (index >= 0) onMatch(index)
        true
    }
}
