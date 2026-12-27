package com.mikepenz.uisdk.components.common

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource

/**
 * [source], unless this runs for someone else (`withSource`, as an agent bridge does). For the press and action events
 * that are not [ChangeDetails] and so do not pick that up themselves.
 */
internal fun effectiveSource(source: ChangeSource): ChangeSource = ChangeDetails(Unit, source).source
