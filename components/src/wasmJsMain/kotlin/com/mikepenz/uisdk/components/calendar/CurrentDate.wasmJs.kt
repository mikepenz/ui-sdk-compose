package com.mikepenz.uisdk.components.calendar

import com.mikepenz.uisdk.core.date.IsoDate
import kotlin.js.ExperimentalWasmJsInterop

/** `YYYY-MM-DD` of now in [zone]; an empty or unknown id uses the system time zone. */
@OptIn(ExperimentalWasmJsInterop::class)
private fun isoToday(zone: String): String = js(
    """{
        const options = { year: 'numeric', month: '2-digit', day: '2-digit' };
        let format;
        try { format = new Intl.DateTimeFormat('en-US', zone ? { ...options, timeZone: zone } : options); }
        catch (e) { format = new Intl.DateTimeFormat('en-US', options); }
        const parts = {};
        format.formatToParts(new Date()).forEach(p => { parts[p.type] = p.value; });
        return parts.year + '-' + parts.month + '-' + parts.day;
    }""",
)

internal actual fun platformCurrentDate(timeZone: String?): IsoDate =
    requireNotNull(IsoDate.parse(isoToday(timeZone.orEmpty()))) { "unreadable platform date" }
