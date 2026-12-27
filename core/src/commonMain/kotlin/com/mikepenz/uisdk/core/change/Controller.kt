package com.mikepenz.uisdk.core.change

/**
 * A handle exposing the imperative API [T] of a component to its owner (ui-sdk `createController`).
 *
 * Until a component [attach]es, [call] does nothing and returns `null`.
 */
public class Controller<T : Any> {
    /** The attached target, or `null` while detached. */
    public var target: T? = null
        private set

    /** Whether a target is attached. */
    public val isAttached: Boolean get() = target != null

    /**
     * Attaches [instance] and returns a function that detaches it again. Detaching is a no-op if a different instance
     * was attached in the meantime.
     */
    public fun attach(instance: T): () -> Unit {
        change(instance)
        return { if (target === instance) change(null) }
    }

    /** Detaches the current target. */
    public fun detach() {
        change(null)
    }

    private val listeners = mutableListOf<() -> Unit>()

    /** Calls [listener] after every change of [target], until the returned function is called. */
    public fun onTargetChange(listener: () -> Unit): () -> Unit {
        listeners += listener
        return { val _ = listeners.remove(listener) }
    }

    private fun change(next: T?) {
        target = next
        listeners.toList().forEach { it() }
    }

    /** Runs [block] on the attached target; returns `null` without running it when detached. */
    public fun <V> call(block: (T) -> V): V? = target?.let(block)
}

/** Creates a detached [Controller] (ui-sdk `createController`). */
public fun <T : Any> createController(): Controller<T> = Controller()
