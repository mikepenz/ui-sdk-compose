package com.mikepenz.uisdk.compose.tree

import androidx.compose.runtime.mutableStateMapOf
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What a tree announces through [TreeAnnouncement]. */
public enum class TreeAnnouncementType { Expanded, Collapsed, Loading, LoadFailed }

/** A change the tree can announce (ui-sdk `TreeAnnouncement`): its [type] and the item's [value] and [label]. */
public data class TreeAnnouncement(val type: TreeAnnouncementType, val value: String, val label: String)

/** Screen readers get expanded and collapsed from the row's state; only loading is spoken by default. */
internal fun defaultTreeAnnouncement(change: TreeAnnouncement, strings: ScreenReaderStrings): String? = when (change.type) {
    TreeAnnouncementType.Loading -> strings.loadingItem(change.label)
    TreeAnnouncementType.LoadFailed -> strings.itemFailedToLoad(change.label)
    TreeAnnouncementType.Expanded, TreeAnnouncementType.Collapsed -> null
}

private const val PENDING_ANNOUNCE_MS = 1_000L

/** Loading, failed and pending items of a tree and the coroutines behind them. */
internal class TreeAsync(private val scope: CoroutineScope) {
    private val loading = mutableStateMapOf<String, Job>()
    private val failed = mutableStateMapOf<String, Boolean>()
    private val pending = mutableStateMapOf<String, Boolean>()
    private val loaded = HashSet<String>()

    fun isLoading(key: String): Boolean = key in loading

    fun hasFailed(key: String): Boolean = key in failed

    fun isPending(key: String): Boolean = key in pending

    /** Whether [key], a branch without children, still has to load them. */
    fun needsLoad(key: String): Boolean = key !in loaded

    /** Runs [block] for [key], aborting a load already running; [done] follows a successful one. */
    fun load(key: String, block: suspend (String) -> Unit, onFailure: () -> Unit, done: () -> Unit) {
        loading.remove(key)?.cancel()
        failed.remove(key)
        var job: Job? = null
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                block(key)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                if (loading[key] === job) {
                    loading.remove(key)
                    failed[key] = true
                    onFailure()
                }
                return@launch
            }
            if (loading[key] === job) {
                loading.remove(key)
                loaded.add(key)
                done()
            }
        }
        loading[key] = job
        job.start()
    }

    /**
     * Runs the action of [key], pending until it returns or throws; ignored while one is already running. It starts at
     * once, so what it does before suspending happens during the press.
     */
    fun act(key: String, block: suspend (String) -> Unit, announceStillPending: () -> Unit) {
        if (key in pending) return
        pending[key] = true
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val watcher = launch {
                delay(PENDING_ANNOUNCE_MS)
                announceStillPending()
            }
            try {
                block(key)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Throwable) {
                // Like a rejected promise: the item stops being pending; the action reports its own errors.
            } finally {
                watcher.cancel()
                pending.remove(key)
            }
        }
    }
}
