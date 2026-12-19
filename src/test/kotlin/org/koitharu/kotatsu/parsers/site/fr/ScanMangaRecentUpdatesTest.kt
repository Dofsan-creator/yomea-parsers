package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import kotlinx.coroutines.runBlocking
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaCatalogue

internal class ScanMangaRecentUpdatesTest {

    private fun document() = Jsoup.parse(
        """
        <div class="publi shonenlisting" datetime="100">
            <a class="l_manga" href="/1-10/Alpha.html">Alpha</a>
        </div>
        <div class="publi seinenlisting" datetime="300">
            <a class="l_manga" href="/2-20/Zeta.html">Zeta</a>
        </div>
        <div class="publi shonenlisting" datetime="200">
            <a class="l_manga" href="/1-11/Alpha.html">Alpha</a>
        </div>
        <div class="publi" datetime="invalid">
            <a class="l_manga" href="/3/Invalid.html">Invalid</a>
        </div>
        <div class="publi" datetime="400">
            <a class="l_manga" href="https://example.org/4/Test.html">
                Foreign
            </a>
        </div>
        <div class="publi" datetime="500">
            <a class="l_manga" href="http://m.scan-manga.com/5/Test.html">
                Insecure
            </a>
        </div>
        <div class="publi" datetime="600">
            <a class="l_manga" href="/lecture-en-ligne/Test_42.html">
                Chapter
            </a>
        </div>
        <a href="/6/Top.html">Top</a>
        """.trimIndent(),
        "https://m.scan-manga.com/"
    )

    @Test
    fun sortsByLatestPublication() {
        val entries = ScanMangaCatalogue()
            .parseRecentUpdates(document())

        assertEquals(
            listOf("Zeta", "Alpha"),
            entries.map { it.title }
        )
    }

    @Test
    fun deduplicatesSeriesAndKeepsLatestLink() {
        val entries = ScanMangaCatalogue()
            .parseRecentUpdates(document())

        assertEquals(2, entries.size)
        assertTrue(
            entries.last().url.endsWith("/1-11/Alpha.html")
        )
    }

    @Test
    fun preservesDemographics() {
        val entries = ScanMangaCatalogue()
            .parseRecentUpdates(document())

        assertEquals("Seinen", entries.first().genre)
        assertEquals("Shonen", entries.last().genre)
    }

    @Test
    fun excludesInvalidAndUnrelatedLinks() {
        val entries = ScanMangaCatalogue()
            .parseRecentUpdates(document())

        assertEquals(
            setOf("1", "2"),
            entries.map { it.id }.toSet()
        )
    }

    @Test
    fun cachesRecentUpdates() = runBlocking {
        val engine = ScanMangaCatalogue()
        var requests = 0

        val first = engine.recentUpdates {
            requests++
            document()
        }

        val second = engine.recentUpdates {
            requests++
            document()
        }

        assertEquals(1, requests)
        assertEquals(first, second)
    }

    @Test
    fun rejectsEmptyRecentPage() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                ScanMangaCatalogue().recentUpdates {
                    Jsoup.parse("<html></html>")
                }
            }
        }
    }
}