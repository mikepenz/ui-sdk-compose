package com.mikepenz.uisdk.components.primitive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** A sized element to put a part on, found by [tag]. */
@Composable
internal fun Spot(tag: String, modifier: Modifier = Modifier, content: @Composable () -> Unit = {}) {
    Box(Modifier.testTag(tag).then(modifier).size(30.dp)) { content() }
}
