package com.mikepenz.uisdk.bench

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import com.mikepenz.uisdk.components.radio.RadioGroup
import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.compose.focus.RovingFocusHandle
import com.mikepenz.uisdk.compose.focus.rememberRovingFocus
import com.mikepenz.uisdk.compose.focus.rovingFocusGroup
import com.mikepenz.uisdk.compose.focus.rovingFocusItem
import com.mikepenz.uisdk.compose.interaction.PressKeys
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.press
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState
import com.mikepenz.uisdk.compose.semantics.UiRole
import com.mikepenz.uisdk.compose.semantics.uiRole
import com.mikepenz.uisdk.core.focus.RovingOrientation

private var selected by mutableIntStateOf(0)
private const val ITEMS = 100

/** Pointer only: no focus, keys or semantics. */
@Composable
private fun Minimal() {
    Column {
        repeat(ITEMS) { i ->
            key(i) { MinimalItem(i, selected == i) }
        }
    }
}

@Composable
private fun MinimalItem(i: Int, checked: Boolean) {
    Box(Modifier.pointerInput(Unit) { detectTapGestures { selected = i } }.row(checked, false, 8)) { RadioText(i) }
}

/** Roving tab stop, arrows that move focus and selection with wrap, radio semantics, hover/press/focus state. */
@Composable
private fun Hand() {
    val requesters = remember { List(ITEMS) { FocusRequester() } }
    Column(
        Modifier
            .selectableGroup()
            .focusGroup()
            .onPreviewKeyEvent { event ->
                val step = when (event.key) {
                    Key.DirectionDown, Key.DirectionRight -> 1
                    Key.DirectionUp, Key.DirectionLeft -> -1
                    else -> 0
                }
                if (step != 0 && event.type == KeyEventType.KeyDown) {
                    selected = (selected + step + ITEMS) % ITEMS
                    requesters[selected].requestFocus()
                }
                step != 0
            },
    ) {
        repeat(ITEMS) { i -> key(i) { HandItem(i, selected == i, requesters[i]) } }
    }
}

@Composable
private fun HandItem(i: Int, checked: Boolean, requester: FocusRequester) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val pressed by source.collectIsPressedAsState()
    val focused by source.collectIsFocusedAsState()
    Box(
        Modifier
            .focusRequester(requester)
            .focusProperties { canFocus = selected == i }
            .hoverable(source)
            .selectable(checked, interactionSource = source, indication = null, role = Role.RadioButton) {
                selected = i
                requester.requestFocus()
            }
            .row(checked, hovered || pressed || focused, 8),
    ) {
        RadioText(i)
    }
}

@Composable
private fun Behaviors() {
    val keys = remember { List(ITEMS) { it } }
    val roving = rememberRovingFocus(
        keys = keys,
        orientation = RovingOrientation.Both,
        loop = true,
        preferred = selected,
        onMove = { selected = it.key },
    )
    Column(Modifier.uiRole(UiRole.RadioGroup).rovingFocusGroup(roving)) {
        repeat(ITEMS) { i ->
            key(i) { BehaviorItem(i, selected == i, roving) }
        }
    }
}

@Composable
private fun BehaviorItem(i: Int, checked: Boolean, roving: RovingFocusHandle<Int>) {
    val interaction = rememberInteractionState(selected = checked)
    val now = interaction.value
    Box(
        Modifier
            .uiRole(UiRole.Radio, selected = checked, index = i, count = ITEMS)
            .press(focusable = false, keys = PressKeys.SpaceOnly) { selected = i }
            .interactionTracking(interaction, focusable = false)
            .rovingFocusItem(roving, i)
            .row(checked, now.hovered || now.pressed || now.focused, 8),
    ) {
        RadioText(i)
    }
}

@Composable
private fun Component() {
    RadioGroup(value = Controlled<Int?>(selected), onValueChange = { value, _ -> selected = value ?: 0 }) {
        Column {
            repeat(ITEMS) { i ->
                key(i) {
                    Radio(
                        i,
                        render = { modifier, state, content ->
                            val now = state.interaction
                            Box(modifier.row(state.checked, now.hovered || now.pressed || now.focused, 8)) { content() }
                        },
                    ) {
                        RadioText(i)
                    }
                }
            }
        }
    }
}

private fun write(): Op = Op("move by state write", { selected }, setup = { selected = 0 }) {
    selected = if (selected == 0) 1 else 0
    settle()
}

private fun arrow(): Op = Op(
    "move by arrow key",
    { selected },
    setup = {
        selected = 0
        click(100, 4)
    },
) { key(if (selected == 0) Key.DirectionDown else Key.DirectionUp) }

fun rovingCases(): List<Case> {
    val name = "2 radio group x100"
    return listOf(
        Case(name, "a minimal", listOf(write())) { Minimal() },
        Case(name, "b hand-written", listOf(write(), arrow())) { Hand() },
        Case(name, "c behaviors", listOf(write(), arrow())) { Behaviors() },
        Case(name, "d component", listOf(write(), arrow())) { Component() },
    )
}
