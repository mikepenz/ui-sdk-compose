package com.mikepenz.uisdk.compose.change

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.change.Commit
import com.mikepenz.uisdk.core.change.CommitDetails
import com.mikepenz.uisdk.core.change.createCommit

/**
 * Creates a [Commit] reporting the end of an interaction to [onCommit] (ui-sdk `createCommit`). The returned instance is
 * stable across recompositions and always invokes the latest [onCommit] lambda. Commits never write state.
 */
@Composable
public fun <T, R : Any> rememberCommit(
    onCommit: ((T, CommitDetails<R>) -> Unit)?,
    sourceResolver: () -> ChangeSource = { ChangeSource.Programmatic },
): Commit<T, R> {
    val commit = remember { createCommit(onCommit, sourceResolver) }
    SideEffect { commit.onCommit = onCommit }
    return commit
}
