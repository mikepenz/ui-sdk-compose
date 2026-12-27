package com.mikepenz.uisdk.compose.layer

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// What keeps screen readers off the page of a PopupHost while a modal layer is open, and off the popups below the
// topmost modal one, differs per platform: Compose hides
// a whole subtree with `hideFromAccessibility` on desktop only. Either way what is hidden stays in the unmerged semantics
// tree, which tests (`useUnmergedTree = true`) and the agent bridge read, and carries [InertKey] there.

/** The semantics of the box around an inert page or popup. */
internal expect fun Modifier.inertPage(): Modifier

/** A sibling right above what is inert, for a platform that needs one to hide it. */
@Composable
internal expect fun BoxScope.InertPageCover()
