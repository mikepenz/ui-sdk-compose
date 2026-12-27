package com.mikepenz.uisdk.core.change

/** Mistakes the SDK notices at runtime (ui-sdk's development warnings). */
public object DevelopmentWarnings {
    /** Where warnings go; prints by default. Set it to `null` to silence them, as in a release build. */
    public var handler: ((String) -> Unit)? = { println("ui-sdk: $it") }

    /** Hands [message] to [handler]. */
    public fun warn(message: String) {
        handler?.invoke(message)
    }
}
