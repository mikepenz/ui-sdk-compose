package com.mikepenz.uisdk.components.calendar

import com.mikepenz.uisdk.core.date.IsoDate

/**
 * Today's date on the platform clock, in [timeZone] (an IANA id such as `Europe/Vienna`; `null` or an unknown id uses
 * the system time zone). It is what [Calendar], `DatePicker` and `DateInput` use as `today` when none is given.
 */
public fun currentDate(timeZone: String? = null): IsoDate = platformCurrentDate(timeZone)

internal expect fun platformCurrentDate(timeZone: String?): IsoDate

/** The `today` of the date components: given, else the clock in [timeZone] (`null`: the system time zone). */
internal fun resolveToday(today: IsoDate?, timeZone: String?): IsoDate = today ?: currentDate(timeZone)
