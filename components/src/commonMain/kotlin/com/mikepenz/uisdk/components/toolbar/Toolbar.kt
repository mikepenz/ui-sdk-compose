package com.mikepenz.uisdk.components.toolbar

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import com.mikepenz.uisdk.components.common.PartElement
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.TextPartElement
import com.mikepenz.uisdk.components.common.TextPartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.components.common.UiTextBinding
import com.mikepenz.uisdk.components.common.uiSlot
import com.mikepenz.uisdk.components.roving.ItemEntry
import com.mikepenz.uisdk.components.roving.RovingGroup
import com.mikepenz.uisdk.components.roving.pressable
import com.mikepenz.uisdk.components.roving.rememberEntry
import com.mikepenz.uisdk.components.roving.rememberRovingGroup
import com.mikepenz.uisdk.components.roving.rovingGroup
import com.mikepenz.uisdk.components.roving.rovingHostedItem
import com.mikepenz.uisdk.components.roving.rovingItem
import com.mikepenz.uisdk.compose.change.AttachEffect
import com.mikepenz.uisdk.compose.change.rememberController
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.focus.NavEvent
import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.RovingOrientation
import com.mikepenz.uisdk.core.interaction.InteractionState

/** State of the toolbar root and of [ToolbarScope.ToolbarGroup]. */
@Immutable
public data class ToolbarState(val disabled: Boolean, val orientation: Orientation)

/** State of a toolbar item ([ToolbarScope.ToolbarButton], link, input, custom item). */
@Immutable
public data class ToolbarItemState(
    /** Disabled by the item, its group or the toolbar (still focusable unless `focusableWhenDisabled = false`). */
    val disabled: Boolean,
    val orientation: Orientation,
    /** Hover/press/focus/focus-visible of the item. */
    val interaction: InteractionState,
)

/** State of a [ToolbarScope.ToolbarSeparator]: the line runs across the toolbar, perpendicular to [orientation]. */
@Immutable
public data class ToolbarSeparatorState(val orientation: Orientation) {
    /** Which way the line runs: ui-sdk's separator `orientation`, vertical in a horizontal toolbar. */
    val lineOrientation: Orientation
        get() = if (orientation == Orientation.Horizontal) Orientation.Vertical else Orientation.Horizontal
}

/** Imperative API of a toolbar (ui-sdk `createToolbarController`). */
@Stable
public class ToolbarApi internal constructor(private val focusStop: () -> Unit) {
    /** Focuses the item holding the tab stop (the last focused item, or the first enabled one). */
    public fun focus() {
        focusStop()
    }
}

/** Creates the controller to pass to [Toolbar] (ui-sdk `createToolbarController`). Use `controller.call { it.focus() }`. */
@Composable
public fun rememberToolbarController(): Controller<ToolbarApi> = rememberController()

internal class ToolbarContext(val group: RovingGroup, val orientation: Orientation)

internal val LocalToolbar = compositionLocalOf<ToolbarContext?> { null }

/** Effective disabled flag of the enclosing toolbar and toolbar groups. */
internal val LocalToolbarDisabled = compositionLocalOf { false }

/**
 * ui-sdk `Toolbar`: one tab stop for a row (or column) of heterogeneous controls. Arrow keys along [orientation]
 * (swapped in RTL) move focus between buttons, links, fields and the items of toggle groups / segmented controls /
 * radio-like parts placed inside; Home/End jump to the ends (except inside a text field); arrows only move focus and
 * never press a toggle. A [disabled] toolbar keeps its items focusable. Slot `toolbar`. [render] draws the element of
 * the toolbar instead, and each part's `render` that of the part ([PartRender]); lay the own element out as a row or a
 * column.
 */
@Composable
public fun Toolbar(
    modifier: Modifier = Modifier,
    orientation: Orientation = Orientation.Horizontal,
    loop: Boolean = true,
    disabled: Boolean = false,
    controller: Controller<ToolbarApi>? = null,
    render: PartRender<ToolbarState>? = null,
    content: @Composable ToolbarScope.() -> Unit,
) {
    val group = rememberRovingGroup(
        orientation = if (orientation == Orientation.Horizontal) RovingOrientation.Horizontal else RovingOrientation.Vertical,
        loop = loop,
    )
    val ctx = remember(group, orientation) { ToolbarContext(group, orientation) }
    val api = remember(group) {
        ToolbarApi { val _ = group.handle.focus() }
    }
    controller?.AttachEffect(api)
    val scope = remember(api, orientation) { ToolbarScope(api, orientation) }
    CompositionLocalProvider(LocalToolbar provides ctx, LocalToolbarDisabled provides disabled) {
        PartElement(
            render,
            ToolbarState(disabled, orientation),
            library = modifier,
            wiring = Modifier.uiSlot("toolbar").uiRole(UiRole.Toolbar).rovingGroup(group),
            content = { scope.content() },
        ) { element, inner ->
            if (orientation == Orientation.Horizontal) Row(element) { inner() } else Column(element) { inner() }
        }
    }
}

/** Parts of a [Toolbar]. */
@UiPartScope
public class ToolbarScope internal constructor(
    /** The controller API of this toolbar, for parts of your own. */
    public val api: ToolbarApi,
    private val orientation: Orientation,
) {
    /**
     * A button item (`toolbar-button`). Disabled buttons stay focusable unless [focusableWhenDisabled] is `false`.
     * [render] draws its element instead ([PartRender]).
     */
    @Composable
    public fun ToolbarButton(
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        focusableWhenDisabled: Boolean = true,
        render: PartRender<ToolbarItemState>? = null,
        content: @Composable (ToolbarItemState) -> Unit,
    ) {
        Item("toolbar-button", disabled, focusableWhenDisabled, modifier, Role.Button, onClick, space = true, render, content)
    }

    /**
     * A link item (`toolbar-link`): joins the focus order; Enter follows it (Space does not). [render] draws its element
     * instead ([PartRender]).
     */
    @Composable
    public fun ToolbarLink(
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        render: PartRender<ToolbarItemState>? = null,
        content: @Composable (ToolbarItemState) -> Unit,
    ) {
        Item("toolbar-link", false, true, modifier, null, onClick, space = false, render, content)
    }

    /**
     * A text field item (`toolbar-input`). Home, End and the arrows along the text stay with the caret: an arrow leaves
     * the field only when the caret is collapsed at the matching edge. Entering with an arrow puts the caret at the far
     * end in the direction of travel. A disabled field is focusable but read-only. [decorator] draws around the inner
     * text field; [render] draws that field itself instead ([TextPartRender]).
     */
    @Composable
    public fun ToolbarInput(
        state: TextFieldState,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        focusableWhenDisabled: Boolean = true,
        render: TextPartRender? = null,
        decorator: @Composable (inner: @Composable () -> Unit, ToolbarItemState) -> Unit = { inner, _ -> inner() },
    ) {
        val ctx = LocalToolbar.current ?: error("ToolbarInput must be used inside Toolbar")
        val effective = disabled || LocalToolbarDisabled.current
        val entry = rememberEntry(null, effective, !effective || focusableWhenDisabled)
        val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
        entry.keepKey = { e -> fieldKeepsKey(e, state, ctx.orientation, rtl) }
        entry.entered = { forward ->
            state.edit {
                if (forward) placeCursorAtEnd() else placeCursorBeforeCharAt(0)
            }
        }
        val interaction = rememberInteractionState(disabled = effective, isTextInput = true)
        val itemState = ToolbarItemState(effective, orientation, interaction.value)
        val wiring = Modifier
            .uiSlot("toolbar-input")
            .interactionTracking(interaction, isTextInput = true, focusable = false)
            .rovingHostedItem(ctx.group, entry)
        val field = UiTextBinding(
            state = state,
            disabled = false,
            readOnly = effective,
            inputTransformation = null,
            outputTransformation = null,
            keyboardOptions = KeyboardOptions.Default,
            onKeyboardAction = null,
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        decorator(
            {
                TextPartElement(render, field, library = modifier, wiring = wiring) {
                    BasicTextField(state = state, modifier = it, readOnly = effective, enabled = true, lineLimits = TextFieldLineLimits.SingleLine)
                }
            },
            itemState,
        )
    }

    /**
     * Hosts any other focusable control (menu trigger, select trigger, number input...) in the toolbar's focus order
     * (ui-sdk `render` on toolbar parts). [content] receives the modifier that registers the control's focus target and
     * the state; apply it to the focusable element. [keepKey] lets the control keep keys that belong to it (return `true`
     * to keep the key away from the toolbar, e.g. Down for a menu trigger or Up/Down of a number input). With
     * [hostsFocus] the control owns a focus target (a text field): the modifier then must be applied to that control's
     * `modifier` parameter instead of to a plain element, and no extra focus target is added.
     */
    @Composable
    public fun ToolbarItem(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        focusableWhenDisabled: Boolean = true,
        keepKey: ((NavEvent) -> Boolean)? = null,
        hostsFocus: Boolean = false,
        content: @Composable (Modifier, ToolbarItemState) -> Unit,
    ) {
        val ctx = LocalToolbar.current ?: error("ToolbarItem must be used inside Toolbar")
        val effective = disabled || LocalToolbarDisabled.current
        val entry = rememberEntry(null, effective, !effective || focusableWhenDisabled)
        entry.keepKey = keepKey
        val interaction = rememberInteractionState(disabled = effective)
        val itemState = ToolbarItemState(effective, orientation, interaction.value)
        val mod = modifier
            .uiSlot("toolbar-item")
            .semantics { if (effective) disabled() }
            .interactionTracking(interaction, focusable = false)
            .let { if (hostsFocus) it.rovingHostedItem(ctx.group, entry) else it.rovingItem(ctx.group, entry) }
        content(mod, itemState)
    }

    /**
     * A group (`toolbar-group`): [disabled] disables every item inside while keeping them focusable. [render] draws its
     * element instead ([PartRender]).
     */
    @Composable
    public fun ToolbarGroup(
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<ToolbarState>? = null,
        content: @Composable ToolbarScope.(ToolbarState) -> Unit,
    ) {
        val effective = disabled || LocalToolbarDisabled.current
        val state = ToolbarState(effective, orientation)
        CompositionLocalProvider(LocalToolbarDisabled provides effective) {
            PartElement(
                render,
                state,
                library = modifier,
                wiring = Modifier.uiSlot("toolbar-group").semantics { if (effective) disabled() },
                content = { content(state) },
            ) { element, inner ->
                if (orientation == Orientation.Horizontal) Row(element) { inner() } else Column(element) { inner() }
            }
        }
    }

    /** A separator (`toolbar-separator`); the line runs across the toolbar. [render] draws its element instead ([PartRender]). */
    @Composable
    public fun ToolbarSeparator(
        modifier: Modifier = Modifier,
        render: PartRender<ToolbarSeparatorState>? = null,
        content: @Composable (ToolbarSeparatorState) -> Unit = {},
    ) {
        val state = ToolbarSeparatorState(orientation)
        PartElement(
            render,
            state,
            library = modifier,
            wiring = Modifier.uiSlot("toolbar-separator"),
            content = { content(state) },
        )
    }

    @Composable
    private fun Item(
        slot: String,
        disabled: Boolean,
        focusableWhenDisabled: Boolean,
        modifier: Modifier,
        role: Role?,
        onPress: () -> Unit,
        space: Boolean,
        render: PartRender<ToolbarItemState>?,
        content: @Composable (ToolbarItemState) -> Unit,
    ) {
        val ctx = LocalToolbar.current ?: error("Toolbar parts must be used inside Toolbar")
        val effective = disabled || LocalToolbarDisabled.current
        val entry: ItemEntry = rememberEntry(null, effective, !effective || focusableWhenDisabled)
        val interaction = rememberInteractionState(disabled = effective)
        val itemState = ToolbarItemState(effective, orientation, interaction.value)
        PartElement(
            render,
            itemState,
            library = modifier,
            wiring = Modifier
                .uiSlot(slot)
                .semantics {
                    if (role != null) this.role = role
                    if (effective) disabled()
                }
                .pressable(enabled = !effective, space = space) { onPress() }
                .interactionTracking(interaction, focusable = false)
                .rovingItem(ctx.group, entry),
            content = { content(itemState) },
        ) { element, inner -> Row(element) { inner() } }
    }
}

private fun fieldKeepsKey(event: NavEvent, state: TextFieldState, orientation: Orientation, rtl: Boolean): Boolean {
    if (event.key == NavKey.Home || event.key == NavKey.End) return true
    if (orientation != Orientation.Horizontal) return false
    val forward = when (event.key) {
        NavKey.ArrowRight -> !rtl
        NavKey.ArrowLeft -> rtl
        else -> return false
    }
    val selection: TextRange = state.selection
    if (!selection.collapsed) return true
    return if (forward) selection.end != state.text.length else selection.start != 0
}
