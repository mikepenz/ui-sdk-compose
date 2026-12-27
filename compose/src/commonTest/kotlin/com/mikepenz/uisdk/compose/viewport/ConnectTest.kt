package com.mikepenz.uisdk.compose.viewport

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.center
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import com.mikepenz.uisdk.compose.semantics.LocalScreenReaderStrings
import com.mikepenz.uisdk.compose.semantics.ScreenReaderStrings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class ConnectTest {
    private val made = mutableListOf<String>()
    private val said = mutableListOf<String>()
    private lateinit var binding: ConnectHandle

    private fun androidx.compose.ui.test.ComposeUiTest.scene() = setContent {
        binding = rememberConnect(
            connect = { from, to, _ ->
                made += "$from>$to"
                true
            },
            canConnect = { _, to -> to != "c" },
            announce = { said += it },
        )
        Box(Modifier.size(400.dp).connectSurface(binding)) {
            for ((key, x) in listOf("a" to 0, "b" to 200, "c" to 320)) {
                Box(Modifier.offset(x.dp, 0.dp).size(40.dp).testTag(key).connectPort(binding, key))
            }
        }
    }

    @Test
    fun draggingFromAPortToAnotherConnectsThem() = runComposeUiTest {
        scene()
        onNodeWithTag("a").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(50f, 30f))
        }
        runOnIdle {
            val draft = assertNotNull(binding.draft)
            assertEquals("a", draft.from)
            assertNull(draft.to)
            assertEquals(70.0, draft.x, 1.0)
            assertNotNull(binding.portCenter("a"))
        }
        onNodeWithTag("a").performMouseInput {
            moveBy(Offset(150f, -30f))
            release()
        }
        runOnIdle {
            assertEquals(listOf("a>b"), made)
            assertNull(binding.draft)
        }
    }

    @Test
    fun aClickDrawsNothingAndARefusedPortDoesNotSnap() = runComposeUiTest {
        scene()
        onNodeWithTag("a").performMouseInput {
            moveTo(center)
            press()
            release()
        }
        runOnIdle { assertNull(binding.draft) }
        onNodeWithTag("a").performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(320f, 0f))
            release()
        }
        runOnIdle { assertEquals(emptyList<String>(), made) }
    }

    @Test
    fun theKeyboardStartsChoosesAndConnects() = runComposeUiTest {
        scene()
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.DirectionRight)
        }
        runOnIdle { assertEquals("b", binding.draft?.to) }
        onNodeWithTag("a").performKeyInput { pressKey(Key.Enter) }
        runOnIdle {
            assertEquals(listOf("a>b"), made)
            assertNull(binding.draft)
        }
        onNodeWithTag("a").performKeyInput {
            pressKey(Key.Spacebar)
            pressKey(Key.Escape)
        }
        runOnIdle {
            assertNull(binding.draft)
            assertEquals(1, made.size)
            assertEquals(true, said.isNotEmpty())
        }
    }

    @Test
    fun thePortsSayWhereAWireStandsInTheWordsOfTheStrings() = runComposeUiTest {
        val words = ScreenReaderStrings(connecting = "Von hier", connectHere = "Nach hier", canConnect = "Möglich")
        setContent {
            CompositionLocalProvider(LocalScreenReaderStrings provides words) {
                binding = rememberConnect(connect = { _, _, _ -> true })
                Box(Modifier.size(400.dp).connectSurface(binding)) {
                    for ((key, x) in listOf("a" to 0, "b" to 200, "c" to 320)) {
                        Box(Modifier.offset(x.dp, 0.dp).size(40.dp).testTag(key).connectPort(binding, key))
                    }
                }
            }
        }
        onNodeWithTag("a").requestFocus()
        onNodeWithTag("a").performKeyInput {
            pressKey(Key.Enter)
            pressKey(Key.DirectionRight)
        }
        onNodeWithTag("a").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Von hier"))
        onNodeWithTag("b").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Nach hier"))
        onNodeWithTag("c").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Möglich"))
    }
}
