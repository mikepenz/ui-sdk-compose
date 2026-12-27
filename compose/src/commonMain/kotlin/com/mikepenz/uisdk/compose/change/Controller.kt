package com.mikepenz.uisdk.compose.change

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.mikepenz.uisdk.core.change.Controller
import com.mikepenz.uisdk.core.change.createController

/** Creates and remembers a detached [Controller] the caller hands to a component (ui-sdk `createController`). */
@Composable
public fun <T : Any> rememberController(): Controller<T> = remember { createController() }

/**
 * Attaches [instance] to this controller while this call is in the composition and detaches it on leaving (or when
 * [instance] changes). Components call it with their imperative API object.
 */
@Composable
public fun <T : Any> Controller<T>.AttachEffect(instance: T) {
    DisposableEffect(this, instance) {
        val detach = attach(instance)
        onDispose(detach)
    }
}
