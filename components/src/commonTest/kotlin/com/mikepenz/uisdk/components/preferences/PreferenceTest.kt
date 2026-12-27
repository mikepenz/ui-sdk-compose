package com.mikepenz.uisdk.components.preferences

import com.mikepenz.uisdk.core.change.ChangeSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PreferenceTest {
    private fun view(
        storage: PreferenceStorage? = null,
        onChange: ((String, com.mikepenz.uisdk.core.change.ChangeDetails<PreferenceReason>) -> Unit)? = null,
    ) = Preference(listOf("list", "grid"), "list", "view", storage, onChange)

    @Test
    fun startsAtTheDefaultAndOnlyAcceptsListedValues() {
        val p = view()
        assertEquals("list", p.value)
        assertEquals(PreferenceState("list"), p.initialState)
        assertFalse(p.set("table"))
        assertFalse(p.set("list"))
        assertTrue(p.set("grid"))
        assertEquals("grid", p.get().value)
    }

    @Test
    fun creationValidatesTheDefaultAndTheValues() {
        assertFailsWith<IllegalArgumentException> { Preference(listOf("a"), "b", "x") }
        assertFailsWith<IllegalArgumentException> { Preference(emptyList(), "a", "x") }
    }

    @Test
    fun getReturnsTheSameObjectUntilTheValueChanges() {
        val p = view()
        val first = p.get()
        assertSame(first, p.get())
        p.set("grid")
        assertTrue(first !== p.get())
        assertSame(p.get(), p.get())
    }

    @Test
    fun onValueChangeRunsBeforeAndCancelKeepsTheValue() {
        val seen = mutableListOf<Pair<String, PreferenceReason>>()
        val storage = InMemoryPreferenceStorage()
        val p = view(storage) { v, d ->
            seen += v to d.reason
            if (v == "grid") d.cancel()
        }
        assertFalse(p.set("grid", PreferenceReason.Press))
        assertEquals("list", p.value)
        assertNull(storage.read())
        assertEquals(listOf("grid" to PreferenceReason.Press), seen)
    }

    @Test
    fun reportsTheSourceToo() {
        var source: ChangeSource? = null
        val p = view { _, d -> source = d.source }
        p.set("grid", PreferenceReason.Press, ChangeSource.Mouse)
        assertEquals(ChangeSource.Mouse, source)
    }

    @Test
    fun setSavesToStorage() {
        val storage = InMemoryPreferenceStorage()
        val p = view(storage)
        p.set("grid")
        assertEquals("grid", storage.read())
        assertEquals(1, storage.writes)
        p.set("grid")
        assertEquals(1, storage.writes)
    }

    @Test
    fun aSavedValueShowsBeforeAnySubscriptionAndAnUnlistedOneIsIgnored() {
        assertEquals("grid", view(InMemoryPreferenceStorage("grid")).value)
        assertEquals("list", view(InMemoryPreferenceStorage("table")).value)
    }

    @Test
    fun theFirstSubscriberReadsBackADifferentSavedValueWithRestore() {
        val storage = InMemoryPreferenceStorage("grid")
        val reasons = mutableListOf<PreferenceReason>()
        val p = view(storage) { _, d -> reasons += d.reason }
        val states = mutableListOf<PreferenceState>()
        p.subscribe { states += it }
        // Nothing to report: get() was not called before, so the restore happens now.
        assertEquals(listOf(PreferenceReason.Restore), reasons)
        assertEquals(listOf(PreferenceState("grid")), states)
    }

    @Test
    fun storageChangesElsewhereSyncWithStorageSync() {
        val storage = InMemoryPreferenceStorage()
        val reasons = mutableListOf<PreferenceReason>()
        val p = view(storage) { _, d -> reasons += d.reason }
        val states = mutableListOf<String>()
        val stop = p.subscribe { states += it.value }
        storage.external("grid")
        assertEquals(listOf("grid"), states)
        assertEquals(listOf(PreferenceReason.StorageSync), reasons)
        // Unlisted values and the same value are ignored.
        storage.external("table")
        storage.external("grid")
        assertEquals(listOf("grid"), states)
        stop()
        storage.external("list")
        assertEquals("grid", p.value)
    }

    @Test
    fun subscribersAreNotifiedOfSetsUntilTheyUnsubscribe() {
        val p = view()
        val a = mutableListOf<String>()
        val b = mutableListOf<String>()
        val stopA = p.subscribe { a += it.value }
        p.subscribe { b += it.value }
        p.set("grid")
        stopA()
        p.set("list")
        assertEquals(listOf("grid"), a)
        assertEquals(listOf("grid", "list"), b)
    }

    @Test
    fun keyValueStorageReadsAndWritesThroughTheCallbacks() {
        val store = mutableMapOf<String, String>()
        val storage = KeyValuePreferenceStorage("view", { store[it] }, { k, v -> store[k] = v })
        assertNull(storage.read())
        storage.write("grid")
        assertEquals("grid", store["view"])
        assertEquals("grid", storage.read())
        // The default subscribe does nothing and cancels cleanly.
        storage.subscribe { }()
    }

    // ---- color scheme ---------------------------------------------------------------------------------------

    @Test
    fun colorSchemeResolvesTheChoiceAgainstTheSystem() {
        val c = ColorSchemePreference(initial = SystemScheme.Dark)
        assertEquals("color-scheme", c.name)
        assertEquals(listOf("system", "light", "dark"), c.values)
        assertEquals(PreferenceState("system", SystemScheme.Dark, SystemScheme.Dark), c.get())
        c.set("light")
        assertEquals(PreferenceState("light", SystemScheme.Dark, SystemScheme.Light), c.get())
        c.set("dark")
        assertEquals(SystemScheme.Dark, c.get().resolved)
    }

    @Test
    fun colorSchemeStartsUnknownAndFollowsTheSystem() {
        val systems = mutableListOf<SystemScheme>()
        val c = ColorSchemePreference(onSystemValueChange = { systems += it })
        assertEquals(PreferenceState("system", SystemScheme.Unknown, SystemScheme.Unknown), c.initialState)
        val states = mutableListOf<PreferenceState>()
        val stop = c.subscribe { states += it }
        assertTrue(c.setSystem(SystemScheme.Light))
        assertFalse(c.setSystem(SystemScheme.Light))
        assertTrue(c.setSystem(SystemScheme.Dark))
        assertEquals(listOf(SystemScheme.Light, SystemScheme.Dark), systems)
        assertEquals(listOf(SystemScheme.Light, SystemScheme.Dark), states.map { it.resolved })
        // A fixed choice stays while the system changes.
        c.set("light")
        c.setSystem(SystemScheme.Light)
        c.setSystem(SystemScheme.Dark)
        assertEquals(SystemScheme.Light, c.get().resolved)
        assertEquals(SystemScheme.Dark, c.get().system)
        stop()
        // Not subscribed: the system callback stays silent.
        c.setSystem(SystemScheme.Light)
        assertEquals(listOf(SystemScheme.Light, SystemScheme.Dark, SystemScheme.Light, SystemScheme.Dark), systems.take(4))
        assertEquals(4, systems.size)
    }

    @Test
    fun colorSchemeInitialStateKeepsTheServerHint() {
        val c = ColorSchemePreference(defaultValue = "dark", initial = SystemScheme.Light)
        assertEquals(PreferenceState("dark", SystemScheme.Light, SystemScheme.Dark), c.initialState)
        c.setSystem(SystemScheme.Dark)
        // initialState does not move.
        assertEquals(SystemScheme.Light, c.initialState.system)
    }

    @Test
    fun colorSchemePersistsLikeAnyPreference() {
        val storage = InMemoryPreferenceStorage()
        val c = ColorSchemePreference(storage = storage)
        c.set("dark", PreferenceReason.TogglePress)
        assertEquals("dark", storage.read())
        assertEquals("dark", ColorSchemePreference(storage = storage).value)
        assertFalse(c.set("sepia"))
    }
}
