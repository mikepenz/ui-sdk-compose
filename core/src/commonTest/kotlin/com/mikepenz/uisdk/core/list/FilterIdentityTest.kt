package com.mikepenz.uisdk.core.list

import kotlin.test.Test
import kotlin.test.assertSame

class FilterIdentityTest {
    /**
     * A list keeps its filter in observable state: a factory that returned a new instance per call, as a lambda without
     * captures does on Android, made a `Listbox` recompose without end there. The JVM shares such lambdas anyway, so
     * this states the contract; it cannot reproduce the loop.
     */
    @Test
    fun theFiltersAreOneInstanceEach() {
        assertSame<Any>(containsFilter<String>(), containsFilter<Int>())
        assertSame<Any>(startsWithFilter<String>(), startsWithFilter<Int>())
        assertSame<Any>(noFilter<String>(), noFilter<Int>())
    }
}
