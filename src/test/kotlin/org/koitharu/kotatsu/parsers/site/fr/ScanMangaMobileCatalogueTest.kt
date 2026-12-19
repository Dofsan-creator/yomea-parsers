package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaCatalogue

internal class ScanMangaMobileCatalogueTest {

    private val engine = ScanMangaCatalogue()

    private fun parse(html: String) =
        engine.parseDocument(
            Jsoup.parse(
                html,
                "https://m.scan-manga.com/scanlation/liste_series.html"
            )
        )

    @Test
    fun extractsMobileCatalogue() {
        val entries = parse("""
            <div class="listing seinenlisting">
                <a href="/15445/Test.html">Test Manga</a>
            </div>
            <div class="listing shonenlisting">
                <a href="/828/Alpha.html">Alpha</a>
            </div>
        """.trimIndent())

        assertEquals(2, entries.size)
        assertEquals("15445", entries.first().id)
        assertEquals("Test Manga", entries.first().title)
        assertEquals("Seinen", entries.first().genre)
        assertEquals("Shonen", entries.last().genre)

        assertEquals(
            "https://www.scan-manga.com/15445/Test.html",
            entries.first().url
        )

        assertEquals("", entries.first().status)
    }

    @Test
    fun removesMobileDuplicates() {
        val entries = parse("""
            <div class="listing seinenlisting">
                <a href="/100/Test.html">Alpha</a>
            </div>
            <div class="listing seinenlisting">
                <a href="/100/Test.html">Alpha</a>
            </div>
        """.trimIndent())

        assertEquals(1, entries.size)
    }

    @Test
    fun rejectsInvalidMobileLinks() {
        val entries = parse("""
            <div class="listing">
                <a href="https://example.com/100/Test.html">Invalid</a>
            </div>
            <div class="listing">
                <a href="http://m.scan-manga.com/101/Test.html">Invalid</a>
            </div>
            <div class="listing">
                <a href="https://m.scan-manga.com:8443/102/Test.html">Invalid</a>
            </div>
            <div class="listing">
                <a href="https://user@m.scan-manga.com/103/Test.html">Invalid</a>
            </div>
            <div class="listing">
                <a href="/scanlation/liste_series.html">Invalid</a>
            </div>
        """.trimIndent())

        assertTrue(entries.isEmpty(), "Unexpected entries: $entries")
    }

    @Test
    fun supportsMobileSearchAndFilters() {
        val entries = parse("""
            <div class="listing shojolisting">
                <a href="/100/Alpha.html">Alpha</a>
            </div>
            <div class="listing joseilisting">
                <a href="/101/Beta.html">Beta</a>
            </div>
        """.trimIndent())

        assertEquals(
            "100",
            engine.filterEntries(
                entries,
                query = "ALPHA"
            ).single().id
        )

        assertEquals(
            "101",
            engine.filterEntries(
                entries,
                include = setOf("Josei")
            ).single().id
        )
    }

    @Test
    fun supportsCompoundSeriesIdentifiers() {
        val entries = parse("""
            <div class="listing shonenlisting">
                <a href="/391-93201/One-Piece.html">One Piece</a>
            </div>
        """.trimIndent())

        assertEquals(1, entries.size)
        assertEquals("391", entries.single().id)
        assertEquals(
            "https://www.scan-manga.com/391-93201/One-Piece.html",
            entries.single().url
        )
    }

    @Test
    fun searchesBeyondFirstCataloguePage() {
        val html = (1..100).joinToString("") {
            """<div class="listing"><a href="/$it/Series.html">Series $it</a></div>"""
        } + """
            <div class="listing shonenlisting">
                <a href="/391/One-Piece.html">One Piece</a>
            </div>
            <div class="listing shonenlisting">
                <a href="/999/Naruto.html">Naruto</a>
            </div>
        """

        val entries = parse(html)

        assertEquals(102, entries.size)

        assertEquals(
            "One Piece",
            engine.filterEntries(
                entries,
                query = "one piece"
            ).single().title
        )

        assertEquals(
            "Naruto",
            engine.filterEntries(
                entries,
                query = "naruto"
            ).single().title
        )
    }
}