package com.mikepenz.uisdk.compose.semantics

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyReceiver

/**
 * Hides this element and everything in it from screen readers, and writes [properties] on it.
 *
 * `hideFromAccessibility` alone does that on desktop only: Android, iOS and web hide just the node that says so, so
 * there the semantics of the subtree are cleared. That also drops the semantics of modifiers that come after this one,
 * and leaves the content in the unmerged semantics tree only. Put it last in the chain of the element.
 *
 * For what a component keeps composed but does not show: a closed panel that keeps its state, a slide out of view. An
 * agent is not given it either, on any platform.
 */
public expect fun Modifier.hideSubtreeFromAccessibility(properties: SemanticsPropertyReceiver.() -> Unit = {}): Modifier
