package com.mikepenz.uisdk.components.common

import com.mikepenz.uisdk.compose.change.Controlled
import com.mikepenz.uisdk.core.change.ChangeDetails

/** A single choice as the list that single and multiple choice share. */
internal fun <K : Any> Controlled<K?>?.asKeys(): List<K>? = this?.let { listOfNotNull(it.value) }

internal fun <K : Any, R : Any> (((K?, ChangeDetails<R>) -> Unit)?).asKeysChange(): ((List<K>, ChangeDetails<R>) -> Unit)? =
    this?.let { change -> { keys, details -> change(keys.firstOrNull(), details) } }
