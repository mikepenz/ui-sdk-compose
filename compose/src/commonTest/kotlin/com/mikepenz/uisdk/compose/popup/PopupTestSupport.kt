package com.mikepenz.uisdk.compose.popup

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.popup.PopupPreset
import com.mikepenz.uisdk.core.popup.PopupReason

/** A log of `onOpenChange` calls as `"true:trigger-press"`. */
internal class ChangeLog {
    val entries = mutableListOf<String>()
    fun record(open: Boolean, details: ChangeDetails<PopupReason>) {
        entries += "$open:${details.reason.id}"
    }
}

/**
 * A host (unless [withHost] is false) with one trigger at ([x], [y]) and content holding two focusables (`input`, `input2`).
 * `outside` is a plain element, `other` a focusable one, both away from the trigger.
 */
@Composable
internal fun PopupScene(
    preset: PopupPreset,
    log: ChangeLog = ChangeLog(),
    x: Dp = 100.dp,
    y: Dp = 100.dp,
    withHost: Boolean = true,
    onHandle: (PopupHandle) -> Unit = {},
    contentSize: Pair<Dp, Dp> = 120.dp to 60.dp,
    content: @Composable () -> Unit = {},
    rememberHandle: @Composable () -> PopupHandle = { rememberPopup(preset, onOpenChange = log::record) },
    popupContent: @Composable (PopupHandle) -> Unit = { popup ->
        PopupContent(popup) {
            Box(Modifier.testTag("content").size(contentSize.first, contentSize.second)) {
                Box(Modifier.testTag("input").size(30.dp).focusable())
                Box(Modifier.offset(40.dp).testTag("input2").size(30.dp).focusable())
            }
        }
    },
) {
    val body: @Composable () -> Unit = {
        val popup = rememberHandle()
        onHandle(popup)
        Box(Modifier.offset(x, y).size(80.dp, 30.dp).testTag("trigger").popupTrigger(popup))
        Box(Modifier.testTag("outside").offset(500.dp, 400.dp).size(60.dp))
        Box(Modifier.testTag("other").offset(300.dp, 300.dp).size(20.dp).focusable())
        content()
        popupContent(popup)
    }
    if (withHost) PopupHost(Modifier.fillMaxSize()) { body() } else Box(Modifier.fillMaxSize()) { body() }
}
