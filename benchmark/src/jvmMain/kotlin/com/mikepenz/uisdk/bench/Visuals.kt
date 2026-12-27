package com.mikepenz.uisdk.bench

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// The same pixels for every variant. `active` is pressed, hovered or focused, `false` where a variant has no such state.

fun Modifier.track(checked: Boolean, active: Boolean): Modifier =
    size(40.dp, 20.dp).background(if (checked) Color.Blue else if (active) Color.LightGray else Color.Gray)

fun Modifier.thumb(checked: Boolean): Modifier = offset(x = if (checked) 22.dp else 2.dp, y = 2.dp).size(16.dp).background(Color.White)

fun Modifier.row(selected: Boolean, active: Boolean, height: Int): Modifier =
    width(300.dp).height(height.dp).background(if (selected) Color.Cyan else if (active) Color.LightGray else Color.White)

fun Modifier.button(active: Boolean = false): Modifier = size(100.dp, 30.dp).background(if (active) Color.LightGray else Color.Gray)

val panel: Modifier = Modifier.size(240.dp, 120.dp).background(Color.Yellow)

val scrim: Color = Color(0x66000000)

@Composable
fun RadioText(i: Int) {
    BasicText("Item $i", style = TextStyle(fontSize = 6.sp))
}

@Composable
fun OptionText(i: Int) {
    BasicText("Item $i")
}

@Composable
fun PanelBody(button: @Composable () -> Unit) {
    Column {
        BasicText("Title")
        button()
    }
}

@Composable
fun FieldLayout(label: @Composable () -> Unit, field: @Composable () -> Unit, description: @Composable () -> Unit) {
    Column {
        Box(Modifier.height(20.dp)) { label() }
        field()
        Box(Modifier.height(20.dp)) { description() }
    }
}
