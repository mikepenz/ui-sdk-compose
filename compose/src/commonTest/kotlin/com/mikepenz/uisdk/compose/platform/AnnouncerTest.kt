package com.mikepenz.uisdk.compose.platform

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import com.mikepenz.uisdk.core.platform.Politeness
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalTestApi::class)
class AnnouncerTest {
    private fun SemanticsNodeInteraction.description(): String =
        fetchSemanticsNode().config[SemanticsProperties.ContentDescription].joinToString()

    private fun SemanticsNodeInteraction.mode() = fetchSemanticsNode().config[SemanticsProperties.LiveRegion]

    @Test
    fun regionsAreLiveRegionsWithTheRightPoliteness() = runComposeUiTest {
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer()
            AnnouncerHost(announcer) {}
        }
        waitForIdle()
        assertEquals(LiveRegionMode.Polite, onNodeWithTag(POLITE_REGION_TAG).mode())
        assertEquals(LiveRegionMode.Assertive, onNodeWithTag(ASSERTIVE_REGION_TAG).mode())
        assertEquals("", onNodeWithTag(POLITE_REGION_TAG).description())
    }

    @Test
    fun announcePublishesIntoTheMatchingRegion() = runComposeUiTest {
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer()
            AnnouncerHost(announcer) {}
        }
        runOnIdle { announcer.announce("Saved") }
        assertEquals("Saved", onNodeWithTag(POLITE_REGION_TAG).description())
        assertEquals("", onNodeWithTag(ASSERTIVE_REGION_TAG).description())
        runOnIdle { announcer.announce("Connection lost", Politeness.Assertive) }
        assertEquals("Connection lost", onNodeWithTag(ASSERTIVE_REGION_TAG).description())
        assertEquals("Saved", onNodeWithTag(POLITE_REGION_TAG).description())
        runOnIdle { announcer.announce("Saved again") }
        assertEquals("Saved again", onNodeWithTag(POLITE_REGION_TAG).description())
    }

    @Test
    fun blankAndRepeatedMessagesAreDropped() = runComposeUiTest {
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer()
            AnnouncerHost(announcer) {}
        }
        runOnIdle {
            assertNull(announcer.announce("   "))
            assertTrue(announcer.announce("Hi") != null)
            assertNull(announcer.announce("Hi"))
        }
    }

    @Test
    fun messagesExpireAfterTheClearDelay() = runComposeUiTest {
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer(clock = { mainClock.currentTime }, clearDelay = 1_000.milliseconds)
            AnnouncerHost(announcer) {}
        }
        runOnIdle { announcer.announce("Temporary") }
        assertEquals("Temporary", onNodeWithTag(POLITE_REGION_TAG).description())
        mainClock.advanceTimeBy(500)
        assertEquals("Temporary", onNodeWithTag(POLITE_REGION_TAG).description())
        mainClock.advanceTimeBy(600)
        waitForIdle()
        assertEquals("", onNodeWithTag(POLITE_REGION_TAG).description())
    }

    @Test
    fun clearEmptiesBothRegions() = runComposeUiTest {
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer()
            AnnouncerHost(announcer) {}
        }
        runOnIdle {
            announcer.announce("A")
            announcer.announce("B", Politeness.Assertive)
        }
        runOnIdle { announcer.clear() }
        assertEquals("", onNodeWithTag(POLITE_REGION_TAG).description())
        assertEquals("", onNodeWithTag(ASSERTIVE_REGION_TAG).description())
    }

    @Test
    fun hostProvidesTheAnnouncerThroughTheLocal() = runComposeUiTest {
        var provided: Announcer? = null
        lateinit var announcer: Announcer
        setContent {
            announcer = rememberAnnouncer()
            AnnouncerHost(announcer) { provided = LocalAnnouncer.current }
        }
        waitForIdle()
        assertSame(announcer, provided)
    }

    @Test
    fun isRtlFollowsLayoutDirection() = runComposeUiTest {
        var direction by mutableStateOf(LayoutDirection.Ltr)
        val seen = mutableListOf<Boolean>()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides direction) { seen += isRtl() }
        }
        runOnIdle { direction = LayoutDirection.Rtl }
        waitForIdle()
        assertEquals(listOf(false, true), seen)
        assertFalse(LayoutDirection.Ltr.isRtl)
        assertTrue(LayoutDirection.Rtl.isRtl)
    }
}
