package com.mikepenz.uisdk.core.layer

import com.mikepenz.uisdk.core.gesture.PointerKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LayerTest {
    private val log = mutableListOf<String>()

    private fun layer(stack: LayerStack, name: String, inside: Set<Any?> = emptySet(), modal: Boolean = false, blur: Boolean = false) =
        stack.bind(LayerOptions({ log += "$name:${it.id}" }, { it in inside }, modal = modal, closeOnBlur = blur))

    @Test
    fun escapeOnlyReachesTheTopmostLayer() {
        val stack = LayerStack()
        layer(stack, "a")
        val b = layer(stack, "b")
        assertTrue(stack.escape())
        assertEquals(listOf("b:escape-key"), log)
        b.unbind()
        assertTrue(stack.escape())
        assertEquals(listOf("b:escape-key", "a:escape-key"), log)
    }

    @Test
    fun escapeWithNoLayersOrDuringCompositionIsIgnored() {
        val stack = LayerStack()
        assertFalse(stack.escape())
        layer(stack, "a")
        assertFalse(stack.escape(isComposing = true))
        assertTrue(log.isEmpty())
    }

    @Test
    fun outsidePressDismissesOnlyTheTopmostWhenOutside() {
        val stack = LayerStack()
        layer(stack, "a", inside = setOf("a-el", "b-el"))
        layer(stack, "b", inside = setOf("b-el"))
        assertFalse(stack.pointerDown("b-el").dismissed)
        assertTrue(log.isEmpty())
        assertTrue(stack.pointerDown("page").dismissed)
        assertEquals(listOf("b:outside-press"), log)
    }

    @Test
    fun pressOnTheTriggerCountsAsInside() {
        val stack = LayerStack()
        layer(stack, "a", inside = setOf("trigger"))
        assertFalse(stack.pointerDown("trigger").dismissed)
        assertTrue(log.isEmpty())
    }

    @Test
    fun modalLayerConsumesThePressThatDismissedIt() {
        val stack = LayerStack()
        layer(stack, "m", modal = true)
        val outcome = stack.pointerDown("page")
        assertTrue(outcome.dismissed)
        assertTrue(outcome.consumed)
        val plain = LayerStack()
        layer(plain, "p")
        assertFalse(plain.pointerDown("page").consumed)
    }

    @Test
    fun fingerDismissesOnlyWhenTheTapEndsWithoutScrolling() {
        val stack = LayerStack()
        layer(stack, "a")
        assertFalse(stack.pointerDown("page", PointerKind.Touch).dismissed)
        assertTrue(log.isEmpty())
        assertFalse(stack.pointerUp(moved = true).dismissed)
        assertTrue(log.isEmpty())
        stack.pointerDown("page", PointerKind.Touch)
        assertTrue(stack.pointerUp(moved = false).dismissed)
        assertEquals(listOf("a:outside-press"), log)
        stack.pointerDown("page", PointerKind.Touch)
        stack.pointerCancel()
        assertFalse(stack.pointerUp().dismissed)
    }

    @Test
    fun persistentElementsNeverDismissAndStayUsableUnderModals() {
        val stack = LayerStack()
        val release = stack.bindPersistentLayer { it == "toast" }
        layer(stack, "m", modal = true)
        assertFalse(stack.pointerDown("toast").dismissed)
        assertFalse(stack.isInert("toast"))
        assertTrue(stack.isInert("page"))
        release()
        assertTrue(stack.isInert("toast"))
        assertTrue(stack.pointerDown("toast").dismissed)
    }

    @Test
    fun inertOnlyWhileAModalLayerIsOpen() {
        val stack = LayerStack()
        assertFalse(stack.isInert("page"))
        val modal = layer(stack, "m", inside = setOf("dialog"), modal = true)
        assertTrue(stack.isInert("page"))
        assertFalse(stack.isInert("dialog"))
        modal.unbind()
        assertFalse(stack.isInert("page"))
    }

    @Test
    fun windowBlurAsksEveryCloseOnBlurLayerTopmostFirst() {
        val stack = LayerStack()
        layer(stack, "a", blur = true)
        layer(stack, "b")
        layer(stack, "c", blur = true)
        assertEquals(2, stack.windowBlur())
        assertEquals(listOf("c:window-blur", "a:window-blur"), log)
    }

    @Test
    fun unbindIsIdempotentAndBindLayerFunctionWorks() {
        val stack = LayerStack()
        val b = createLayer(stack, LayerOptions({ log += it.id }))
        assertTrue(b.isBound)
        assertTrue(stack.isTopmost(b))
        b.unbind()
        b.unbind()
        assertFalse(b.isBound)
        assertTrue(stack.isEmpty)
        assertEquals(0, stack.size)
        val c = stack.createLayer(onDismiss = { log += it.id })
        assertEquals(listOf(c), stack.bindings)
    }

    @Test
    fun isDismissalCoversEveryDismissingReason() {
        for (id in listOf("escape-key", "outside-press", "focus-out", "window-blur", "back", "swipe")) assertTrue(isDismissal(id), id)
        for (id in listOf("close-press", "trigger-press", "imperative", "item-press", "action")) assertFalse(isDismissal(id), id)
        assertTrue(isDismissal(LayerDismissReason.EscapeKey))
        assertTrue(isDismissal(LayerDismissReason.WindowBlur))
    }
}
