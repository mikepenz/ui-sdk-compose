package com.mikepenz.uisdk.components.common

import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.semantics
import com.mikepenz.uisdk.compose.semantics.agentNode

/**
 * Compose equivalent of ui-sdk's `data-slot`: a stable part name (`"tabs-list"`, `"switch-thumb"`) every component part
 * exposes in the semantics tree, so design systems and tests can find parts without relying on test tags or text.
 * The root part carries the bare component name, other parts `"<name>-<part>"`.
 */
public val UiSlotKey: SemanticsPropertyKey<String> = SemanticsPropertyKey("UiSlot")

/** Reads/writes the slot name in semantics. */
public var SemanticsPropertyReceiver.uiSlot: String by UiSlotKey

/** Marks this node as the ui-sdk part [name] (see [UiSlotKey]) and reports it to an agent registry, if one is provided. */
@Stable
public fun Modifier.uiSlot(name: String): Modifier = semantics { uiSlot = name }.agentNode()

/** Marker for part scopes, so parts of one component cannot be called inside another component's scope by accident. */
@DslMarker
public annotation class UiPartScope
