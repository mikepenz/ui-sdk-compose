package com.mikepenz.uisdk.components.field

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class FieldStringsTest {
    @Test
    fun theDefaultErrorTextComesFromTheScreenReaderStrings() = runComposeUiTest {
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides ScreenReaderStrings(invalid = "Ungültig")) {
                Box(Modifier.testTag("control").size(10.dp).fieldControl(invalid = true))
            }
        }
        onNodeWithTag("control").assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Ungültig"))
    }
}
