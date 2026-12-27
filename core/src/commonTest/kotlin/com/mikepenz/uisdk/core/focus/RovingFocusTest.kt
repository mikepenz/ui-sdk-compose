package com.mikepenz.uisdk.core.focus

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RovingFocusTest {
    private val items = listOf("a", "b", "c", "d")

    @Test fun verticalArrowsMove() {
        assertEquals("c", rovingTarget(items, "b", Down))
        assertEquals("a", rovingTarget(items, "b", Up))
        assertNull(rovingTarget(items, "b", Right))
        assertNull(rovingTarget(items, "b", Left))
    }

    @Test fun horizontalArrowsMoveAndRtlSwaps() {
        val h = RovingOrientation.Horizontal
        assertEquals("c", rovingTarget(items, "b", Right, h))
        assertEquals("a", rovingTarget(items, "b", Left, h))
        assertNull(rovingTarget(items, "b", Down, h))
        assertEquals("a", rovingTarget(items, "b", Right, h, rtl = true))
        assertEquals("c", rovingTarget(items, "b", Left, h, rtl = true))
    }

    @Test fun bothOrientationUsesAllArrows() {
        val both = RovingOrientation.Both
        assertEquals("c", rovingTarget(items, "b", Down, both))
        assertEquals("c", rovingTarget(items, "b", Right, both))
        assertEquals("a", rovingTarget(items, "b", Up, both))
        assertEquals("a", rovingTarget(items, "b", Left, both))
    }

    @Test fun homeEndAlwaysWork() {
        for (o in RovingOrientation.entries) {
            assertEquals("a", rovingTarget(items, "c", Home, o))
            assertEquals("d", rovingTarget(items, "b", End, o))
        }
    }

    @Test fun staysAtEndsWithoutLoopAndWrapsWithLoop() {
        assertEquals("d", rovingTarget(items, "d", Down))
        assertEquals("a", rovingTarget(items, "a", Up))
        assertEquals("a", rovingTarget(items, "d", Down, loop = true))
        assertEquals("d", rovingTarget(items, "a", Up, loop = true))
    }

    @Test fun modifiersAreLeftAlone() {
        assertNull(rovingTarget(items, "a", key(NavKey.ArrowDown, alt = true)))
        assertNull(rovingTarget(items, "a", key(NavKey.ArrowDown, ctrl = true)))
        assertNull(rovingTarget(items, "a", key(NavKey.Home, meta = true)))
        assertEquals("b", rovingTarget(items, "a", key(NavKey.ArrowDown, shift = true)))
    }

    @Test fun unknownFromLandsOnEnds() {
        assertEquals("a", rovingTarget(items, null, Down))
        assertEquals("d", rovingTarget(items, "zz", Up))
        assertNull(rovingTarget(emptyList<String>(), null, Down))
        assertNull(rovingTarget(items, "a", key(NavKey.Enter)))
    }

    @Test fun singleTabStopFollowsMoves() {
        val r = createRovingFocus({ items })
        assertEquals("a", r.tabStop())
        assertEquals(0, r.tabIndex("a"))
        assertEquals(-1, r.tabIndex("b"))
        val move = r.keydown(Down)!!
        assertEquals("b", move.key)
        assertEquals("a", move.from)
        assertEquals(0, r.tabIndex("b"))
        assertEquals(-1, r.tabIndex("a"))
        assertEquals("b", r.current)
    }

    @Test fun keydownReportsShiftAndFrom() {
        val moves = mutableListOf<RovingMove<String>>()
        val r = createRovingFocus({ items }, onMove = { moves.add(it) }, initial = "b")
        val m = r.keydown(key(NavKey.ArrowDown, shift = true))!!
        assertEquals("c", m.key)
        assertEquals("b", m.from)
        assertEquals(true, m.shift)
        assertEquals(1, moves.size)
        assertNull(r.keydown(key(NavKey.Enter)))
        assertNull(r.keydown(key(NavKey.ArrowDown, prevented = true)))
    }

    @Test fun disabledItemsAreReachableButNotPreferredForTheStop() {
        val r = createRovingFocus({ items }, disabled = { it == "a" || it == "b" })
        assertEquals("c", r.tabStop())
        assertEquals("d", r.keydown(Down, from = "c")!!.key)
        assertEquals("b", r.keydown(Up, from = "c")!!.key)
    }

    @Test fun allDisabledStillHasOneStop() {
        val r = createRovingFocus({ items }, disabled = { true })
        assertEquals("a", r.tabStop())
    }

    @Test fun disablingTheFocusedItemKeepsTheStop() {
        var off = false
        val r = createRovingFocus({ items }, disabled = { off && it == "b" }, initial = "b")
        off = true
        assertEquals("b", r.tabStop())
    }

    @Test fun focusableFilterSkipsItems() {
        val r = createRovingFocus({ items }, focusable = { it != "b" })
        assertEquals(listOf("a", "c", "d"), r.focusableItems())
        assertEquals("c", r.keydown(Down, from = "a")!!.key)
        r.focus("b")
        r.check()
        assertEquals("a", r.tabStop())
    }

    @Test fun preferredWinsWhenNotRemembering() {
        val r = createRovingFocus({ items }, remember = false, preferred = { "c" })
        assertEquals("c", r.tabStop())
        r.remember("a")
        assertEquals("c", r.tabStop())
        assertEquals("c", r.stopFor())
    }

    @Test fun rememberMovesTheStopWithoutFocus() {
        val r = createRovingFocus({ items })
        r.remember("c")
        assertEquals("c", r.tabStop())
    }

    @Test fun focusWithoutKeyUsesTheStop() {
        val r = createRovingFocus({ items }, initial = "c")
        assertEquals("c", r.focus())
        assertEquals("a", r.focus("a"))
        assertEquals("a", r.tabStop())
        assertNull(createRovingFocus({ emptyList<String>() }).focus())
    }

    @Test fun customMoveReplacesDefaults() {
        val r = createRovingFocus({ items }, move = { e, ctx -> if (e.key == NavKey.ArrowRight) ctx.items.last() else null })
        assertEquals("d", r.keydown(Right, from = "a")!!.key)
        assertNull(r.keydown(Down, from = "a"))
        // Alt never reaches move
        assertNull(r.keydown(key(NavKey.ArrowRight, alt = true), from = "a"))
    }

    @Test fun rtlProviderIsHonoured() {
        val r = createRovingFocus({ items }, orientation = RovingOrientation.Horizontal, rtl = { true }, initial = "b")
        assertEquals("a", r.keydown(Right)!!.key)
    }
}

class RovingFocusPeekTest {
    private val keys = listOf("a", "b", "c", "d")

    @Test fun peekDoesNotMoveTheStopOrCallOnMove() {
        var moves = 0
        val r = createRovingFocus({ keys }, onMove = { moves++ })
        r.focus("a")
        val m = r.peek(Down)
        assertEquals("b", m?.key)
        assertEquals("a", r.current)
        assertEquals(0, moves)
        r.commit(m!!)
        assertEquals("b", r.current)
        assertEquals(1, moves)
    }

    @Test fun peekSkipsItemsButKeepsTheOrigin() {
        val r = createRovingFocus({ keys })
        r.focus("a")
        assertEquals("c", r.peek(Down, skip = { it == "b" })?.key)
        assertEquals("c", r.peek(End, skip = { it == "d" })?.key)
        assertEquals("b", r.peek(Home, from = "b", skip = { it == "a" })?.key)
        assertEquals("b", r.peek(Up, from = "b", skip = { it == "a" })?.key, "origin stays, no previous candidate")
    }

    @Test fun peekReturnsNullForNonMovementKeys() {
        val r = createRovingFocus({ keys })
        assertEquals(null, r.peek(key(NavKey.Enter)))
        assertEquals(null, r.peek(key(NavKey.ArrowDown, alt = true)))
    }

    @Test fun keydownStillMovesAndCommits() {
        val r = createRovingFocus({ keys })
        r.focus("a")
        assertEquals("b", r.keydown(Down)?.key)
        assertEquals("b", r.current)
    }
}
