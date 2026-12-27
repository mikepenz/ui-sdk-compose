package com.mikepenz.uisdk.core.viewport

import com.mikepenz.uisdk.core.change.ChangeDetails
import com.mikepenz.uisdk.core.change.ChangeSource
import com.mikepenz.uisdk.core.drag.key
import com.mikepenz.uisdk.core.drag.ptr
import com.mikepenz.uisdk.core.geometry.Point
import com.mikepenz.uisdk.core.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConnectTest {
    private val said = mutableListOf<String>()
    private val made = mutableListOf<Triple<String, String, ChangeDetails<ConnectReason>>>()
    private var accept = true

    // Ports are 20x20 squares: prompt:out at (0,0), answer:in at (200,0), other:in at (200,100), other:out at (0, 100)
    private val ports = mapOf(
        "prompt:out" to Rect(0.0, 0.0, 20.0, 20.0),
        "answer:in" to Rect(200.0, 0.0, 220.0, 20.0),
        "other:in" to Rect(200.0, 100.0, 220.0, 120.0),
        "other:out" to Rect(0.0, 100.0, 20.0, 120.0),
    )

    private fun connect(
        radius: Double = 28.0,
        canConnect: (String, String) -> Boolean = { f, t -> f.endsWith(":out") && t.endsWith(":in") },
        point: (Double, Double) -> Point = { x, y -> Point(x, y) },
    ) = ConnectState(
        ConnectOptions(
            connect = { f, t, d -> made += Triple(f, t, d); accept },
            ports = { ports },
            canConnect = canConnect, radius = { radius }, point = point,
            label = { it.substringBefore(':').replaceFirstChar { c -> c.uppercase() } },
            announce = { said += it },
        ),
    )

    @Test
    fun pressingAPortStartsALooseLineAtOnce() {
        val c = connect()
        assertFalse(c.active())
        assertNotNull(c.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        assertTrue(c.active())
        assertEquals(ConnectDraft("prompt:out", null, 10.0, 10.0, keyboard = false), c.draft)
    }

    @Test
    fun nearAPortThatCanTakeItTheLooseEndSnapsAndLettingGoConnects() {
        val c = connect()
        val d = assertNotNull(c.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        d.move(ptr(120.0, 40.0))
        assertNull(c.draft?.to)
        assertEquals(120.0, c.draft?.x)
        d.move(ptr(190.0, 25.0)) // within 28 of answer:in's middle (210,10)
        assertEquals("answer:in", c.draft?.to)
        d.up(ptr(190.0, 25.0))
        assertEquals("prompt:out", made.single().first)
        assertEquals("answer:in", made.single().second)
        assertEquals(ConnectReason.Drag, made.single().third.reason)
        assertEquals(ChangeSource.Mouse, made.single().third.source)
        assertNull(c.draft)
        assertEquals("Connected Prompt to Answer.", said.single())
    }

    @Test
    fun lettingGoAwayFromEveryPortConnectsNothing() {
        val c = connect()
        val d = assertNotNull(c.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        d.move(ptr(120.0, 60.0))
        d.up(ptr(120.0, 60.0))
        assertTrue(made.isEmpty())
        assertNull(c.draft)
    }

    @Test
    fun portsThatCannotTakeTheLineNeverSnapAndAPortNeverConnectsToItself() {
        val c = connect()
        val d = assertNotNull(c.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        d.move(ptr(10.0, 105.0)) // right over other:out, an output: cannot take it
        assertNull(c.draft?.to)
        d.move(ptr(12.0, 12.0)) // over itself
        assertNull(c.draft?.to)
        val any = connect(canConnect = { _, _ -> true })
        val e = assertNotNull(any.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        e.move(ptr(12.0, 12.0))
        assertNull(any.draft?.to)
        e.move(ptr(14.0, 105.0))
        assertEquals("other:out", any.draft?.to)
    }

    @Test
    fun theNearestPortWithinTheRadiusWins() {
        val c = connect(radius = 200.0)
        val d = assertNotNull(c.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        d.move(ptr(210.0, 70.0))
        assertEquals("other:in", c.draft?.to) // (210,110) is 40 away, (210,10) is 60 away
        val narrow = connect(radius = 10.0)
        val e = assertNotNull(narrow.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        e.move(ptr(190.0, 10.0))
        assertNull(narrow.draft?.to)
    }

    @Test
    fun escapeDuringADragLetsGoWithoutConnecting() {
        val c = connect()
        val d = assertNotNull(c.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        d.move(ptr(205.0, 10.0))
        assertTrue(d.escape())
        assertNull(c.draft)
        assertTrue(made.isEmpty())
        assertTrue(said.isEmpty())
    }

    @Test
    fun theLooseEndUsesThePointFunctionForCanvasUnits() {
        val c = connect(point = { x, y -> Point(x / 2, y / 2) })
        val d = assertNotNull(c.pointerDown(ptr(20.0, 20.0), "prompt:out"))
        d.move(ptr(100.0, 60.0))
        assertEquals(50.0, c.draft?.x)
        assertEquals(30.0, c.draft?.y)
    }

    @Test
    fun rolesStyleThePortsWhileALineIsDrawn() {
        val c = connect()
        assertNull(c.role("prompt:out"))
        val d = assertNotNull(c.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        assertEquals(PortRole.Source, c.role("prompt:out"))
        assertEquals(PortRole.Candidate, c.role("answer:in"))
        assertEquals(PortRole.Candidate, c.role("other:in"))
        assertNull(c.role("other:out"))
        d.move(ptr(205.0, 10.0))
        assertEquals(PortRole.Target, c.role("answer:in"))
        assertEquals(PortRole.Candidate, c.role("other:in"))
    }

    @Test
    fun portsAreMeasuredOnceWhenTheDragStarts() {
        var calls = 0
        val c = ConnectState(ConnectOptions(connect = { _, _, _ -> true }, ports = { calls++; ports }))
        val d = assertNotNull(c.pointerDown(ptr(10.0, 10.0), "prompt:out"))
        d.move(ptr(50.0, 50.0))
        d.move(ptr(60.0, 60.0))
        assertEquals(1, calls)
        assertNull(c.pointerDown(ptr(0.0, 0.0, button = 2), "prompt:out"))
    }

    // ---- keyboard ---------------------------------------------------------------------------------------------

    @Test
    fun startAnnouncesAndArrowsChooseTheNearestPortInTheirDirection() {
        val c = connect()
        assertTrue(c.start("prompt:out"))
        assertEquals("Connecting from Prompt. Arrows choose a port, Enter connects, Escape cancels.", said.single())
        assertTrue(c.draft!!.keyboard)
        assertTrue(c.keydown(key("ArrowRight")))
        assertEquals("answer:in", c.draft?.to)
        assertEquals("To Answer.", said.last())
        assertEquals(210.0, c.draft?.x)
        assertTrue(c.keydown(key("ArrowDown")))
        assertEquals("other:in", c.draft?.to)
        assertTrue(c.keydown(key("ArrowUp")))
        assertEquals("answer:in", c.draft?.to)
        assertTrue(c.keydown(key("ArrowLeft"))) // nothing further left that can take it
        assertEquals("answer:in", c.draft?.to)
    }

    @Test
    fun enterOrSpaceConnectsWithConnectKey() {
        val c = connect()
        c.start("prompt:out")
        c.keydown(key("ArrowRight"))
        assertTrue(c.keydown(key("Enter")))
        assertEquals(ConnectReason.ConnectKey, made.single().third.reason)
        assertEquals(ChangeSource.Keyboard, made.single().third.source)
        assertEquals("Connected Prompt to Answer.", said.last())
        assertFalse(c.active())
        c.start("prompt:out")
        c.keydown(key("ArrowDown"))
        c.keydown(key(" "))
        assertEquals(2, made.size)
    }

    @Test
    fun enterWithNoTargetConnectsNothing() {
        val c = connect()
        c.start("prompt:out")
        assertTrue(c.keydown(key("Enter")))
        assertTrue(made.isEmpty())
        assertFalse(c.active())
    }

    @Test
    fun escapeCancelsAndTabCancelsButLetsFocusMoveOn() {
        val c = connect()
        c.start("prompt:out")
        assertTrue(c.keydown(key("Escape")))
        assertEquals("Canceled.", said.last())
        assertFalse(c.active())
        c.start("prompt:out")
        assertFalse(c.keydown(key("Tab")))
        assertFalse(c.active())
        assertEquals(4, said.size)
    }

    @Test
    fun startFailsWhenNoPortCanTakeALineFromThatOne() {
        val c = connect()
        assertFalse(c.start("answer:in"))
        assertFalse(c.start("ghost"))
        assertFalse(c.active())
        assertFalse(c.keydown(key("ArrowRight")))
        assertFalse(c.keydown(key("Enter")))
    }

    @Test
    fun otherKeysAreNotUsedWhileConnecting() {
        val c = connect()
        c.start("prompt:out")
        assertFalse(c.keydown(key("x")))
        assertTrue(c.active())
    }

    @Test
    fun keyboardKeysDoNotTouchAPointerDrag() {
        val c = connect()
        c.pointerDown(ptr(10.0, 10.0), "prompt:out")
        assertFalse(c.keydown(key("Escape")))
        assertTrue(c.active())
    }

    // ---- from code --------------------------------------------------------------------------------------------

    @Test
    fun startTargetCommitFromCode() {
        val c = connect()
        assertTrue(c.start("prompt:out"))
        assertFalse(c.target("other:out"))
        assertTrue(c.target("other:in"))
        assertTrue(c.target(null))
        assertNull(c.draft?.to)
        assertTrue(c.target("answer:in"))
        assertTrue(c.commit(ConnectReason.ConnectKey))
        assertEquals("answer:in", made.single().second)
        assertFalse(c.commit())
        assertFalse(c.target("answer:in"))
    }

    @Test
    fun aRefusedConnectionClearsTheDraftAndSaysNothing() {
        accept = false
        val c = connect()
        c.start("prompt:out")
        c.keydown(key("ArrowRight"))
        said.clear()
        assertFalse(c.commit())
        assertFalse(c.active())
        assertTrue(said.isEmpty())
    }

    @Test
    fun cancelFromCodeAndDefaultMessages() {
        val c = connect()
        c.start("prompt:out")
        c.cancel()
        assertFalse(c.active())
        c.cancel()
        val label: (String) -> String = { it.uppercase() }
        assertEquals("To B.", connectMessage(ConnectMessage(ConnectMessageType.Target, "a", "b"), label))
        assertEquals("Connected A to B.", connectMessage(ConnectMessage(ConnectMessageType.Connect, "a", "b"), label))
        assertEquals("Canceled.", connectMessage(ConnectMessage(ConnectMessageType.Cancel, "a", null), label))
        assertNotNull(createConnect(ConnectOptions(connect = { _, _, _ -> true }, ports = { ports })))
        c.dispose()
    }
}
