package com.mikepenz.uisdk.components.calendar

import com.mikepenz.uisdk.core.date.IsoDate
import java.time.LocalDate
import java.time.ZoneId

internal actual fun platformCurrentDate(timeZone: String?): IsoDate {
    val zone = timeZone?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
    return IsoDate.fromEpochDay(LocalDate.now(zone).toEpochDay().toInt())
}
