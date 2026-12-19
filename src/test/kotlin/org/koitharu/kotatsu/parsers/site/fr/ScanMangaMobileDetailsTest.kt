package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaMetadata
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaChapters

internal class ScanMangaMobileDetailsTest {

    private val base = "https://m.scan-manga.com"

    private fun parse(html: String) =
        Jsoup.parse(html, base)

    @Test
    fun extractsMobileCover() {
        val doc = parse("""
            <img itemprop="image"
                src="https://static.scan-manga.com/img/manga/Test.jpg">
        """)
        assertEquals(
            "https://static.scan-manga.com/img/manga/Test.jpg",
            ScanMangaMetadata().parse(doc).cover
        )
    }

    @Test
    fun extractsMobileSynopsis() {
        val doc = parse("""
            <div class="titres_desc" itemprop="description">
                Description du manga.
            </div>
        """)
        assertEquals(
            "Description du manga.",
            ScanMangaMetadata().parse(doc).description
        )
    }

    @Test
    fun extractsMobileAuthors() {
        val doc = parse("""
            <span itemprop="author">
                <a href="/auteur/Test.html">Auteur Test</a>
            </span>
        """)
        assertEquals(
            setOf("Auteur Test"),
            ScanMangaMetadata().parse(doc).authors
        )
    }

    @Test
    fun extractsMobileGenres() {
        val doc = parse("""
            <span itemprop="genre">
                <a href="/genre/action">Action</a>
                <a href="/genre/fantaisie">Fantaisie</a>
            </span>
        """)
        assertEquals(
            setOf("Action", "Fantaisie"),
            ScanMangaMetadata().parse(doc).genres
        )
    }

    @Test
    fun extractsMobileChapters() {
        val doc = parse("""
            <table>
                <tr><td class="publimg">
                    <span class="i">
                        <a href="/lecture-en-ligne/Test_21.html">Ch. 21</a>
                    </span>
                </td></tr>
                <tr><td class="publimg">
                    <span class="i">
                        <a href="/lecture-en-ligne/Test_20.html">Ch. 20</a>
                    </span>
                </td></tr>
            </table>
        """)
        val chapters = ScanMangaChapters().parse(doc)

        assertEquals(2, chapters.size)
        assertEquals(
            listOf(20f, 21f),
            chapters.map { it.number }
        )
    }

    @Test
    fun rejectsForeignMobileChapter() {
        val doc = parse("""
            <table><tr><td class="publimg">
                <span class="i">
                    <a href="https://example.org/lecture-en-ligne/Test_21.html">
                        Ch. 21
                    </a>
                </span>
            </td></tr></table>
        """)
        assertTrue(
            ScanMangaChapters().parse(doc).isEmpty()
        )
    }

    @Test
    fun rejectsCoverWithUserInfo() {
        val doc = parse("""
            <img itemprop="image"
                src="https://user@static.scan-manga.com/img/manga/Test.jpg">
        """)
        assertNull(ScanMangaMetadata().parse(doc).cover)
    }

    @Test
    fun rejectsCoverWithUnexpectedPort() {
        val doc = parse("""
            <img itemprop="image"
                src="https://static.scan-manga.com:8443/img/manga/Test.jpg">
        """)
        assertNull(ScanMangaMetadata().parse(doc).cover)
    }

    @Test
    fun rejectsForeignCover() {
        val doc = parse("""
            <img itemprop="image"
                src="https://example.org/img/manga/Test.jpg">
        """)
        assertNull(ScanMangaMetadata().parse(doc).cover)
    }

    @Test
    fun rejectsInsecureCover() {
        val doc = parse("""
            <img itemprop="image"
                src="http://static.scan-manga.com/img/manga/Test.jpg">
        """)
        assertNull(ScanMangaMetadata().parse(doc).cover)
    }

    @Test
    fun extractsProtocolRelativeCover() {
        val doc = parse("""
            <img itemprop="image"
                src="//static.scan-manga.com/img/manga/Test.jpg">
        """)

        assertEquals(
            "https://static.scan-manga.com/img/manga/Test.jpg",
            ScanMangaMetadata().parse(doc).cover
        )
    }

    @Test
    fun rejectsProtocolRelativeCoverWithUserInfo() {
        val doc = parse("""
            <img itemprop="image"
                src="//user@static.scan-manga.com/img/manga/Test.jpg">
        """)

        assertNull(
            ScanMangaMetadata().parse(doc).cover
        )
    }

    @Test
    fun rejectsMalformedCover() {
        val doc = parse("""
            <img itemprop="image"
                src="https://static.scan-manga.com/img/manga/%ZZ.jpg">
        """)

        assertNull(
            ScanMangaMetadata().parse(doc).cover
        )
    }
}
