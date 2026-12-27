package com.mikepenz.uisdk.components.preferences

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.layer.ChangeReason

/** Why a [Preference] changed (ui-sdk reasons). */
public enum class PreferenceReason(override val id: String) : ChangeReason {
    /** [Preference.set] was called without a reason. */
    Imperative("imperative"),

    /** A press chose the value (the reason ui-sdk's Preferences page passes). */
    Press("press"),

    /** A toggle was pressed. */
    TogglePress("toggle-press"),

    /** A list item was chosen. */
    ItemPress("item-press"),

    /** Arrow keys moved through a list. */
    ListNavigation("list-navigation"),

    /** The first subscriber read back a different saved value. */
    Restore("restore"),

    /** The value changed in another storage instance (another tab or process). */
    StorageSync("storage-sync"),
}

/** The browser/system color scheme as seen by a [ColorSchemePreference]; [Unknown] before it is detected or where unsupported. */
public enum class SystemScheme(public val id: String) {
    /** Light. */
    Light("light"),

    /** Dark. */
    Dark("dark"),

    /** Not known yet. */
    Unknown("unknown"),
}

/**
 * The value of a preference. [system] and [resolved] are only set by a [ColorSchemePreference]: the system's scheme and the
 * choice resolved against it (`value` unless it is `"system"`).
 */
public data class PreferenceState(
    val value: String,
    val system: SystemScheme? = null,
    val resolved: SystemScheme? = null,
)

/**
 * Persists one preference as text (ui-sdk's `createLocalStorage` and friends). Common Compose has no web storage: implement it with
 * your settings library, or use [InMemoryPreferenceStorage] / [KeyValuePreferenceStorage].
 */
public interface PreferenceStorage {
    /** The saved text, or `null` when nothing is saved. */
    public fun read(): String?

    /** Saves [value]. */
    public fun write(value: String)

    /**
     * Calls [listener] when the saved text changed elsewhere (another tab, process or storage instance); returns the cancel
     * function. Storages that cannot tell may ignore it.
     */
    public fun subscribe(listener: () -> Unit): () -> Unit = { }
}

/** A [PreferenceStorage] in memory; [external] simulates a change made elsewhere. */
public class InMemoryPreferenceStorage(initial: String? = null) : PreferenceStorage {
    private var saved: String? = initial
    private val listeners = LinkedHashSet<() -> Unit>()

    /** How many times [write] ran (tests, diagnostics). */
    public var writes: Int = 0
        private set

    override fun read(): String? = saved

    override fun write(value: String) {
        saved = value
        writes++
    }

    override fun subscribe(listener: () -> Unit): () -> Unit {
        listeners += listener
        return { listeners -= listener }
    }

    /** Stores [value] as if another instance wrote it, and tells the subscribers. */
    public fun external(value: String?) {
        saved = value
        listeners.toList().forEach { it() }
    }
}

/** A [PreferenceStorage] over any key-value store: [get] and [set] for [key]. */
public class KeyValuePreferenceStorage(
    private val key: String,
    private val get: (String) -> String?,
    private val set: (String, String) -> Unit,
) : PreferenceStorage {
    override fun read(): String? = get(key)

    override fun write(value: String) {
        set(key, value)
    }
}

/**
 * A choice among [values] that persists and styles a subtree (ui-sdk `createPreference`): the chosen value is read by
 * [name] in a [Preferences] subtree. [defaultValue] must be one of [values]; creation throws otherwise.
 *
 * [onValueChange] runs before a change and may `cancel()` it. A saved value outside [values] is ignored. The first subscriber reads
 * the saved value back (reason `restore`); later storage changes arrive as `storage-sync`.
 */
public open class Preference(
    public val values: List<String>,
    public val defaultValue: String,
    public val name: String,
    private val storage: PreferenceStorage? = null,
    private val onValueChange: ((String, ChangeDetails<PreferenceReason>) -> Unit)? = null,
) {
    init {
        require(values.isNotEmpty()) { "a preference needs values" }
        require(defaultValue in values) { "defaultValue must be one of the values" }
    }

    private var current: String = defaultValue
    private var cached: PreferenceState? = null
    private var restored: Boolean = false
    private val listeners = LinkedHashSet<(PreferenceState) -> Unit>()
    private var stopStorage: (() -> Unit)? = null

    /** What the server and the first render show: the default value. */
    public open val initialState: PreferenceState get() = PreferenceState(defaultValue)

    /** Builds the public state for [value]. */
    protected open fun stateFor(value: String): PreferenceState = PreferenceState(value)

    /** Called with every state change, after the value was written. Subclasses add their own state here. */
    protected fun invalidate() {
        cached = null
    }

    /**
     * The current state; the same object until something changes. A saved value shows before any subscription, without
     * being adopted: the first subscriber still reads it back (reason `restore`).
     */
    public fun get(): PreferenceState = cached ?: stateFor(if (restored) current else saved() ?: current).also { cached = it }

    /** The current value (shorthand for `get().value`). */
    public val value: String get() = get().value

    private fun saved(): String? = storage?.read()?.takeIf { it in values }

    private fun restoreOnce(report: Boolean) {
        if (restored) return
        restored = true
        val saved = saved() ?: return
        if (saved == current) return
        cached = null // it may hold the saved value shown before the restore, which a canceled restore does not keep
        if (report) {
            apply(saved, PreferenceReason.Restore, ChangeSource.Programmatic, write = false)
        } else {
            current = saved
            cached = null
        }
    }

    private fun apply(next: String, reason: PreferenceReason, source: ChangeSource, write: Boolean): Boolean {
        if (next !in values || next == current) return false
        val details = ChangeDetails(reason, source)
        onValueChange?.invoke(next, details)
        if (details.canceled) return false
        current = next
        cached = null
        if (write) storage?.write(next)
        notifyListeners()
        return true
    }

    /**
     * Chooses [next]: only listed values are accepted; the saved value is updated. Returns `true` only when the value changed
     * (`false` when unlisted, the same, or canceled by `onValueChange`).
     */
    public fun set(next: String, reason: PreferenceReason = PreferenceReason.Imperative, source: ChangeSource = ChangeSource.Programmatic): Boolean {
        restoreOnce(report = false)
        return apply(next, reason, source, write = true)
    }

    private fun notifyListeners() {
        val state = get()
        listeners.toList().forEach { it(state) }
    }

    /** Tells every subscriber the state changed (a subclass changed something besides the value). */
    protected fun publish() {
        cached = null
        notifyListeners()
    }

    /** Subscribes [listener]; the first subscriber reads back the saved value and starts listening to the storage. Returns the unsubscribe function. */
    public fun subscribe(listener: (PreferenceState) -> Unit): () -> Unit {
        listeners += listener
        if (listeners.size == 1) {
            restoreOnce(report = true)
            stopStorage = storage?.subscribe {
                val saved = saved()
                if (saved != null) apply(saved, PreferenceReason.StorageSync, ChangeSource.Programmatic, write = false)
            }
            onSubscribed()
        }
        return {
            listeners -= listener
            if (listeners.isEmpty()) {
                stopStorage?.invoke()
                stopStorage = null
                onUnsubscribed()
            }
        }
    }

    /** Whether anything is subscribed. */
    protected val subscribed: Boolean get() = listeners.isNotEmpty()

    /** The first subscriber arrived. */
    protected open fun onSubscribed() {}

    /** The last subscriber left. */
    protected open fun onUnsubscribed() {}
}

/**
 * ui-sdk `createColorScheme`: a [Preference] with the fixed choices `"system"`, `"light"` and `"dark"` on the `data-color-scheme`
 * attribute, whose state also carries the [PreferenceState.system] scheme and what it [PreferenceState.resolved] to. Common Compose
 * cannot read `prefers-color-scheme`: feed it with [setSystem] (see `FollowSystemColorScheme`). [initial] is the scheme assumed
 * before that. [onSystemValueChange] runs on later changes while something subscribes.
 */
public class ColorSchemePreference(
    defaultValue: String = "system",
    initial: SystemScheme = SystemScheme.Unknown,
    storage: PreferenceStorage? = null,
    onValueChange: ((String, ChangeDetails<PreferenceReason>) -> Unit)? = null,
    private val onSystemValueChange: ((SystemScheme) -> Unit)? = null,
) : Preference(listOf("system", "light", "dark"), defaultValue, "color-scheme", storage, onValueChange) {
    private var system: SystemScheme = initial
    private val first: SystemScheme = initial

    override val initialState: PreferenceState get() = stateFor(defaultValue, first)

    override fun stateFor(value: String): PreferenceState = stateFor(value, system)

    private fun stateFor(value: String, scheme: SystemScheme): PreferenceState =
        PreferenceState(value, scheme, if (value == "system") scheme else SystemScheme.entries.first { it.id == value })

    /** The browser/system preference. */
    public val systemScheme: SystemScheme get() = system

    /** Reports the system's scheme (from `isSystemInDarkTheme()` or your platform API); `false` when unchanged. */
    public fun setSystem(scheme: SystemScheme): Boolean {
        if (scheme == system) return false
        system = scheme
        publish()
        if (subscribed && scheme != SystemScheme.Unknown) onSystemValueChange?.invoke(scheme)
        return true
    }
}
