package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanManga

internal class ScanMangaFilterOptionsTest {

    @Test
    fun exposesNewCategory() = runBlocking {
        val parser = ScanManga(
            PepperCarrotFrTest.Context(OkHttpClient())
        )

        val keys = parser.getFilterOptions()
            .availableTags.map { it.key }.toSet()

        assertTrue("Nouveau" in keys)
    }

    @Test
    fun preservesDemographicCategories() = runBlocking {
        val parser = ScanManga(
            PepperCarrotFrTest.Context(OkHttpClient())
        )

        val keys = parser.getFilterOptions()
            .availableTags.map { it.key }.toSet()

        assertTrue(
            keys.containsAll(
                setOf("Shonen", "Seinen", "Shojo", "Josei")
            )
        )
    }
}