package com.mikepenz.uisdk.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.uisdk.core.number.CheckedState
import com.mikepenz.uisdk.sample.design.Ds
import com.mikepenz.uisdk.sample.design.DsAccordion
import com.mikepenz.uisdk.sample.design.DsAccordionItem
import com.mikepenz.uisdk.sample.design.DsCheckbox
import com.mikepenz.uisdk.sample.design.DsField
import com.mikepenz.uisdk.sample.design.DsSelect
import com.mikepenz.uisdk.sample.design.DsSlider
import com.mikepenz.uisdk.sample.design.DsSwitch
import com.mikepenz.uisdk.sample.design.DsText

@Composable
internal fun SettingsScreen(vm: TasksViewModel) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(Ds.spacing.md)) {
        DsText("Settings", style = Ds.type.heading)
        DsAccordion(
            items = listOf(
                DsAccordionItem("appearance", "Appearance") {
                    Column(verticalArrangement = Arrangement.spacedBy(Ds.spacing.md)) {
                        DsField("Dark theme", inline = true) { DsSwitch(vm.dark, { vm.dark = it }) }
                        DsField("Density") {
                            DsSelect(
                                Catalog.densities,
                                vm.settings.density,
                                { v -> vm.settings = vm.settings.copy(density = v) },
                                itemToLabel = { id -> Catalog.densities.first { it.value == id }.label },
                            )
                        }
                        DsField("Text size (%)") {
                            DsSlider(vm.settings.textScale, { v -> vm.settings = vm.settings.copy(textScale = v) }, min = 80.0, max = 140.0, step = 5.0)
                        }
                    }
                },
                DsAccordionItem("notifications", "Notifications") {
                    Column(verticalArrangement = Arrangement.spacedBy(Ds.spacing.md)) {
                        DsField("Email digest", inline = true) {
                            DsCheckbox(CheckedState.of(vm.settings.emailDigest), { v -> vm.settings = vm.settings.copy(emailDigest = v == CheckedState.Checked) })
                        }
                        DsField("Desktop alerts", inline = true) {
                            DsCheckbox(CheckedState.of(vm.settings.desktopAlerts), { v -> vm.settings = vm.settings.copy(desktopAlerts = v == CheckedState.Checked) })
                        }
                        // region link-switch-app
                        DsField("Play a sound", inline = true) { DsSwitch(vm.settings.soundOn, { v -> vm.settings = vm.settings.copy(soundOn = v) }) }
                        // endregion link-switch-app
                    }
                },
                DsAccordionItem("shortcuts", "Keyboard shortcuts") {
                    Column(verticalArrangement = Arrangement.spacedBy(Ds.spacing.xs)) {
                        DsText("Mod+K  Command palette")
                        DsText("Mod+N  New task")
                        DsText("Arrow keys, Home/End, type-ahead  Move through lists")
                        DsText("Shift+Arrow or Shift+Click  Select a range")
                    }
                },
            ),
            defaultValue = listOf("appearance"),
        )
    }
}
