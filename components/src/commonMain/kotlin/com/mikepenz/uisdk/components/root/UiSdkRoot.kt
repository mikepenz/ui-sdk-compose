package com.mikepenz.uisdk.components.root

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.compose.interaction.InputModalityProvider
import com.mikepenz.uisdk.compose.layer.LayerHost
import com.mikepenz.uisdk.compose.layer.PopupHost
import com.mikepenz.uisdk.compose.layer.TopLayer
import com.mikepenz.uisdk.compose.layer.rememberLayerHost
import com.mikepenz.uisdk.compose.platform.ProvideIsApple
import com.mikepenz.uisdk.compose.platform.ShortcutHost
import com.mikepenz.uisdk.compose.platform.isApplePlatform
import com.mikepenz.uisdk.compose.platform.rememberShortcutRegistry
import com.mikepenz.uisdk.core.platform.ShortcutRegistry

/**
 * Everything an app puts around its UI once, in the order the parts need: [ProvideIsApple], [InputModalityProvider],
 * [ShortcutHost], [PopupHost]. Place it below the theme providers. Each of them still works on its own.
 *
 * [overlayHost] is composed inside the popup host, so `confirm()` and mounted overlays show:
 * `overlayHost = { OverlayHost { options -> ... } }`, which shows the shared `overlays`. [toastRegion] is composed **over**
 * everything the popup host shows, so toasts stay above dialogs, and popups opened in a toast above the toasts:
 * `toastRegion = { ToastRegion { item, _ -> ... } }` shows what `toast()` queues.
 *
 * @param modifier applies to the box around everything.
 * @param isApple makes `mod` mean Command and shortcut labels read `⌘K`; detected from the device.
 * @param shortcuts the registry of the app's global shortcuts, to reach it from outside composition.
 * @param layers the popup stack, to reach it from outside composition.
 * @param captureKeys see [ShortcutHost].
 * @param suppressed see [PopupHost].
 * @param closeOnWindowBlur see [PopupHost].
 */
@Composable
public fun UiSdkRoot(
    modifier: Modifier = Modifier,
    isApple: Boolean = isApplePlatform(),
    shortcuts: ShortcutRegistry? = null,
    layers: LayerHost = rememberLayerHost(),
    captureKeys: Boolean = true,
    suppressed: Boolean = false,
    closeOnWindowBlur: Boolean? = null,
    overlayHost: @Composable () -> Unit = {},
    toastRegion: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    ProvideIsApple(isApple) {
        InputModalityProvider(modifier) {
            ShortcutHost(registry = shortcuts ?: rememberShortcutRegistry(), captureKeys = captureKeys) {
                Box(Modifier.fillMaxSize()) {
                    PopupHost(Modifier.fillMaxSize(), layers, suppressed = suppressed, closeOnWindowBlur = closeOnWindowBlur) {
                        content()
                        overlayHost()
                        TopLayer(toastRegion)
                    }
                }
            }
        }
    }
}
