package com.mikepenz.uisdk.components.controlsupport

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher

/**
 * The state description an element with an `expand` or `collapse` action carries for [text] on this platform: none on
 * Android, whose screen readers say it from the action.
 */
expect fun expandedText(text: String): String?

/**
 * An element that is expanded ([expanded]) or collapsed: the action that changes that, and [text] where it is read. Only
 * what comes before the first comma is compared: on iOS a tree row also says its level and position there.
 */
fun hasExpandedState(text: String, expanded: Boolean): SemanticsMatcher = SemanticsMatcher("expanded = $expanded, said as $text") {
    val action = if (expanded) SemanticsActions.Collapse else SemanticsActions.Expand
    action in it.config && it.config.getOrNull(SemanticsProperties.StateDescription)?.substringBefore(", ") == expandedText(text)
}
