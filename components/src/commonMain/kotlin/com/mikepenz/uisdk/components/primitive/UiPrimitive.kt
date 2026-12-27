package com.mikepenz.uisdk.components.primitive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.mikepenz.uisdk.compose.change.ChangeScope
import com.mikepenz.uisdk.compose.change.LocalChangeScope
import com.mikepenz.uisdk.compose.semantics.AgentScope

/** The highlighted [PartFocus.ActiveDescendant] part of an instance, by the name its use gave. */
internal class Highlight(val part: UiPart, val key: Any?, val name: String)

/** One [UiPrimitive]: what `UiPartInfo.instance` tells apart and what its parts share. */
internal class PrimitiveInstance(val definition: PrimitiveDefinition) {
    private val highlights = mutableStateListOf<Highlight>()

    val highlight: Highlight? get() = highlights.lastOrNull()

    fun add(highlight: Highlight) {
        highlights.add(highlight)
    }

    fun remove(highlight: Highlight) {
        highlights.remove(highlight)
    }

    override fun toString(): String = "${definition.name} instance"
}

/** The instances around a place in the composition, the nearest first. */
internal class PrimitiveScope(val instance: PrimitiveInstance, val outer: PrimitiveScope?) {
    fun find(part: UiPart): PrimitiveInstance? =
        generateSequence(this) { it.outer }.firstOrNull { it.instance.definition.token === part.token }?.instance
}

internal val LocalPrimitiveScope: ProvidableCompositionLocal<PrimitiveScope?> = staticCompositionLocalOf { null }

/**
 * One instance of the custom component [definition]: wrap everything that makes it up, its state and behaviors included,
 * and apply its parts with [uiPart] inside.
 *
 * For a secret definition everything inside is also marked with `AgentScope(secret = true)` and reports its changes to
 * `ObserveChanges` as redacted, keeping the `ref` and `label` of a `ChangeScope` around it. That reaches the popups opened
 * inside, and nothing here switches it off. It reaches a behavior's changes where the behavior is remembered, so remember
 * it inside [content]: one created outside reports in the clear. A `ChangeScope` of your own inside [content] renames
 * a control and keeps it redacted.
 */
@Composable
public fun UiPrimitive(definition: PrimitiveDefinition, content: @Composable () -> Unit) {
    val outer = LocalPrimitiveScope.current
    val instance = remember(definition) { PrimitiveInstance(definition) }
    val scope = remember(instance, outer) { PrimitiveScope(instance, outer) }
    CompositionLocalProvider(LocalPrimitiveScope provides scope) {
        if (definition.secret) Redacted(definition.name, content) else content()
    }
}

@Composable
private fun Redacted(component: String, content: @Composable () -> Unit) {
    val around = LocalChangeScope.current
    ChangeScope(ref = around?.ref, label = around?.label, component = around?.component ?: component, redacted = true) {
        AgentScope(secret = true, content = content)
    }
}
