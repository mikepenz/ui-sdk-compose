package com.mikepenz.uisdk.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.command.Command
import com.mikepenz.uisdk.components.command.CommandAction
import com.mikepenz.uisdk.components.command.CommandEntry
import com.mikepenz.uisdk.components.command.CommandGroup
import com.mikepenz.uisdk.components.overlay.OverlayApi
import com.mikepenz.uisdk.components.overlay.rememberOverlayController
import com.mikepenz.uisdk.components.toast.ToastActionSpec
import com.mikepenz.uisdk.components.toast.ToastOptions
import com.mikepenz.uisdk.components.toast.Toaster
import com.mikepenz.uisdk.compose.interaction.InputModalityProvider
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.ProvideIsApple
import com.mikepenz.uisdk.compose.platform.ShortcutBinding
import com.mikepenz.uisdk.compose.platform.shortcuts
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.sample.design.Ds
import com.mikepenz.uisdk.sample.design.DsAlertDialog
import com.mikepenz.uisdk.sample.design.DsDialog
import com.mikepenz.uisdk.sample.design.DsTab
import com.mikepenz.uisdk.sample.design.DsTabs
import com.mikepenz.uisdk.sample.design.DsText
import com.mikepenz.uisdk.sample.design.DsTheme
import com.mikepenz.uisdk.sample.design.DsToastRegion
import com.mikepenz.uisdk.sample.design.dsOption
import com.mikepenz.uisdk.sample.design.dsPaint
import com.mikepenz.uisdk.sample.design.dsTheme
import com.mikepenz.uisdk.sample.design.toArgbLong
import kotlin.time.Duration.Companion.seconds

/** The default for the platform the app runs on: Cmd on Apple platforms, Ctrl elsewhere. */
expect fun defaultIsApple(): Boolean

private val NarrowWindow = 720.dp

/**
 * The sample "Tasks" app, built only on the design layer in `design/` (which in turn only uses ui-sdk parts): sidebar
 * tabs, a multi-select task list with row menus and drag reordering, a detail form, a command palette (mod+K),
 * confirm dialog + Undo toast, a checkable project tree and an accordion settings screen.
 */
@Composable
fun SampleApp(
    vm: TasksViewModel = remember { TasksViewModel() },
    isApple: Boolean = defaultIsApple(),
) {
    DsTheme(vm.dark) {
        ProvideIsApple(isApple) {
            InputModalityProvider(Modifier.fillMaxSize()) {
                PopupHost(Modifier.fillMaxSize()) { AppShell(vm) }
            }
        }
    }
}

@Composable
private fun AppShell(vm: TasksViewModel) {
    val toaster = remember { Toaster(defaultDuration = 6.seconds) }
    SideEffect {
        vm.notifier = { n ->
            toaster.show(
                ToastOptions(
                    title = n.title,
                    description = n.description,
                    action = n.actionLabel?.let { label -> ToastActionSpec(label, onAction = { n.action?.invoke() }) },
                ),
            )
        }
    }
    val newTask = rememberOverlayController()
    val palette = rememberOverlayController()
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { rootFocus.requestFocus() }
    val colors = Ds.colors
    val themeName = if (Ds.tokens.dark) "dark" else "light"
    Box(
        Modifier
            .fillMaxSize()
            .testTag("app-root")
            .semantics {
                dsTheme = themeName
                dsPaint = colors.background.toArgbLong()
            }
            .background(colors.background)
            .shortcuts(
                ShortcutBinding("mod+k") { vm.paletteOpen = !vm.paletteOpen },
                ShortcutBinding("mod+n") { newTask.call { it.setOpen(true, trigger = "trigger") } },
            )
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Phones and narrow windows: the sidebar becomes a row of tabs above the screen.
            val narrow = maxWidth < NarrowWindow
            DsTabs(
                tabs = Screen.entries.map { DsTab(it.id, it.label, it.glyph) },
                value = vm.screen.id,
                onValueChange = { id -> vm.screen = Screen.entries.first { it.id == id } },
                vertical = !narrow,
                modifier = Modifier.fillMaxSize().padding(Ds.spacing.md),
                panelModifier = Modifier.fillMaxSize().padding(start = if (narrow) 0.dp else Ds.spacing.lg, top = if (narrow) Ds.spacing.md else 0.dp),
                header = {
                    DsText("Quill Tasks", style = Ds.type.heading, modifier = Modifier.padding(Ds.spacing.md))
                },
            ) { id ->
                when (id) {
                    Screen.Tasks.id -> TasksScreen(vm, newTask)
                    Screen.Projects.id -> ProjectsScreen(vm)
                    else -> SettingsScreen(vm)
                }
            }
        }
        CommandPalette(vm, newTask, palette)
        DeleteConfirm(vm)
        DsToastRegion(toaster)
    }
}

@Composable
private fun DeleteConfirm(vm: TasksViewModel) {
    val ids = vm.confirmDelete
    DsAlertDialog(
        title = "Delete ${ids?.size ?: 0} task${if ((ids?.size ?: 0) == 1) "" else "s"}?",
        description = "The selected tasks are removed from your list. You can undo right after.",
        confirmLabel = "Delete",
        onConfirm = { ids?.let { vm.delete(it) } },
        open = ids != null,
        onOpenChange = { open -> if (!open) vm.confirmDelete = null },
        agentReason = "Deletes the selected tasks",
    )
}

private fun commands(vm: TasksViewModel): List<CommandEntry> = listOf(
    CommandGroup(
        "Tasks",
        listOf(
            CommandAction("new-task", "Create new task", keywords = listOf("add", "todo")),
            CommandAction("delete-selected", "Delete selected tasks", keywords = listOf("remove"), disabled = vm.selected.isEmpty()),
            CommandAction("undo", "Undo last change", keywords = listOf("revert"), disabled = !vm.canUndo),
        ),
    ),
    CommandGroup(
        "Navigate",
        listOf(
            CommandAction("go-tasks", "Go to Tasks"),
            CommandAction("go-projects", "Go to Projects"),
            CommandAction("go-settings", "Go to Settings"),
        ),
    ),
    CommandGroup("Preferences", listOf(CommandAction("toggle-dark", "Toggle dark theme", keywords = listOf("night", "light", "mode", "appearance")))),
)

@Composable
private fun CommandPalette(
    vm: TasksViewModel,
    newTask: Controller<OverlayApi>,
    palette: Controller<OverlayApi>,
) {
    DsDialog(
        title = "Command palette",
        description = "Type to search commands",
        open = vm.paletteOpen,
        onOpenChange = { open, _ -> vm.paletteOpen = open },
        controller = palette,
        width = 480.dp,
    ) {
        Command(
            items = commands(vm),
            onAction = { value, _ ->
                vm.paletteOpen = false
                when (value) {
                    "toggle-dark" -> vm.dark = !vm.dark
                    "new-task" -> newTask.call { it.setOpen(true, trigger = "trigger") }
                    "delete-selected" -> vm.requestDelete(vm.selected)
                    "undo" -> vm.undo()
                    "go-tasks" -> vm.screen = Screen.Tasks
                    "go-projects" -> vm.screen = Screen.Projects
                    "go-settings" -> vm.screen = Screen.Settings
                }
            },
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Ds.spacing.sm)) {
                CommandInput(
                    Modifier.fillMaxWidth().testTag("palette-input"),
                    textStyle = Ds.type.body.copy(color = Ds.colors.text),
                    cursorBrush = SolidColor(Ds.colors.text),
                    decorationBox = { inner, state ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .background(Ds.colors.surface, RoundedCornerShape(Ds.radii.md))
                                .padding(horizontal = Ds.spacing.md, vertical = Ds.spacing.sm),
                        ) {
                            if (!state.filled) DsText("Search commands…", color = Ds.colors.textMuted)
                            inner()
                        }
                    },
                )
                CommandList(
                    groupLabel = { label -> CommandGroupLabel { DsText(label, style = Ds.type.caption, color = Ds.colors.textMuted) } },
                ) { option ->
                    CommandItem(option.value) { state ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .dsOption(state.highlighted, disabled = state.disabled)
                                .padding(horizontal = Ds.spacing.sm, vertical = 6.dp),
                        ) { CommandItemText { DsText(it.text) } }
                    }
                }
                CommandEmpty { DsText("No commands match", color = Ds.colors.textMuted, modifier = Modifier.padding(Ds.spacing.sm)) }
            }
        }
    }
}
