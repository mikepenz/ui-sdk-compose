package com.mikepenz.uisdk.core.list

import com.mikepenz.uisdk.core.focus.NavKey
import com.mikepenz.uisdk.core.focus.key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StickToBottomTest {
    @Test fun startsFollowingByDefault() {
        val s = createStickToBottom()
        assertEquals(StickToBottomSnapshot(following = true, atBottom = true, unseen = false), s.get())
        assertFalse(s.get().showJumpButton)
    }

    @Test fun followingScrollsToTheEndWhenContentGrows() {
        val s = createStickToBottom()
        assertEquals(500.0, s.onContentChange(viewport = 100.0, content = 600.0, offset = 0.0))
        assertNull(s.onContentChange(viewport = 100.0, content = 600.0, offset = 500.0))
        assertEquals(550.0, s.onContentChange(viewport = 100.0, content = 650.0, offset = 500.0))
        assertTrue(s.get().following)
    }

    @Test fun scrollingUpStopsFollowing() {
        val s = createStickToBottom()
        s.onContentChange(100.0, 600.0, 0.0)
        s.onScroll(500.0, 100.0, 600.0)
        assertTrue(s.get().following)
        s.onScroll(420.0, 100.0, 600.0)
        assertEquals(StickToBottomSnapshot(following = false, atBottom = false, unseen = false), s.get())
        assertTrue(s.get().showJumpButton)
    }

    @Test fun smallUpScrollWithinThresholdAlsoReleases() {
        val s = createStickToBottom(threshold = 24.0)
        s.onScroll(500.0, 100.0, 600.0)
        s.onScroll(490.0, 100.0, 600.0)
        assertFalse(s.get().following)
        assertTrue(s.get().atBottom)
    }

    @Test fun contentBelowWhileNotFollowingIsUnseen() {
        val s = createStickToBottom()
        s.onScroll(500.0, 100.0, 600.0)
        s.onScroll(300.0, 100.0, 600.0)
        assertNull(s.onContentChange(100.0, 700.0, 300.0))
        assertTrue(s.get().unseen)
        assertFalse(s.get().following)
        // reaching the end clears unseen and resumes following
        s.onScroll(600.0, 100.0, 700.0)
        assertEquals(StickToBottomSnapshot(following = true, atBottom = true, unseen = false), s.get())
    }

    @Test fun thresholdDecidesAtBottom() {
        val s = createStickToBottom(threshold = 48.0)
        s.onScroll(460.0, 100.0, 600.0) // 40px from the end
        assertTrue(s.get().atBottom)
        s.onScroll(500.0, 100.0, 700.0) // 100px from the end, scrolled down
        assertFalse(s.get().atBottom)
    }

    @Test fun wheelUpAndKeysReleaseBeforeTheNextRow() {
        val s = createStickToBottom()
        s.wheel(10.0)
        assertTrue(s.get().following)
        s.wheel(-10.0)
        assertFalse(s.get().following)
        val k = createStickToBottom()
        assertTrue(k.keydown(key(NavKey.ArrowUp)))
        assertFalse(k.get().following)
        for (up in listOf(NavKey.PageUp, NavKey.Home)) {
            val x = createStickToBottom()
            assertTrue(x.keydown(key(up)))
            assertFalse(x.get().following)
        }
        for (down in listOf(NavKey.ArrowDown, NavKey.PageDown, NavKey.End, NavKey.Enter)) {
            val x = createStickToBottom()
            assertFalse(x.keydown(key(down)))
            assertTrue(x.get().following)
        }
        assertFalse(createStickToBottom().keydown(key(NavKey.ArrowUp, prevented = true)))
    }

    @Test fun scrollToBottomResumesFollowing() {
        val s = createStickToBottom()
        s.release()
        assertFalse(s.get().following)
        assertEquals(500.0, s.scrollToBottom(viewport = 100.0, content = 600.0))
        assertEquals(StickToBottomSnapshot(true, true, false), s.get())
    }

    @Test fun releaseIsLikeScrollingUp() {
        val s = createStickToBottom()
        s.release()
        assertEquals(StickToBottomSnapshot(following = false, atBottom = true, unseen = false), s.get())
    }

    @Test fun initialFalseOpensWhereTheReaderIsAndFollowsAtTheEnd() {
        val s = createStickToBottom(initial = false)
        assertFalse(s.get().following)
        assertNull(s.onContentChange(100.0, 600.0, 200.0))
        s.onScroll(500.0, 100.0, 600.0)
        assertTrue(s.get().following)
    }

    @Test fun contentAddedAboveKeepsThePlace() {
        val s = createStickToBottom()
        s.onScroll(500.0, 100.0, 600.0)
        s.onScroll(300.0, 100.0, 600.0)
        assertEquals(380.0, s.onContentChange(100.0, 680.0, 300.0, addedAbove = 80.0))
        assertFalse(s.get().unseen)
    }

    @Test fun prependKeepsTheDistanceFromTheEnd() {
        val s = createStickToBottom()
        s.onScroll(500.0, 100.0, 600.0)
        s.onScroll(300.0, 100.0, 600.0) // 200 from the end
        s.prepend()
        assertEquals(480.0, s.onContentChange(100.0, 780.0, 300.0)) // 780 - 100 - 200
        assertFalse(s.get().unseen)
        s.prepend(50.0)
        assertEquals(630.0, s.onContentChange(100.0, 780.0, 480.0)) // 780 - 100 - 50
    }

    @Test fun listenersAndOnChangeSeeEveryChange() {
        val seen = mutableListOf<StickToBottomSnapshot>()
        val heard = mutableListOf<StickToBottomSnapshot>()
        val s = createStickToBottom(onChange = { seen.add(it) })
        val off = s.subscribe { heard.add(it) }
        s.release()
        s.release() // no change -> no event
        off()
        s.scrollToBottom(100.0, 600.0)
        assertEquals(2, seen.size)
        assertEquals(1, heard.size)
    }
}
