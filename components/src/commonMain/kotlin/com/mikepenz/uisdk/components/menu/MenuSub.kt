package com.mikepenz.uisdk.components.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.common.PartRender
import com.mikepenz.uisdk.components.common.UiPartScope
import com.mikepenz.uisdk.compose.popup.PopupAnchor
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.popup.popupTrigger
import com.mikepenz.uisdk.compose.popup.rememberPopup
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.popup.Presentation
import com.mikepenz.uisdk.core.popup.menuPreset
import com.mikepenz.uisdk.core.position.Align
import com.mikepenz.uisdk.core.position.Side
import kotlin.time.Duration

/**
 * `MenuSub`: a submenu. It opens on hover after [delay] (default: the menu's), on ArrowRight (ArrowLeft in
 * right-to-left text), Enter, Space or a press of its [MenuSubScope.MenuSubTrigger]; ArrowLeft or Escape closes only
 * the submenu and returns focus to its trigger. Moving the pointer toward the open submenu does not switch away.
 * [items] describes its entries as data ([MenuData]), as `Menu(items = ...)` does.
 */
@Composable
public fun MenuContentScope.MenuSub(
    items: List<MenuData>? = null,
    open: Boolean? = null,
    defaultOpen: Boolean = false,
    onOpenChange: ((Boolean, ChangeDetails<MenuReason>) -> Unit)? = null,
    onOpenChangeComplete: ((Boolean) -> Unit)? = null,
    loop: Boolean? = null,
    delay: Duration? = null,
    content: @Composable MenuSubScope.() -> Unit,
) {
    val parent = LocalMenuNode.current ?: error("MenuSub must be used inside MenuContent")
    val scope = rememberCoroutineScope()
    val sub = remember(parent) { MenuNode(parent, null, scope) }
    val latestChange = rememberUpdatedState(onOpenChange)
    sub.popup = rememberPopup(
        preset = menuPreset,
        open = open,
        defaultOpen = defaultOpen,
        onOpenChange = { value, details ->
            latestChange.value?.invoke(value, details)
            if (!details.canceled && value) sub.noteOpening(details.reason, details.source)
        },
        onOpenChangeComplete = onOpenChangeComplete,
        openOnHover = true,
        delay = delay ?: parent.delay,
        closeDelay = MenuNode.SUB_CLOSE_DELAY,
        // In a sheet a submenu opens as a sheet over its parent.
        presentation = if (parent.root.popup.presentedAsSheet) Presentation.Sheet else Presentation.Popover,
        sheetModal = true,
    )
    sub.data = items
    sub.loop = loop ?: parent.loop
    sub.rtl = parent.rtl
    content(remember(sub) { MenuSubScope(sub) })
}

/**
 * Parts of a [MenuSub]. Both take `render` ([PartRender]) to draw the element yourself; for `MenuSubContent` it draws the
 * surface inside the content box, as for `MenuContent`.
 */
@UiPartScope
@Stable
public class MenuSubScope internal constructor(private val sub: MenuNode) {
    /** The controller of the menu these parts belong to, the one a `controller` passed to [Menu] is attached to: the whole menu's, not this submenu's. */
    public val api: MenuApi get() = sub.api

    /**
     * `MenuSubTrigger`: the item that opens the submenu. [disabled] items stay focusable but do not open it.
     */
    @Composable
    public fun MenuSubTrigger(
        label: String,
        modifier: Modifier = Modifier,
        disabled: Boolean = false,
        render: PartRender<MenuItemState>? = null,
        content: @Composable (MenuItemState) -> Unit,
    ) {
        val parent = sub.parent ?: return
        MenuItemBase(
            node = parent,
            slot = "menu-sub-trigger",
            modifier = modifier,
            label = label,
            disabled = disabled,
            destructive = false,
            checked = null,
            trigger = Modifier.popupTrigger(sub.popup, MenuNode.SUB_TRIGGER_KEY, disabled = disabled, focusable = true),
            owner = sub.popup,
            items = sub.agentItems,
            onEntry = { it.sub = sub },
            render = render,
            content = content,
        )
    }

    /** `MenuSubContent`: the popup of the submenu, placed at the end side of its trigger. */
    @Composable
    public fun MenuSubContent(
        modifier: Modifier = Modifier,
        side: Side = Side.End,
        align: Align = Align.Start,
        sideOffset: Dp = 0.dp,
        alignOffset: Dp = 0.dp,
        collisionPadding: Dp = 8.dp,
        arrowSize: DpSize? = null,
        arrowPadding: Dp = 6.dp,
        keepMounted: Boolean = false,
        backdrop: (@Composable () -> Unit)? = null,
        render: PartRender<MenuContentState>? = null,
        content: @Composable MenuContentScope.(MenuContentState) -> Unit = { MenuItems() },
    ) {
        MenuPopup(
            sub, modifier, PopupAnchor.Trigger, side, align, sideOffset, alignOffset, collisionPadding, arrowSize,
            PopupFinalFocus.Trigger, arrowPadding, keepMounted, backdrop, render, content,
        )
    }
}
