package com.mikepenz.uisdk.components.controlsupport

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine

/**
 * Runs [block] on the calling thread and returns its result, for suspend calls that finish without suspending, made from
 * the non-suspend lambdas of the test API. `runBlocking` does not exist on wasmJs.
 */
internal fun <T> runSynchronously(block: suspend () -> T): T {
    var result: Result<T>? = null
    block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
    return checkNotNull(result) { "the block suspended" }.getOrThrow()
}
