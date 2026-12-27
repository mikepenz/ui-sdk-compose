package com.mikepenz.uisdk.components.controlsupport

import com.mikepenz.uisdk.core.date.IsoDate

/** The `today` of date components in tests: outside every month they show, so no test depends on the clock. */
internal val TEST_TODAY: IsoDate = IsoDate(2000, 1, 1)
