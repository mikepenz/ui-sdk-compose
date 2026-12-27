package com.mikepenz.uisdk.core.platform

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AnnouncementsTest {
    private var now = 1000L
    private fun queue() = AnnouncementQueue({ now })

    @Test
    fun politeIsDefaultAndRegionsAreSeparate() {
        val q = queue()
        val a = q.announce("3 results")!!
        assertEquals(Politeness.Polite, a.politeness)
        q.announce("Error", Politeness.Assertive)
        assertEquals("3 results", q.current(Politeness.Polite))
        assertEquals("Error", q.current(Politeness.Assertive))
        assertEquals(listOf("Error", "3 results"), q.active().map { it.text })
    }

    @Test
    fun clearsAfterSevenSeconds() {
        val q = queue()
        val a = q.announce("hi")!!
        assertEquals(1000 + ANNOUNCE_CLEAR_DELAY.inWholeMilliseconds, a.expiresAt)
        now += 6999
        assertEquals("hi", q.current(Politeness.Polite))
        assertEquals(a.expiresAt, q.nextExpiry())
        now += 1
        assertEquals("", q.current(Politeness.Polite))
        assertNull(q.nextExpiry())
    }

    @Test
    fun dedupesIdenticalTextInSameRegion() {
        val q = queue()
        assertNotNull(q.announce("same"))
        assertNull(q.announce("same"))
        assertNull(q.announce("  same  "))
        assertNotNull(q.announce("same", Politeness.Assertive))
        assertNotNull(q.announce("other"))
        assertNotNull(q.announce("same")) // changed in between
    }

    @Test
    fun canRepeatAfterExpiry() {
        val q = queue()
        q.announce("x")
        now += ANNOUNCE_CLEAR_DELAY.inWholeMilliseconds
        assertNotNull(q.announce("x"))
    }

    @Test
    fun blankIsIgnored() {
        val q = queue()
        assertNull(q.announce("   "))
        assertNull(q.announce(""))
        assertTrue(q.active().isEmpty())
    }

    @Test
    fun idsAreUniqueAndIncreasing() {
        val q = queue()
        val a = q.announce("a")!!
        val b = q.announce("b")!!
        assertTrue(b.id > a.id)
    }

    @Test
    fun subscribersAndRevision() {
        val q = queue()
        var calls = 0
        val off = q.subscribe { calls++ }
        q.announce("a")
        assertEquals(1, calls)
        assertEquals(1, q.revision)
        q.announce("a")
        assertEquals(1, calls)
        q.clear()
        assertEquals(2, calls)
        q.clear() // already empty
        assertEquals(2, calls)
        off()
        q.announce("b")
        assertEquals(2, calls)
        assertEquals("b", q.current(Politeness.Polite))
    }

    @Test
    fun expiryNotifiesAndBumpsRevisionOnAccess() {
        val q = queue()
        var calls = 0
        q.subscribe { calls++ }
        q.announce("a")
        now += ANNOUNCE_CLEAR_DELAY.inWholeMilliseconds
        q.active()
        assertEquals(2, calls)
    }

    @Test
    fun monotonicClockMoves() {
        val a = monotonicMillis()
        assertTrue(monotonicMillis() >= a)
    }
}
