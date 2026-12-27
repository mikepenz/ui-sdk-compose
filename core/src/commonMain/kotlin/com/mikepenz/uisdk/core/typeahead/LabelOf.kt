package com.mikepenz.uisdk.core.typeahead

/** A piece of an item's content: [text], and whether it is [hidden] from assistive technology (`aria-hidden`). */
public data class LabelPart(val text: String, val hidden: Boolean = false)

/**
 * Computes an item's accessible name (ui-sdk `labelOf`): visible parts joined and whitespace-collapsed, skipping
 * [hidden] ones; falls back to [ariaLabel] when no visible text remains. E.g. `Copy` + hidden `⌘C` gives `"Copy"`.
 */
public fun labelOf(parts: List<LabelPart>, ariaLabel: String? = null): String {
    val visible = parts.filterNot { it.hidden }.joinToString("") { it.text }
        .split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
    return visible.ifEmpty { ariaLabel?.trim().orEmpty() }
}
