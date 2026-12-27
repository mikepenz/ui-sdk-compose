package com.mikepenz.uisdk.components.overlay

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.popup.PopupReason

/** Records `onOpenChange` calls as `"true:trigger-press"`. */
class ChangeLog {
    val entries = mutableListOf<String>()

    fun record(open: Boolean, details: ChangeDetails<PopupReason>) {
        entries += "$open:${details.reason.id}"
    }
}

/** A host with the page [content] (trigger area at the top left), an `outside` area and a focusable `other`. */
@Composable
fun OverlayPage(content: @Composable () -> Unit) {
    PopupHost(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.offset(100.dp, 100.dp)) { content() }
            Box(Modifier.testTag("outside").offset(500.dp, 400.dp).size(60.dp))
            Box(Modifier.testTag("other").offset(300.dp, 300.dp).size(20.dp).focusable())
        }
    }
}

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.count(tag: String): Int =
    onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, tag)).fetchSemanticsNodes().size

@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.exists(tag: String): Boolean = count(tag) > 0
