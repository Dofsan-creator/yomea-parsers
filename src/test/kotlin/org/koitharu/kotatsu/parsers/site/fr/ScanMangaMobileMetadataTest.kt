package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaMetadata

internal class ScanMangaMobileMetadataTest {

    private fun parse(html: String) =
        ScanMangaMetadata().parse(
            Jsoup.parse(html, "https://m.scan-manga.com")
        )

    @Test
    fun extractsAlternativeTitles() {
        val result = parse("""
            <div class="alt_name">
                <span itemprop="alternativeHeadline">Title A</span>
                <span itemprop="alternativeHeadline">Title B</span>
                <span itemprop="alternativeHeadline">Title A</span>
            </div>
        """)

        assertEquals(
            setOf("Title A", "Title B"),
            result.altTitles
        )
    }

    @Test
    fun extractsMobileRatingFromText() {
        val result = parse("""
            <span itemprop="ratingValue">4,9</span>
            <span itemprop="bestRating">5</span>
        """)

        assertEquals(
            0.98f,
            requireNotNull(result.rating),
            0.001f
        )
    }

    @Test
    fun rejectsInvalidRating() {
        val result = parse("""
            <span itemprop="ratingValue">8</span>
            <span itemprop="bestRating">5</span>
        """)

        assertNull(result.rating)
    }

    @Test
    fun extractsMobileStatus() {
        val result = parse("""
            <div class="titres_souspart">
                <div>Statut</div>
                <div>En cours</div>
            </div>
        """)

        assertEquals("En cours", result.status)
    }

    @Test
    fun extractsMobileTeam() {
        val result = parse("""
            <div class="titres_souspart">
                <div>Team</div>
                <div>Kiwiya Scans</div>
            </div>
        """)

        assertEquals("Kiwiya Scans", result.team)
    }

    @Test
    fun extractsAuthorsWithoutLinks() {
        val result = parse("""
            <div itemprop="author">
                Auteur / Artiste : Dagi 205, Sonido
            </div>
        """)

        assertEquals(
            setOf("Dagi 205", "Sonido"),
            result.authors
        )
    }

    @Test
    fun keepsMissingMetadataUnknown() {
        val result = parse("<div>Test</div>")

        assertNull(result.rating)
        assertNull(result.status)
        assertNull(result.team)
        assertTrue(result.altTitles.isEmpty())
        assertTrue(result.authors.isEmpty())
    }
}