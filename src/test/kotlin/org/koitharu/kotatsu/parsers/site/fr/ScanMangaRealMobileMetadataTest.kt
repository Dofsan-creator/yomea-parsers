package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaMetadata

internal class ScanMangaRealMobileMetadataTest {

    private fun details() = ScanMangaMetadata().parse(
        Jsoup.parse(
            """
            <div id="carouselTOPContainer">
                <div class="alt_name">
                    <span itemprop="name alternativeHeadline">
                        Alternative Title
                    </span>
                </div>

                <div class="titres_souspart">
                    <div itemprop="author">Auteur/Artiste</div>
                    Team The Zeke et Dagi 205 et Sonido
                </div>

                <div class="titres_souspart">
                    <span itemprop="genre">Shonen</span>
                    Action, Aventure, Romance
                </div>

                <div class="titres_souspart">
                    <div>Ann&eacute;e</div>2025
                </div>

                <div class="titres_souspart">
                    <div>Statut</div>En cours
                </div>

                <span itemprop="ratingValue" content="4.9">4.9</span>
                <span itemprop="bestRating" content="5.0">5</span>
            </div>
            """.trimIndent(),
            "https://m.scan-manga.com/15505-34829/Test.html"
        )
    )

    @Test
    fun extractsAuthorFromParentRow() {
        assertTrue(
            "Team The Zeke et Dagi 205 et Sonido" in details().authors
        )
    }

    @Test
    fun extractsDetailedGenres() {
        assertTrue(
            details().genres.containsAll(
                setOf("Shonen", "Action", "Aventure", "Romance")
            )
        )
    }

    @Test
    fun extractsAlternativeTitleWithMultipleProperties() {
        assertTrue("Alternative Title" in details().altTitles)
    }

    @Test
    fun extractsNormalizedRating() {
        assertEquals(0.98f, details().rating ?: -1f, 0.001f)
    }

    @Test
    fun extractsYear() {
        assertEquals(2025, details().year)
    }

    @Test
    fun preservesPublicationStatus() {
        assertEquals("En cours", details().status)
    }
}