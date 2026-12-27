package com.mikepenz.uisdk.components.avatar

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.mikepenz.uisdk.components.common.ReplacedParts
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class AvatarPartsTest {
    private val parts = ReplacedParts()

    @Test
    fun everyPartTakesAnElementOfTheApp() = runComposeUiTest {
        setContent {
            Avatar(parts.modifier("avatar"), render = parts.render("avatar")) {
                AvatarImage("a", parts.modifier("avatar-image"), render = parts.render("avatar-image")) { BasicText("image") }
                AvatarFallback(parts.modifier("avatar-fallback"), render = parts.render("avatar-fallback")) { BasicText("AB") }
            }
        }
        with(parts) { assertReplaceable("avatar", "avatar-image", "avatar-fallback") }
    }
}
