package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaMetadata
import java.io.File

internal class ScanMangaMetadataTest {

    private val parser = ScanMangaMetadata()

    private fun details(): ScanMangaMetadata.Details {
        val file = ScanMangaFixtures.details

        val doc = Jsoup.parse(
            file.readText(Charsets.UTF_8),
            "https://www.scan-manga.com"
        )

        return parser.parse(doc)
    }

    @Test
    fun extractsCover() {
        assertEquals(
            "https://static.scan-manga.com/img/manga/Colorist_1_1933.jpg",
            details().cover
        )
    }

    @Test
    fun extractsAuthor() {
        assertEquals(setOf("89line"), details().authors)
    }

    @Test
    fun extractsCleanGenres() {
        assertEquals(
            setOf(
                "Action",
                "Aventure",
                "Drame",
                "Fantaisie",
                "Webcomic"
            ),
            details().genres
        )
    }

    @Test
    fun extractsPublicationInformation() {
        val result = details()

        assertEquals("Manhwa Shonen", result.category)
        assertEquals(2025, result.year)
        assertEquals("Naver", result.publisher)
        assertEquals("En cours", result.status)
        assertEquals("Yurei Scan", result.team)
    }

    @Test
    fun extractsFullSynopsis() {
        val description = requireNotNull(details().description)

        assertTrue(description.length > 300)
        assertTrue(description.contains("Kay"))
        assertTrue(description.contains("Incolores"))
        assertFalse(description.contains("\u00A3"))
    }

    @Test
    fun normalizesRating() {
        assertEquals(
            0.98f,
            requireNotNull(details().rating),
            0.001f
        )
    }

    @Test
    fun handlesMissingMetadata() {
        val result = parser.parse(
            Jsoup.parse("<html><body></body></html>")
        )

        assertNull(result.cover)
        assertNull(result.description)
        assertNull(result.rating)
        assertTrue(result.authors.isEmpty())
        assertTrue(result.genres.isEmpty())
    }

    @Test
    fun rejectsLocalAndForeignCoverUrls() {
        val urls = listOf(
            "./local.jpg",
            "http://static.scan-manga.com/img/manga/test.jpg",
            "https://example.org/cover.jpg"
        )

        for (url in urls) {
            val doc = Jsoup.parse(
                """<meta property="og:image" content="$url">"""
            )

            assertNull(parser.parse(doc).cover)
        }
    }
}