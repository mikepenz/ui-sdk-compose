package com.mikepenz.uisdk.sample

/**
 * Opens what the query of the browser demo's address names, so that the documentation can embed one part of the app:
 * `screen` (a [Screen] id), `task` (selects the task at that position, from 1), `open` (`palette` or `delete`) and
 * `dark` (`1`). Anything else is ignored.
 */
fun TasksViewModel.openLink(query: String) {
    val params = query.removePrefix("?").split('&').associate { it.substringBefore('=') to it.substringAfter('=', "") }
    Screen.entries.firstOrNull { it.id == params["screen"] }?.let { screen = it }
    params["task"]?.toIntOrNull()?.let { position -> tasks.getOrNull(position - 1)?.let { selected = listOf(it.id) } }
    when (params["open"]) {
        "palette" -> paletteOpen = true
        "delete" -> if (selected.isNotEmpty() || tasks.isNotEmpty()) confirmDelete = selected.ifEmpty { listOf(tasks.first().id) }
    }
    if (params["dark"] == "1") dark = true
}
