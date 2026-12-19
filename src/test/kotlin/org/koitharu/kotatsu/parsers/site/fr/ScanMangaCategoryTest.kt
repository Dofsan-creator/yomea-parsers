package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaCatalogue

internal class ScanMangaCategoryTest {

    private val engine = ScanMangaCatalogue()

    private fun entries() = engine.parseDocument(
        Jsoup.parse(
            """
            <div class="listing shonenlisting">
                <a href="/990001/Test.html">
                    Test Manga
                    <span class="info_update">Nouveau !</span>
                </a>
            </div>
            <div class="listing seinenlisting">
                <a href="/990002/Other.html">Other Manga</a>
            </div>
            """.trimIndent(),
            "https://m.scan-manga.com/scanlation/liste_series.html"
        )
    )

    @Test
    fun removesNewMarkerFromTitle() {
        val entry = entries().first()

        assertEquals("Test Manga", entry.title)
        assertTrue("Nouveau" in entry.categories)
        assertEquals("Shonen", entry.genre)
    }

    @Test
    fun filtersNewTitles() {
        val result = engine.filterEntries(
            entries(),
            include = setOf("Nouveau")
        )

        assertEquals(1, result.size)
        assertEquals("Test Manga", result.single().title)
    }

    @Test
    fun excludesNewTitles() {
        val result = engine.filterEntries(
            entries(),
            exclude = setOf("Nouveau")
        )

        assertEquals(1, result.size)
        assertEquals("Other Manga", result.single().title)
    }

    @Test
    fun preservesDemographicFilters() {
        val result = engine.filterEntries(
            entries(),
            include = setOf("Seinen")
        )

        assertEquals(1, result.size)
        assertEquals("Other Manga", result.single().title)
    }

    @Test
    fun preservesSearch() {
        val result = engine.filterEntries(
            entries(),
            query = "Test Manga"
        )

        assertEquals(1, result.size)
    }
}