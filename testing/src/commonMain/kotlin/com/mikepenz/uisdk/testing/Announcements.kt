package com.mikepenz.uisdk.testing

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi

/**
 * The text of every live region on screen now, in tree order, empty regions left out: what `LocalAnnouncer` announced
 * (with an `AnnouncerHost` around the content) and what status parts hold. It says what the app asks to be spoken, not
 * what a screen reader says. Announcements expire, so read them right after the action (or with a paused `mainClock`).
 */
@OptIn(ExperimentalTestApi::class)
public fun ComposeUiTest.announcements(): List<String> {
    waitForIdle()
    return UiTree.read(this).all
        .filter { it.liveRegion }
        .map { it.spokenText() }
        .filter { it.isNotBlank() }
}
