package com.mikepenz.uisdk.components.common

import androidx.compose.ui.semantics.SemanticsPropertyReceiver

/**
 * The state text of an element that also has an `expand` or `collapse` action. Android's screen readers say "expanded" or
 * "collapsed" from the action, so there the text is left out, or it would be said twice. Elsewhere only the text says it.
 */
internal expect fun SemanticsPropertyReceiver.expandedStateText(text: String)
