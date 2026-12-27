package com.mikepenz.uisdk.sample

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeepLinkTest {
    @Test
    fun linkNamesScreenTaskAndOverlay() {
        val vm = TasksViewModel()
        vm.openLink("?embed=1&screen=settings&task=2&open=delete&dark=1")
        assertEquals(Screen.Settings, vm.screen)
        assertEquals(listOf(vm.tasks[1].id), vm.selected)
        assertEquals(vm.selected, vm.confirmDelete)
        assertTrue(vm.dark)
    }

    @Test
    fun unknownValuesChangeNothing() {
        val vm = TasksViewModel()
        vm.openLink("?screen=nope&task=999&open=x&dark=0")
        assertEquals(Screen.Tasks, vm.screen)
        assertEquals(emptyList(), vm.selected)
        assertNull(vm.confirmDelete)
        assertEquals(false, vm.paletteOpen)
    }
}
