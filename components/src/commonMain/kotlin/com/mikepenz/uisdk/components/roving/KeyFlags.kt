package com.mikepenz.uisdk.components.roving

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf

/**
 * Whether a key is the chosen one, observed per key: a new choice recomposes the part it leaves and the one it enters,
 * no other. The group writes [choose] while composing, before its parts read.
 */
internal class KeyFlags {
    private val flags = HashMap<Any, MutableState<Boolean>>()
    private var chosen: Any? = null

    fun choose(key: Any?) {
        if (key == chosen) return
        chosen?.let { flags[it]?.value = false }
        key?.let { flags[it]?.value = true }
        chosen = key
    }

    operator fun get(key: Any): Boolean = flags.getOrPut(key) { mutableStateOf(key == chosen) }.value
}
