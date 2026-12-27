package com.mikepenz.uisdk.components.field

import com.mikepenz.uisdk.components.fileinput.FileEntry
import com.mikepenz.uisdk.core.date.IsoDate

/**
 * The value of one field or form key: what its controls submit (see `FormData`), read by type. `Field(validate)` gets
 * it. A getter of another type gives the empty answer (`""`, `null`, an empty list).
 */
public data class FieldValue(val values: List<Any>) {
    /** The first value as text, `""` without one (a text control, a single selection with `String` keys, a time, a color). */
    val text: String get() = values.firstOrNull() as? String ?: ""

    /** Every text value. */
    val texts: List<String> get() = values.filterIsInstance<String>()

    /** The first number (number input, slider, rating). */
    val number: Double? get() = (values.firstOrNull() as? Number)?.toDouble()

    /** Every number (the thumbs of a slider). */
    val numbers: List<Double> get() = values.filterIsInstance<Number>().map { it.toDouble() }

    /** A checkbox or switch is on: something other than `false` or `""` is submitted. */
    val checked: Boolean get() = values.firstOrNull().let { it != null && it != false && it != "" }

    /** The first value as a date. */
    val date: IsoDate? get() = IsoDate.parse(text)

    /** Every date (start and end of a range). */
    val dates: List<IsoDate> get() = texts.mapNotNull { IsoDate.parse(it) }

    /** The files of a file input. */
    val files: List<FileEntry> get() = values.filterIsInstance<FileEntry>()
}
