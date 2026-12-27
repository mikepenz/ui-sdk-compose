package com.mikepenz.uisdk.components.listpopup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.mikepenz.uisdk.core.list.ListEntry
import com.mikepenz.uisdk.core.list.options
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** One page a [rememberAsyncOptions] loader returns: its [items] and whether another page follows ([hasMore]). */
@Stable
public class AsyncPage<K : Any>(public val items: List<ListEntry<K>>, public val hasMore: Boolean = false)

/**
 * Options loaded on demand (ui-sdk `useAsyncOptions`): pass it to `Combobox` or `MultiCombobox`, which search as the
 * person types, page at the end of the list and show [status]. For another list component pass [items] and [status] with
 * `filter = noFilter()`, send its typed text to [setQuery] and its `onLoadMore` to [loadMore].
 */
@Stable
public class AsyncOptions<K : Any> internal constructor(
    private val scope: CoroutineScope,
    initialQuery: String,
    immediate: Boolean,
    private val debounce: () -> Duration,
    private val minLength: () -> Int,
    private val loader: () -> suspend (String, Int) -> AsyncPage<K>,
) {
    /** The loaded options. They stay while the next search is loading or has failed. */
    public var items: List<ListEntry<K>> by mutableStateOf(emptyList())
        private set

    /** `Loading` while a search is waiting or running, `Error` after a failed one, otherwise `Idle`. */
    public var status: OptionsStatus by mutableStateOf(if (immediate) OptionsStatus.Loading else OptionsStatus.Idle)
        private set

    /** Why the last load failed, `null` otherwise. */
    public var error: Throwable? by mutableStateOf(null)
        private set

    /** Another page follows the loaded ones. */
    public var hasMore: Boolean by mutableStateOf(false)
        private set

    /** The search text of [items], or of the load under way. */
    public val query: String get() = queryState
    private var queryState by mutableStateOf(initialQuery)

    private val labels = mutableMapOf<K, String>()

    /** The label of any option loaded so far, so that a selection keeps its name after the next search. */
    internal fun labelOf(key: K): String? = labels[key]

    private var requested = false
    private var page = 0
    private var job: Job? = null

    /** Searches for [query] once it has been unchanged for the debounce time; a search under way is cancelled. */
    public fun setQuery(query: String) {
        if (requested && query == queryState) return
        queryState = query
        start(debounce())
    }

    /** Loads the current query again from page 0, without waiting. */
    public fun reload() {
        start(Duration.ZERO)
    }

    /** Appends the next page; nothing while a load is under way or when [hasMore] is `false`. */
    public fun loadMore() {
        if (!hasMore || job?.isActive == true) return
        load(page + 1, Duration.ZERO)
    }

    private fun start(wait: Duration) {
        requested = true
        job?.cancel()
        hasMore = false
        if (query.length < minLength()) {
            items = emptyList()
            error = null
            status = OptionsStatus.Idle
            return
        }
        load(0, wait)
    }

    private fun load(index: Int, wait: Duration) {
        status = OptionsStatus.Loading
        val text = query
        job = scope.launch {
            if (wait > Duration.ZERO) delay(wait)
            try {
                val result = loader()(text, index)
                // A loader that ignores cancellation must not overwrite a newer search.
                ensureActive()
                result.items.options().forEach { labels[it.value] = it.label }
                items = if (index == 0) result.items else items + result.items
                hasMore = result.hasMore
                page = index
                error = null
                status = OptionsStatus.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                error = e
                if (index > 0) hasMore = true
                status = OptionsStatus.Error
            }
        }
    }
}

/**
 * Remembers [AsyncOptions] filled by [loader]`(query, page)`, pages counted from 0. Cancellation of the loader's
 * coroutine is the abort signal: it happens when a newer search replaces the request and when this leaves composition.
 *
 * [debounce] is how long typing must pause, [query] the starting text (give the component the same `defaultQuery`),
 * [immediate] loads it right away instead of waiting for [AsyncOptions.setQuery], and text shorter than [minLength]
 * loads nothing and clears the items.
 */
@Composable
public fun <K : Any> rememberAsyncOptions(
    debounce: Duration = 200.milliseconds,
    query: String = "",
    immediate: Boolean = false,
    minLength: Int = 0,
    loader: suspend (query: String, page: Int) -> AsyncPage<K>,
): AsyncOptions<K> {
    val scope = rememberCoroutineScope()
    val latestLoader by rememberUpdatedState(loader)
    val latestDebounce by rememberUpdatedState(debounce)
    val latestMinLength by rememberUpdatedState(minLength)
    val options = remember(scope) {
        AsyncOptions<K>(scope, query, immediate, { latestDebounce }, { latestMinLength }, { latestLoader })
    }
    if (immediate) LaunchedEffect(options) { options.reload() }
    return options
}
