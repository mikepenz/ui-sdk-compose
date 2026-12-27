package com.mikepenz.uisdk.components.menu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeysDown
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.controlsupport.mainRoot
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.Controller

internal class MenuLog {
    val opens = mutableListOf<String>()
    val actions = mutableListOf<String>()
    val checked = mutableListOf<String>()
    val radios = mutableListOf<String>()
}

internal fun Modifier.row(tag: String): Modifier = fillMaxWidth().height(24.dp).testTag(tag)

/** A host with a menu: trigger at (100, 100); items new, open, archive (disabled), separator, delete, a share submenu. */
@Composable
internal fun StandardMenu(
    log: MenuLog,
    open: Boolean? = null,
    loop: Boolean = true,
    dismissible: Boolean = true,
    controller: Controller<MenuApi>? = null,
    cancelOpen: Boolean = false,
    preventNew: Boolean = false,
    subAlignOffset: androidx.compose.ui.unit.Dp = 0.dp,
) {
    PopupHost(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.offset(600.dp, 500.dp).size(60.dp).testTag("outside"))
            Menu(
                open = open,
                onOpenChange = { o, d ->
                    log.opens += "$o:${d.reason.id}"
                    if (cancelOpen) d.cancel()
                },
                loop = loop,
                dismissible = dismissible,
                controller = controller,
                onAction = { v, _ -> log.actions += v },
                onCheckedChange = { c, d -> log.checked += "${d.value}:$c" },
                onValueChange = { v, d -> log.radios += "${d.group}:$v" },
            ) {
                MenuTrigger(Modifier.offset(100.dp, 100.dp).size(80.dp, 30.dp).testTag("trigger")) {}
                MenuContent(Modifier.width(120.dp).testTag("content")) {
                    Column {
                        MenuItem("new", Modifier.row("new"), onSelect = { if (preventNew) it.preventDefault() }) {}
                        MenuItem("open", Modifier.row("open")) {}
                        MenuItem("archive", Modifier.row("archive"), disabled = true) {}
                        MenuSeparator(Modifier.height(2.dp).fillMaxWidth().testTag("separator"))
                        MenuItem("delete", Modifier.row("delete"), destructive = true) {}
                        MenuSub {
                            MenuSubTrigger("share", Modifier.row("share")) {}
                            MenuSubContent(Modifier.width(100.dp).testTag("subcontent"), alignOffset = subAlignOffset) {
                                Column {
                                    MenuItem("email", Modifier.row("email")) {}
                                    MenuItem("link", Modifier.row("link")) {}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.press(key: Key, shift: Boolean = false) {
    mainRoot().performKeyInput { if (shift) withKeysDown(listOf(Key.ShiftLeft)) { pressKey(key) } else pressKey(key) }
    waitForIdle()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.exists(tag: String): Boolean =
    onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag)).fetchSemanticsNodes().isNotEmpty()
