package com.mikepenz.uisdk.sample.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.alertdialog.AlertDialog
import com.mikepenz.uisdk.components.dialog.Dialog
import com.mikepenz.uisdk.components.dialog.DialogScope
import com.mikepenz.uisdk.components.menu.Menu
import com.mikepenz.uisdk.components.menu.MenuData
import com.mikepenz.uisdk.components.menu.MenuShortcut
import com.mikepenz.uisdk.components.menu.MenuTriggerState
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.toast.ToastRegion
import com.mikepenz.uisdk.components.toast.ToastType
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.components.tooltip.Tooltip
import com.mikepenz.uisdk.compose.popup.PopupFinalFocus
import com.mikepenz.uisdk.compose.semantics.agentConfirm
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.interaction.InteractionState
import com.mikepenz.uisdk.core.popup.PopupReason
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Tooltip: the SDK handles delay, hover/focus and placement; this only paints the bubble. */
@Composable
fun DsTooltip(text: String, delay: Duration = 600.milliseconds, content: @Composable () -> Unit) {
    Tooltip(text = text, delay = delay) {
        TooltipTrigger(focusable = false) { content() }
        TooltipContent {
            Box(
                Modifier
                    .background(Ds.colors.text, RoundedCornerShape(Ds.radii.sm))
                    .padding(horizontal = Ds.spacing.sm, vertical = Ds.spacing.xs),
            ) { DsText(text, style = Ds.type.caption, color = Ds.colors.background) }
        }
    }
}

@Composable
private fun DsPanel(width: Dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .widthIn(min = width, max = width)
            .background(Ds.colors.surfaceRaised, RoundedCornerShape(Ds.radii.lg))
            .border(1.dp, Ds.colors.border, RoundedCornerShape(Ds.radii.lg))
            .padding(Ds.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Ds.spacing.md),
        content = content,
    )
}

/**
 * Modal dialog. Open it with its [trigger] or programmatically through [controller]; [content] is placed below the
 * title/description and gets the [DialogScope] for `DialogClose`.
 */
@Composable
fun DsDialog(
    title: String,
    description: String? = null,
    open: Boolean? = null,
    onOpenChange: ((Boolean, ChangeDetails<PopupReason>) -> Unit)? = null,
    controller: Controller<OverlayApi>? = null,
    width: Dp = 420.dp,
    finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
    trigger: (@Composable DialogScope.() -> Unit)? = null,
    content: @Composable DialogScope.() -> Unit,
) {
    Dialog(open = open, onOpenChange = onOpenChange, controller = controller) {
        trigger?.invoke(this)
        DialogBackdrop(Modifier.fillMaxSize().background(Ds.colors.scrim))
        DialogContent(finalFocus = finalFocus) {
            DsPanel(width) {
                DialogTitle(text = title) { DsText(title, style = Ds.type.title) }
                if (description != null) {
                    DialogDescription(text = description) { DsText(description, color = Ds.colors.textMuted) }
                }
                content()
            }
        }
    }
}

/** A dialog button that closes the dialog (the SDK `DialogClose`), painted as [kind]. */
@Composable
fun DialogScope.DsDialogClose(text: String, kind: DsButtonKind = DsButtonKind.Outline, action: (suspend () -> Unit)? = null) {
    DialogClose(onAction = action?.let { run -> { _ -> run() } }) { state ->
        DsButtonFace(text, kind, state.interaction, state.pending)
    }
}

/** Alert dialog for a destructive confirmation: Cancel and a confirm button that runs [onConfirm] then closes. */
@Composable
fun DsAlertDialog(
    title: String,
    description: String,
    confirmLabel: String,
    onConfirm: suspend () -> Unit,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    finalFocus: PopupFinalFocus = PopupFinalFocus.Trigger,
    agentReason: String? = null,
) {
    AlertDialog(open = open, onOpenChange = { o, _ -> onOpenChange(o) }) {
        AlertDialogBackdrop(Modifier.fillMaxSize().background(Ds.colors.scrim))
        AlertDialogContent(finalFocus = finalFocus) {
            DsPanel(400.dp) {
                AlertDialogTitle(text = title) { DsText(title, style = Ds.type.title) }
                AlertDialogDescription(text = description) { DsText(description, color = Ds.colors.textMuted) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ds.spacing.sm, Alignment.End)) {
                    AlertDialogClose { state -> DsButtonFace("Cancel", DsButtonKind.Outline, state.interaction, state.pending) }
                    // With a reason, an agent may press this only when the app's AgentPolicy approves it.
                    val guard = if (agentReason == null) Modifier else Modifier.agentConfirm(agentReason)
                    AlertDialogClose(guard, onAction = { _ -> onConfirm() }) { state ->
                        DsButtonFace(confirmLabel, DsButtonKind.Danger, state.interaction, state.pending)
                    }
                }
            }
        }
    }
}

/** An entry of a [DsMenu]. */
sealed interface DsMenuEntry {
    /** A command. */
    data class Item(
        val value: String,
        val label: String,
        val shortcut: String? = null,
        val destructive: Boolean = false,
        val disabled: Boolean = false,
    ) : DsMenuEntry

    /** A divider. */
    data object Separator : DsMenuEntry
}

/** Dropdown menu: SDK `Menu` (roving, typeahead, submenus, Escape/focus return) styled from item state. */
@Composable
fun DsMenu(
    entries: List<DsMenuEntry>,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String,
    trigger: @Composable (MenuTriggerState) -> Unit,
) {
    // The entries as data are what agents can find without opening the menu.
    val data = entries.map {
        when (it) {
            is DsMenuEntry.Item -> MenuData.Item(it.value, it.label, disabled = it.disabled)
            DsMenuEntry.Separator -> MenuData.Separator
        }
    }
    Menu(onAction = { value, _ -> onAction(value) }, items = data) {
        // The content is often a glyph: say what the menu is for.
        MenuTrigger(modifier.semantics { contentDescription = label }, label = label, content = trigger)
        MenuContent(
            Modifier
                .widthIn(min = 200.dp)
                .background(Ds.colors.surfaceRaised, RoundedCornerShape(Ds.radii.md))
                .border(1.dp, Ds.colors.border, RoundedCornerShape(Ds.radii.md))
                .padding(Ds.spacing.xs),
        ) {
            Column {
                entries.forEach { entry ->
                    when (entry) {
                        DsMenuEntry.Separator -> MenuSeparator(Modifier.padding(vertical = Ds.spacing.xs)) { DsDivider() }
                        is DsMenuEntry.Item -> MenuItem(
                            value = entry.value,
                            label = entry.label,
                            disabled = entry.disabled,
                            destructive = entry.destructive,
                        ) { state ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .dsInteractive(DsSpecs.quiet(), state.interaction, RoundedCornerShape(Ds.radii.sm), selected = state.highlighted)
                                    .padding(horizontal = Ds.spacing.sm, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DsText(entry.label, color = if (entry.destructive) Ds.colors.danger else Ds.colors.text)
                                if (entry.shortcut != null) MenuShortcut { DsText(entry.shortcut, style = Ds.type.caption, color = Ds.colors.textMuted) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Renders the toasts of [toaster] bottom-end: title, description, an optional action and a close button. */
@Composable
fun DsToastRegion(toaster: Toaster, modifier: Modifier = Modifier) {
    ToastRegion(toaster, modifier.padding(Ds.spacing.lg)) { item, _ ->
        Toast(item, Modifier.padding(top = Ds.spacing.sm)) { _ ->
            Row(
                Modifier
                    .widthIn(min = 300.dp, max = 380.dp)
                    .background(Ds.colors.surfaceRaised, RoundedCornerShape(Ds.radii.md))
                    .border(
                        1.dp,
                        if (item.type == ToastType.Error) Ds.colors.danger else Ds.colors.border,
                        RoundedCornerShape(Ds.radii.md),
                    )
                    .padding(Ds.spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Ds.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    ToastTitle { DsText(it.text, style = Ds.type.label) }
                    ToastDescription { DsText(it.text, style = Ds.type.caption, color = Ds.colors.textMuted) }
                }
                ToastAction { state -> DsButtonFace(state.label, DsButtonKind.Quiet, state.interaction, state.pending) }
                ToastClose { state ->
                    DsButtonFace("✕", DsButtonKind.Quiet, state.interaction, state.pending, Modifier.height(28.dp))
                }
            }
        }
    }
}

/** The painted face of a pressable SDK part (Close, ToastAction...) that is not a `Button`. */
@Composable
internal fun DsButtonFace(
    text: String,
    kind: DsButtonKind,
    interaction: InteractionState?,
    pending: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val spec = when (kind) {
        DsButtonKind.Primary -> DsSpecs.primary()
        DsButtonKind.Danger -> DsSpecs.danger()
        else -> DsSpecs.quiet()
    }
    val fg = when (kind) {
        DsButtonKind.Primary -> Ds.colors.onAccent
        DsButtonKind.Danger -> Ds.colors.onDanger
        else -> Ds.colors.text
    }
    val shape = RoundedCornerShape(Ds.radii.md)
    Box(
        modifier
            .dsInteractive(spec, interaction ?: InteractionState(), shape)
            .then(if (kind == DsButtonKind.Outline) Modifier.border(1.dp, Ds.colors.border, shape) else Modifier)
            .padding(horizontal = Ds.spacing.md, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) { DsText(if (pending) "…" else text, style = Ds.type.label, color = fg) }
}

/** Convenience: a row of buttons aligned to the end. */
@Composable
fun DsButtonRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Ds.spacing.sm, Alignment.End), content = content)
}
