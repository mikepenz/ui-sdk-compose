package com.mikepenz.uisdk.core.move

import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import com.mikepenz.uisdk.core.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpansTest {
    private val said = mutableListOf<String>()
    private val commits = mutableListOf<Pair<List<SimpleSpan>, SpansChange>>()
    private var accept = true
    private var counter = 0

    // Tracks run across (axis X): 9:00..17:00 in minutes from midnight over 800px; two rows 100px high.
    private val atlas = Rect(0.0, 0.0, 800.0, 100.0)
    private val borealis = Rect(0.0, 100.0, 800.0, 200.0)

    private fun px(minutes: Double) = (minutes - 540.0) * 800.0 / 480.0

    private fun state(
        initial: List<SimpleSpan> = listOf(SimpleSpan("standup", "atlas", 600.0, 660.0)),
        overlap: Boolean = true,
        step: Double = 30.0,
        axis: SpansAxis = SpansAxis.X,
        create: Boolean = true,
        size: Double? = null,
        minSize: Double? = null,
        maxSize: Double? = null,
        disabled: (SimpleSpan) -> Boolean = { false },
        tracks: (() -> List<String>)? = null,
        rtl: Boolean = false,
    ) = SpansState(
        initial,
        SpansOptions(
            adapter = SimpleSpanAdapter,
            set = { v, c -> commits += v to c; accept },
            min = { 540.0 }, max = { 1020.0 }, step = { step }, axis = axis, overlap = overlap,
            create = if (create) { track, s, e -> SimpleSpan("new-${counter++}", track, s, e) } else null,
            size = { size }, minSize = minSize?.let { v -> { v } }, maxSize = maxSize?.let { v -> { v } },
            disabled = disabled, tracks = tracks, announce = { said += it }, rtl = { rtl },
            label = { "${it.id} on ${it.track}" },
        ),
    ).also {
        it.bindTrack("atlas", atlas)
        it.bindTrack("borealis", borealis)
    }

    @Test
    fun valueAtConvertsPointerPositionsAndSnapsToTheStep() {
        val s = state()
        assertEquals(540.0, s.valueAt("atlas", 0.0, 10.0))
        assertEquals(780.0, s.valueAt("atlas", 400.0, 10.0))
        assertEquals(600.0, s.valueAt("atlas", px(612.0), 10.0))
        assertEquals(630.0, s.valueAt("atlas", px(616.0), 10.0))
        assertEquals(1020.0, s.valueAt("atlas", 5000.0, 10.0))
        assertEquals(540.0, s.valueAt("atlas", -50.0, 10.0))
        assertNull(s.valueAt("ghost", 0.0, 0.0))
    }

    @Test
    fun valueAtOnAVerticalAxisUsesY() {
        val s = state(axis = SpansAxis.Y)
        s.bindTrack("mon", Rect(0.0, 0.0, 100.0, 480.0))
        assertEquals(780.0, s.valueAt("mon", 50.0, 240.0))
    }

    @Test
    fun draggingAcrossEmptyTrackDrawsASpanOnDrop() {
        val s = state()
        val d = assertNotNull(s.trackPointerDown(ptr(px(690.0), 10.0), "atlas"))
        d.move(ptr(px(690.0) + 2.0, 10.0))
        assertNull(s.draft)
        d.move(ptr(px(780.0), 10.0))
        assertEquals(SpanAction.Draw, s.action("new-0"))
        assertEquals(SimpleSpan("new-0", "atlas", 690.0, 780.0), s.spans().last())
        assertEquals(1, s.spans.size)
        d.up(ptr(px(780.0), 10.0))
        assertEquals(2, s.spans.size)
        val (list, change) = commits.single()
        assertEquals(SimpleSpan("new-0", "atlas", 690.0, 780.0), list.last())
        assertEquals(SpanAction.Draw, change.action)
        assertEquals(SpansReason.Drag, change.details.reason)
        assertEquals("Added new-0 on atlas.", said.single())
    }

    @Test
    fun draggingBackwardsDrawsFromTheEarlierEnd() {
        val s = state()
        val d = assertNotNull(s.trackPointerDown(ptr(px(780.0), 10.0), "atlas"))
        d.move(ptr(px(690.0), 10.0))
        d.up(ptr(px(690.0), 10.0))
        assertEquals(SimpleSpan("new-0", "atlas", 690.0, 780.0), s.spans.last())
    }

    @Test
    fun aClickDrawsASpanOfTheConfiguredSizeAndOtherwiseNothing() {
        val sized = state(size = 60.0)
        val d = assertNotNull(sized.trackPointerDown(ptr(px(720.0), 10.0), "atlas"))
        d.up(ptr(px(720.0), 10.0))
        assertEquals(SimpleSpan("new-0", "atlas", 720.0, 780.0), sized.spans.last())
        val plain = state()
        val c = assertNotNull(plain.trackPointerDown(ptr(px(720.0), 10.0), "atlas"))
        c.up(ptr(px(720.0), 10.0))
        assertEquals(1, plain.spans.size)
    }

    @Test
    fun withoutCreateNothingIsDrawn() {
        val s = state(create = false)
        assertNull(s.trackPointerDown(ptr(0.0, 0.0), "atlas"))
        assertNull(state().trackPointerDown(ptr(0.0, 0.0, button = 1), "atlas"))
        assertNull(state().trackPointerDown(ptr(0.0, 0.0), "ghost"))
    }

    @Test
    fun drawnSpansRespectMinAndMaxSize() {
        val s = state(minSize = 60.0, maxSize = 120.0)
        val d = assertNotNull(s.trackPointerDown(ptr(px(600.0), 10.0), "atlas"))
        d.move(ptr(px(610.0), 10.0)) // dragged 10 minutes: raised to the minimum
        assertEquals(SimpleSpan("new-0", "atlas", 600.0, 660.0), s.spans().last())
        d.move(ptr(px(900.0), 10.0))
        assertEquals(SimpleSpan("new-0", "atlas", 600.0, 720.0), s.spans().last())
        d.escape()
        assertNull(s.draft)
        assertEquals(1, s.spans.size)
        assertTrue(said.last().startsWith("Canceled."))
    }

    @Test
    fun movingASpanKeepsItsLengthAndCanChangeTrack() {
        val s = state()
        val d = assertNotNull(s.spanPointerDown(ptr(px(630.0), 10.0), "standup"))
        d.move(ptr(px(750.0), 10.0))
        assertEquals(SpanAction.Move, s.action("standup"))
        assertEquals(SimpleSpan("standup", "atlas", 720.0, 780.0), s.spans().single())
        d.move(ptr(px(750.0), 150.0))
        assertEquals("borealis", s.spans().single().track)
        d.up(ptr(px(750.0), 150.0))
        assertEquals(SimpleSpan("standup", "borealis", 720.0, 780.0), s.spans.single())
        assertEquals(SpanAction.Move, commits.single().second.action)
        assertEquals("Moved standup on borealis.", said.single())
        assertEquals(listOf("standup"), s.spansOn("borealis").map { it.id })
        assertTrue(s.spansOn("atlas").isEmpty())
    }

    @Test
    fun movingStaysInsideTheTrack() {
        val s = state()
        val d = assertNotNull(s.spanPointerDown(ptr(px(630.0), 10.0), "standup"))
        d.move(ptr(px(5000.0), 10.0))
        assertEquals(SimpleSpan("standup", "atlas", 960.0, 1020.0), s.spans().single())
        d.move(ptr(px(-5000.0), 10.0))
        assertEquals(SimpleSpan("standup", "atlas", 540.0, 600.0), s.spans().single())
    }

    @Test
    fun pullingAnEdgeChangesWhereItStartsOrEnds() {
        val s = state()
        val end = assertNotNull(s.spanPointerDown(ptr(px(660.0), 10.0), "standup", SpanEdge.End))
        end.move(ptr(px(720.0), 10.0))
        assertEquals(SpanAction.Resize, s.action("standup"))
        end.up(ptr(px(720.0), 10.0))
        assertEquals(SimpleSpan("standup", "atlas", 600.0, 720.0), s.spans.single())
        assertEquals("Resized standup on atlas.", said.single())
        val start = assertNotNull(s.spanPointerDown(ptr(px(600.0), 10.0), "standup", SpanEdge.Start))
        start.move(ptr(px(900.0), 10.0)) // cannot pass the end minus one step
        assertEquals(690.0, s.spans().single().start)
        start.move(ptr(px(0.0), 10.0))
        assertEquals(540.0, s.spans().single().start)
    }

    @Test
    fun edgesRespectMinAndMaxSize() {
        val s = state(minSize = 60.0, maxSize = 90.0)
        val end = assertNotNull(s.spanPointerDown(ptr(px(660.0), 10.0), "standup", SpanEdge.End))
        end.move(ptr(px(1000.0), 10.0))
        assertEquals(690.0, s.spans().single().end)
        end.move(ptr(px(600.0), 10.0))
        assertEquals(660.0, s.spans().single().end)
    }

    @Test
    fun noOverlapStopsADragWhereItWouldRunIntoANeighbour() {
        val s = state(
            listOf(SimpleSpan("a", "atlas", 600.0, 660.0), SimpleSpan("b", "atlas", 720.0, 780.0)),
            overlap = false,
        )
        val d = assertNotNull(s.spanPointerDown(ptr(px(630.0), 10.0), "a"))
        d.move(ptr(px(750.0), 10.0))
        assertEquals(SimpleSpan("a", "atlas", 660.0, 720.0), s.spans().first { it.id == "a" }) // stopped against b
        d.move(ptr(px(690.0), 10.0))
        assertEquals(SimpleSpan("a", "atlas", 660.0, 720.0), s.spans().first { it.id == "a" })
        val end = assertNotNull(s.spanPointerDown(ptr(px(660.0), 10.0), "a", SpanEdge.End))
        end.move(ptr(px(900.0), 10.0))
        assertEquals(720.0, s.spans().first { it.id == "a" }.end)
    }

    @Test
    fun noOverlapDrawingStopsAtNeighboursAndCannotStartInsideOne() {
        val s = state(listOf(SimpleSpan("b", "atlas", 720.0, 780.0)), overlap = false)
        val d = assertNotNull(s.trackPointerDown(ptr(px(600.0), 10.0), "atlas"))
        d.move(ptr(px(900.0), 10.0))
        assertEquals(SimpleSpan("new-0", "atlas", 600.0, 720.0), s.spans().last())
        val inside = assertNotNull(s.trackPointerDown(ptr(px(750.0), 10.0), "atlas"))
        inside.move(ptr(px(800.0), 10.0))
        assertTrue(s.spans().none { it.id == "new-1" })
    }

    @Test
    fun isSpanFreeAndStackSpans() {
        val spans = listOf(
            SimpleSpan("a", "t", 0.0, 10.0), SimpleSpan("b", "t", 5.0, 15.0), SimpleSpan("c", "t", 10.0, 20.0),
            SimpleSpan("d", "t", 30.0, 40.0), SimpleSpan("e", "u", 0.0, 100.0),
        )
        assertTrue(isSpanFree(spans, SimpleSpan("x", "t", 20.0, 30.0)))
        assertFalse(isSpanFree(spans, SimpleSpan("x", "t", 19.0, 31.0)))
        assertTrue(isSpanFree(spans, SimpleSpan("x", "v", 0.0, 100.0)))
        assertTrue(isSpanFree(spans, SimpleSpan("d", "t", 30.0, 40.0)), "a span doesn't collide with itself")
        val lanes = stackSpans(spans)
        assertEquals(SpanLane(0, 2), lanes["a"])
        assertEquals(SpanLane(1, 2), lanes["b"])
        assertEquals(SpanLane(0, 2), lanes["c"])
        assertEquals(SpanLane(0, 1), lanes["d"])
        assertEquals(SpanLane(0, 1), lanes["e"])
    }

    // ---- keyboard & code --------------------------------------------------------------------------------------

    @Test
    fun leftAndRightMoveTheSpanOneStepAndShiftMovesItsEnd() {
        val s = state()
        assertTrue(s.keydown(key("ArrowRight"), "standup"))
        assertEquals(SimpleSpan("standup", "atlas", 630.0, 690.0), s.spans.single())
        assertEquals(SpansReason.MoveKey, commits.last().second.details.reason)
        assertEquals(ChangeSource.Keyboard, commits.last().second.details.source)
        assertEquals(SpanAction.Move, commits.last().second.action)
        s.keydown(key("ArrowLeft"), "standup")
        s.keydown(key("ArrowLeft"), "standup")
        assertEquals(570.0, s.spans.single().start)
        s.keydown(key("ArrowRight", shift = true), "standup")
        assertEquals(SimpleSpan("standup", "atlas", 570.0, 660.0), s.spans.single())
        assertEquals(SpanAction.Resize, commits.last().second.action)
        s.keydown(key("ArrowLeft", shift = true), "standup")
        s.keydown(key("ArrowLeft", shift = true), "standup") // cannot go below one step
        assertEquals(30.0, s.spans.single().end - s.spans.single().start)
    }

    @Test
    fun rtlSwapsLeftAndRightOnHorizontalTracks() {
        val s = state(rtl = true)
        s.keydown(key("ArrowLeft"), "standup")
        assertEquals(630.0, s.spans.single().start)
    }

    @Test
    fun upAndDownChangeTracksFollowingTheirOrderAndStayPutAtTheEnds() {
        val s = state(tracks = { listOf("atlas", "borealis") })
        assertTrue(s.keydown(key("ArrowDown"), "standup"))
        assertEquals("borealis", s.spans.single().track)
        assertTrue(s.keydown(key("ArrowDown"), "standup"))
        assertEquals("borealis", s.spans.single().track)
        s.keydown(key("ArrowUp"), "standup")
        assertEquals("atlas", s.spans.single().track)
        val boundOrder = state()
        boundOrder.keydown(key("ArrowDown"), "standup")
        assertEquals("borealis", boundOrder.spans.single().track)
    }

    @Test
    fun verticalTracksSwapTheArrows() {
        val s = state(axis = SpansAxis.Y, tracks = { listOf("mon", "tue") }, initial = listOf(SimpleSpan("x", "mon", 600.0, 660.0)))
        s.keydown(key("ArrowDown"), "x")
        assertEquals(630.0, s.spans.single().start)
        s.keydown(key("ArrowRight"), "x")
        assertEquals("tue", s.spans.single().track)
        s.keydown(key("ArrowDown", shift = true), "x")
        assertEquals(720.0, s.spans.single().end)
    }

    @Test
    fun deleteAndBackspaceRemove() {
        val s = state()
        assertTrue(s.keydown(key("Delete"), "standup"))
        assertTrue(s.spans.isEmpty())
        assertEquals(SpanAction.Delete, commits.single().second.action)
        assertEquals(SpansReason.RemovePress, commits.single().second.details.reason)
        assertEquals("Removed standup on atlas.", said.single())
        val b = state()
        assertTrue(b.keydown(key("Backspace"), "standup"))
    }

    @Test
    fun keysAreIgnoredForDisabledSpansModifiersAndUnknownKeys() {
        val locked = state(disabled = { true })
        assertFalse(locked.keydown(key("ArrowRight"), "standup"))
        assertFalse(locked.keydown(key("Delete"), "standup"))
        assertNull(locked.spanPointerDown(ptr(0.0, 0.0), "standup"))
        val s = state()
        assertFalse(s.keydown(key("ArrowRight", ctrl = true), "standup"))
        assertFalse(s.keydown(key("x"), "standup"))
        assertFalse(s.keydown(key("ArrowRight"), "ghost"))
        assertTrue(commits.isEmpty())
    }

    @Test
    fun keyboardMovesStayInsideTheTrackAndHonorNoOverlap() {
        val s = state(listOf(SimpleSpan("a", "atlas", 960.0, 1020.0), SimpleSpan("b", "atlas", 600.0, 660.0)), overlap = false)
        s.keydown(key("ArrowRight"), "a")
        assertEquals(960.0, s.spans.first { it.id == "a" }.start)
        s.keydown(key("ArrowLeft"), "b")
        s.keydown(key("ArrowLeft"), "b")
        assertEquals(540.0, s.spans.first { it.id == "b" }.start)
        s.keydown(key("ArrowLeft"), "b")
        assertEquals(540.0, s.spans.first { it.id == "b" }.start)
    }

    @Test
    fun updateFollowsTheSameRulesAsADrag() {
        val s = state(listOf(SimpleSpan("a", "atlas", 600.0, 660.0), SimpleSpan("b", "atlas", 720.0, 780.0)), overlap = false, minSize = 30.0)
        assertTrue(s.update("a", SpanPatch(end = 690.0)))
        assertEquals(SpanAction.Resize, commits.last().second.action)
        assertEquals(SpansReason.Imperative, commits.last().second.details.reason)
        assertFalse(s.update("a", SpanPatch(end = 750.0))) // would overlap b
        assertFalse(s.update("a", SpanPatch(start = 500.0))) // before the track
        assertFalse(s.update("a", SpanPatch(start = 685.0))) // shorter than minSize
        assertTrue(s.update("a", SpanPatch(start = 630.0, end = 720.0)))
        assertTrue(s.update("a", SpanPatch(track = "borealis")))
        assertFalse(s.update("a", SpanPatch()))
        assertFalse(s.update("ghost", SpanPatch(start = 1.0)))
        assertEquals(SpanAction.Move, commits.last().second.action)
    }

    @Test
    fun updateIgnoresDisabledAndMaxSizeApplies() {
        val s = state(disabled = { true }, maxSize = 120.0)
        assertTrue(s.update("standup", SpanPatch(start = 570.0)))
        assertFalse(s.update("standup", SpanPatch(end = 900.0)))
    }

    @Test
    fun removeFromCodeAndRefusal() {
        val s = state()
        assertTrue(s.remove("standup"))
        assertFalse(s.remove("standup"))
        assertEquals(SpansReason.Imperative, commits.single().second.details.reason)
        accept = false
        val t = state()
        assertFalse(t.remove("standup"))
        assertEquals(1, t.spans.size)
    }

    @Test
    fun cancelPutsTheDraggedSpanBack() {
        val s = state()
        val d = assertNotNull(s.spanPointerDown(ptr(px(630.0), 10.0), "standup"))
        d.move(ptr(px(750.0), 10.0))
        s.cancel()
        assertNull(s.draft)
        assertEquals(600.0, s.spans().single().start)
        assertTrue(said.single().startsWith("Canceled."))
        assertTrue(commits.isEmpty())
    }

    @Test
    fun defaultLabelNamesTrackAndRangeAndMessageFactories() {
        val s = SpansState(
            listOf(SimpleSpan("a", "atlas", 570.0, 600.0)),
            SpansOptions(adapter = SimpleSpanAdapter, set = { _, _ -> true }, announce = { said += it }),
        )
        s.remove("a")
        assertEquals("Removed atlas, 570 to 600.", said.single())
        assertEquals("Added X.", spansMessage(SpansMessage(SpansMessageType.Draw, 1, "X")))
        assertEquals("Moved X.", spansMessage(SpansMessage(SpansMessageType.Move, 1, "X")))
        assertEquals("Resized X.", spansMessage(SpansMessage(SpansMessageType.Resize, 1, "X")))
        assertNotNull(createSpans(emptyList<SimpleSpan>(), SpansOptions(SimpleSpanAdapter, { _, _ -> true })))
        s.updateSpans(emptyList())
        s.unbindTrack("atlas")
        s.dispose()
    }

    @Test
    fun aRefusedDragGoesBack() {
        accept = false
        val s = state()
        val d = assertNotNull(s.spanPointerDown(ptr(px(630.0), 10.0), "standup"))
        d.move(ptr(px(750.0), 10.0))
        d.up(ptr(px(750.0), 10.0))
        assertEquals(600.0, s.spans.single().start)
        assertNull(s.draft)
    }

    @Test
    fun aDragFollowsTracksThatScrollUnderThePointer() {
        val s = state()
        val d = assertNotNull(s.spanPointerDown(ptr(px(630.0), 10.0), "standup"))
        d.move(ptr(px(630.0) + 4.0, 10.0))

        s.shiftTracks(50.0, 0.0)
        s.retarget()

        // 50px of scrolling is 30 minutes: the pointer stands still, the span moves on.
        assertEquals(630.0, s.draft?.span?.start)
    }
}
