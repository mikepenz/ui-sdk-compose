package com.mikepenz.uisdk.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.components.field.Field
import com.mikepenz.uisdk.components.input.Input
import com.mikepenz.uisdk.compose.interaction.interactionTracking
import com.mikepenz.uisdk.compose.interaction.rememberInteractionState

private val buffer = TextFieldState()
private var text by mutableStateOf("")

private val box: Modifier = Modifier.size(300.dp, 30.dp)

private fun Modifier.look(active: Boolean): Modifier = background(if (active) Color.LightGray else Color.White)

@Composable
private fun Plain(label: @Composable () -> Unit = { BasicText("Name") }, field: @Composable () -> Unit) {
    FieldLayout(label, field) { BasicText("Your name") }
}

@Composable
private fun Minimal() {
    Plain { BasicTextField(buffer, box.look(false)) }
}

/** The string hoisted out of the field, label and description as the field's semantics, hover and focus state. */
@Composable
private fun Hand() {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val focused by source.collectIsFocusedAsState()
    Plain {
        LaunchedEffect(Unit) { snapshotFlow { buffer.text.toString() }.collect { text = it } }
        BasicTextField(
            buffer,
            interactionSource = source,
            modifier = box.hoverable(source).semantics { contentDescription = "Name, Your name" }.look(hovered || focused),
        )
    }
}

/** There is no text behavior beyond interaction state: `BasicTextField` plus that. */
@Composable
private fun Behaviors() {
    val interaction = rememberInteractionState(isTextInput = true)
    val now = interaction.value
    Plain {
        BasicTextField(
            buffer,
            box.interactionTracking(interaction, isTextInput = true, focusable = false)
                .semantics { contentDescription = "Name, Your name" }
                .look(now.hovered || now.focused),
        )
    }
}

@Composable
private fun Component() {
    val interaction = rememberInteractionState(isTextInput = true)
    Field {
        FieldLayout(
            label = { FieldLabel(text = "Name") },
            field = {
                Input(
                    value = text,
                    onValueChange = { value, _ -> text = value },
                    render = { modifier, field ->
                        val now = interaction.value
                        BasicTextField(
                            field.state,
                            modifier.then(box).look(now.hovered || now.focused).interactionTracking(interaction, isTextInput = true, focusable = false),
                            enabled = !field.disabled,
                            readOnly = field.readOnly,
                            inputTransformation = field.inputTransformation,
                            keyboardOptions = field.keyboardOptions,
                            onKeyboardAction = field.onKeyboardAction,
                            lineLimits = field.lineLimits,
                            outputTransformation = field.outputTransformation,
                        )
                    },
                )
            },
            description = { FieldDescription { BasicText("Your name") } },
        )
    }
}

private fun typing(value: () -> String, clear: () -> Unit): List<Op> = listOf(
    Op(
        "type one character",
        value,
        setup = {
            clear()
            click(150, 35)
        },
        reset = { i ->
            if (i % 20 == 0) {
                clear()
                settle()
            }
        },
    ) { type('a') },
)

fun inputCases(): List<Case> {
    val name = "5 text input in a field"
    val owned = typing({ buffer.text.toString() }) { buffer.clearText() }
    val controlled = typing({ text }) { text = "" }
    return listOf(
        Case(name, "a minimal", owned) { Minimal() },
        Case(name, "b hand-written", typing({ text }) { buffer.clearText() }) { Hand() },
        Case(name, "c behaviors", owned) { Behaviors() },
        Case(name, "d component", controlled) { Component() },
    )
}
