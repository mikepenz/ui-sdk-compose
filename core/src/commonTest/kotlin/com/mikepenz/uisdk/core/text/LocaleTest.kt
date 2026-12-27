package com.mikepenz.uisdk.core.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LocaleTest {
    @Test
    fun toLocaleNormalizes() {
        assertEquals("en-US", toLocale("en_US"))
        assertEquals("de-DE", toLocale("de_DE.UTF-8"))
        assertEquals("de-DE", toLocale("de_DE@euro"))
        assertEquals("en-US", toLocale("EN_us"))
        assertEquals("zh-Hant-TW", toLocale("zh-hant-tw"))
        assertEquals("es-419", toLocale("es_419"))
        assertEquals("fr", toLocale(" fr "))
    }

    @Test
    fun toLocaleRejectsMalformed() {
        assertNull(toLocale("??"))
        assertNull(toLocale(null))
        assertNull(toLocale(""))
        assertNull(toLocale("C"))
        assertNull(toLocale("POSIX"))
        assertNull(toLocale("e"))
        assertNull(toLocale("en--US"))
        assertNull(toLocale("12"))
        assertNull(toLocale("en-toolongsubtag"))
    }

    @Test
    fun pageLocalePicksFirstValid() {
        assertEquals("fr-CA", pageLocale("fr_CA", "de", "en"))
        assertEquals("de", pageLocale("??", "de", "en"))
        assertEquals("en-GB", pageLocale(null, null, "en_GB"))
        assertNull(pageLocale())
    }

    @Test
    fun rtlByLanguage() {
        for (tag in listOf("ar", "ar-EG", "he", "iw-IL", "fa_IR", "ur-PK", "ps", "yi", "ckb", "ar_SA.UTF-8")) assertTrue(isRTL(tag), tag)
        for (tag in listOf("en", "de-DE", "ja", "zh-Hans", "ru", null, "??")) assertFalse(isRTL(tag), tag.toString())
    }

    @Test
    fun rtlScriptOverridesLanguage() {
        assertTrue(isRTL("ku-Arab"))
        assertTrue(isRTL("pa-Arab-PK"))
        assertFalse(isRTL("ar-Latn"))
        assertFalse(isRTL("fa-Latn"))
        assertEquals(TextDirection.Rtl, textDirectionOf("he"))
        assertEquals(TextDirection.Ltr, textDirectionOf("en"))
    }

    @Test
    fun composingDetection() {
        assertTrue(isComposing(true))
        assertTrue(isComposing(false, 229))
        assertFalse(isComposing(false, 13))
        assertFalse(isComposing(false))
    }
}
