package com.esrrhs.spp.client.util

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguagePackTest {

    @Test
    fun parseJson_flatMap_usesFallbackNameAndIgnoresNonStrings() {
        val raw = """
            {
              "app_name": "Custom SPP",
              "action_save": "Save Now",
              "ignored_number": 123,
              "ignored_bool": true,
              "ignored_obj": {"nested": "x"},
              "": "blank key ignored"
            }
        """.trimIndent()

        val pack = LanguagePack.parseJson(raw, fallbackName = "custom.json")
        assertEquals("custom.json", pack.name)
        assertEquals(
            mapOf("app_name" to "Custom SPP", "action_save" to "Save Now"),
            pack.strings,
        )
    }

    @Test
    fun parseJson_metadataFormat_usesPackNameAndStrings() {
        val raw = """
            {
              "name": "Example Pack",
              "strings": {
                "app_name": "SPP Example",
                "settings_title": "Preferences",
                "ignored": 42
              }
            }
        """.trimIndent()

        val pack = LanguagePack.parseJson(raw, fallbackName = "fallback")
        assertEquals("Example Pack", pack.name)
        assertEquals(
            mapOf("app_name" to "SPP Example", "settings_title" to "Preferences"),
            pack.strings,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseJson_invalidJson_throws() {
        LanguagePack.parseJson("{not valid json")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseJson_emptyObject_throws() {
        LanguagePack.parseJson("{}")
    }

    @Test(expected = IllegalArgumentException::class)
    fun parseJson_onlyNonStringEntries_throws() {
        LanguagePack.parseJson("""{"count": 1, "flag": false}""")
    }
}
