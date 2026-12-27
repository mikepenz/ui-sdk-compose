package com.mikepenz.uisdk.components.calendar

import com.mikepenz.uisdk.core.date.IsoDate
import platform.Foundation.NSDate
import platform.Foundation.NSTimeZone
import platform.Foundation.localTimeZone
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.timeZoneWithName
import kotlin.math.floor

private const val SECONDS_PER_DAY = 86_400.0

internal actual fun platformCurrentDate(timeZone: String?): IsoDate {
    val zone = timeZone?.let { NSTimeZone.timeZoneWithName(it) } ?: NSTimeZone.localTimeZone
    val now = NSDate()
    val local = now.timeIntervalSince1970 + zone.secondsFromGMTForDate(now)
    return IsoDate.fromEpochDay(floor(local / SECONDS_PER_DAY).toInt())
}
