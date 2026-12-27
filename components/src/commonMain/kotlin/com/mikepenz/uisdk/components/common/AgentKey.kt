package com.mikepenz.uisdk.components.common

/** The fallback name an agent gets for a part identified only by [value]; `null` for keys that do not read as text. */
internal fun agentKey(value: Any?): String? = when (value) {
    is String, is Enum<*>, is Number -> value.toString()
    else -> null
}

/** A score without a needless fraction: `4`, `3.5`. */
internal fun agentNumber(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
