package com.mikepenz.uisdk.bench

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.switch.Switch
import com.mikepenz.uisdk.compose.interaction.PressKeys
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole

private val on = List(100) { mutableStateOf(false) }

@Composable
private fun Grid(item: @Composable (MutableState<Boolean>) -> Unit) {
    Column {
        repeat(10) { row ->
            Row { repeat(10) { column -> Box(Modifier.padding(2.dp)) { item(on[row * 10 + column]) } } }
        }
    }
}

/** Pointer only: no focus, keys, semantics or interaction state. */
@Composable
private fun Minimal(state: MutableState<Boolean>) {
    val checked = state.value
    Box(Modifier.pointerInput(state) { detectTapGestures { state.value = !state.value } }.track(checked, false)) {
        Box(Modifier.thumb(checked))
    }
}

/** Controlled value, hover, press and focus state, switch semantics, Space toggles and Enter does not. */
@Composable
private fun Hand(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    Box(
        Modifier
            .onPreviewKeyEvent { it.key == Key.Enter }
            .hoverable(source)
            .toggleable(checked, interactionSource = source, indication = null, role = Role.Switch, onValueChange = onCheckedChange)
            .track(checked, hovered || pressed || focused),
    ) {
        Box(Modifier.thumb(checked))
    }
}

@Composable
private fun Behaviors(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val interaction = rememberInteractionState()
    val now = interaction.value
    Box(
        Modifier
            .interactionTracking(interaction, focusable = false)
            .press(keys = PressKeys.SpaceOnly) { onCheckedChange(!checked) }
            .uiRole(UiRole.Switch, checked = checked)
            .track(checked, now.hovered || now.pressed || now.focused),
    ) {
        Box(Modifier.thumb(checked))
    }
}

@Composable
private fun Component(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = { value, _ -> onCheckedChange(value) },
        render = { modifier, state, content ->
            val now = state.interaction
            Box(modifier.track(state.checked, now.hovered || now.pressed || now.focused)) { content() }
        },
    ) {
        SwitchThumb(render = { modifier, state, _ -> Box(modifier.thumb(state.checked)) })
    }
}

/** Caller modifiers only, so no `render` wrapper node; no interaction visuals. */
@Composable
private fun ComponentModifiers(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(Modifier.track(checked, false), checked = checked, onCheckedChange = { value, _ -> onCheckedChange(value) }) {
        SwitchThumb(Modifier.thumb(it.checked))
    }
}

private fun ops(): List<Op> {
    val target = on[55]
    val reset: Scene.(Int) -> Unit = {}
    return listOf(
        Op("flip by state write", { target.value }, reset = reset) {
            target.value = !target.value
            settle()
        },
        Op("flip by click", { target.value }) { click(242, 132) },
    )
}

private fun case(variant: String, item: @Composable (MutableState<Boolean>) -> Unit) =
    Case("1 switches x100", variant, ops()) { Grid(item) }

fun switchCases(): List<Case> = listOf(
    case("a minimal") { Minimal(it) },
    case("b hand-written") { state -> Hand(state.value) { state.value = it } },
    case("c behaviors") { state -> Behaviors(state.value) { state.value = it } },
    case("d component") { state -> Component(state.value) { state.value = it } },
    case("e component, no render") { state -> ComponentModifiers(state.value) { state.value = it } },
)
