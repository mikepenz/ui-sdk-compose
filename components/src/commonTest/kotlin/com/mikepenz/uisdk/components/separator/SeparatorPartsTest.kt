package com.mikepenz.uisdk.components.separator

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.ReplacedParts
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SeparatorPartsTest {
    private val parts = ReplacedParts()

    @Test
    fun theSeparatorTakesAnElementOfTheApp() = runComposeUiTest {
        setContent {
            Separator(parts.modifier("separator"), render = parts.render("separator")) { BasicText("-") }
        }
        with(parts) { assertReplaceable("separator") }
    }
}
