package com.mikepenz.uisdk.bench

import androidx.compose.runtime.Composable

/** One measured update. [probe] must change with every [run]; [reset] is not measured. */
class Op(
    val name: String,
    val probe: () -> Any?,
    val setup: Scene.() -> Unit = {},
    val reset: Scene.(Int) -> Unit = {},
    val run: Scene.(Int) -> Unit,
)

class Case(val scenario: String, val variant: String, val ops: List<Op>, val content: @Composable () -> Unit)

val cases: List<Case> by lazy { switchCases() + rovingCases() + optionListCases() + overlayCases() + inputCases() }
