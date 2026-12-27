package com.mikepenz.uisdk.testing

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.platform.AnnouncerHost
import kotlin.test.assertFailsWith

/** A part with a size and a visible name, as an app would give it. */
@Composable
internal fun Named(text: String, width: Int = 80, height: Int = 24) {
    Box(Modifier.size(width.dp, height.dp)) { BasicText(text) }
}

/** The page every scene lives on: announcements and popups work as in an app. */
@Composable
internal fun Page(content: @Composable () -> Unit) {
    AnnouncerHost {
        PopupHost(Modifier.fillMaxSize()) { content() }
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.tagged(tag: String): SemanticsNodeInteraction = onNodeWithTag(tag, useUnmergedTree = true)

/** Focuses [tag] and presses [key] there, as a user would to open something before checking it. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.pressOn(tag: String, key: androidx.compose.ui.input.key.Key) {
    tagged(tag).performSemanticsAction(SemanticsActions.RequestFocus)
    waitForIdle()
    onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
    waitForIdle()
}

/** The message of the failing check, or a failure when it passes. */
internal fun failureOf(check: () -> Unit): String = assertFailsWith<AssertionError> { check() }.message.orEmpty()

/** Asserts that [message] has one problem naming all of [parts]. */
internal fun assertReports(message: String, vararg parts: String) {
    val found = message.lineSequence().any { line -> parts.all { it in line } }
    kotlin.test.assertTrue(found, "expected a problem with ${parts.toList()} in:\n$message")
}
