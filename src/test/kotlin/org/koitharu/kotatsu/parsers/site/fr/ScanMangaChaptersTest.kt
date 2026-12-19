package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaChapters
import java.io.File

internal class ScanMangaChaptersTest {

    private val parser = ScanMangaChapters()

    private val base = "https://www.scan-manga.com"

    private fun realChapters(): List<ScanMangaChapters.Entry> {
        val file = ScanMangaFixtures.details

        return parser.parse(
            Jsoup.parse(
                file.readText(Charsets.UTF_8),
                base
            )
        )
    }

    private fun row(label: String, url: String): String =
        """
        <li class="chapitre">
          <div class="chapitre_nom">
            <a href="$url">$label</a>
          </div>
          <a class="lecture_en_ligne" href="$url">
            Lire en ligne
          </a>
        </li>
        """.trimIndent()

    private fun parseRows(vararg rows: String) =
        parser.parse(
            Jsoup.parse(
                "<ul>${rows.joinToString("")}</ul>",
                base
            )
        )

    @Test
    fun extractsAllColoristChapters() {
        val chapters = realChapters()

        assertEquals(52, chapters.size)

        println("CHAPITRES COLORIST : ${chapters.size}")
    }

    @Test
    fun preservesActualChapterNumbers() {
        assertEquals(
            (1..52).map { it.toFloat() },
            realChapters().map { it.number }
        )
    }

    @Test
    fun preservesSiteIdentifiers() {
        val chapters = realChapters()

        assertEquals(517053L, chapters.first().id)
        assertEquals(596086L, chapters.last().id)

        assertEquals(
            52,
            chapters.map { it.id }.toSet().size
        )
    }

    @Test
    fun preservesRelativeChapterUrls() {
        val chapters = realChapters()

        assertEquals(
            "/lecture-en-ligne/Colorist-Chapitre-1-FR_517053.html",
            chapters.first().url
        )

        assertEquals(
            "/lecture-en-ligne/Colorist-Chapitre-52-FR_596086.html",
            chapters.last().url
        )
    }

    @Test
    fun supportsDecimalChapters() {
        val result = parseRows(
            row(
                "Chapitre 12,5",
                "$base/lecture-en-ligne/Test_125.html"
            ),
            row(
                "Chapitre 12.1",
                "$base/lecture-en-ligne/Test_121.html"
            )
        )

        assertEquals(
            listOf(12.1f, 12.5f),
            result.map { it.number }
        )
    }

    @Test
    fun preservesSpecialChapterTitles() {
        val result = parseRows(
            row(
                "Bonus",
                "$base/lecture-en-ligne/Bonus_100.html"
            ),
            row(
                "Chapitre 12 - Epilogue",
                "$base/lecture-en-ligne/Test_120.html"
            )
        )

        assertEquals("Epilogue", result.first().title)
        assertEquals(12f, result.first().number)

        assertEquals("Bonus", result.last().title)
        assertEquals(0f, result.last().number)
    }

    @Test
    fun removesDuplicateChapters() {
        val chapter = row(
            "Chapitre 1",
            "$base/lecture-en-ligne/Test_1.html"
        )

        assertEquals(
            1,
            parseRows(chapter, chapter).size
        )
    }

    @Test
    fun rejectsInvalidChapterUrls() {
        val result = parseRows(
            row(
                "Chapitre 1",
                "https://example.org/lecture-en-ligne/Test_1.html"
            ),
            row(
                "Chapitre 2",
                "$base/publications/Test_2.html"
            ),
            row(
                "Chapitre 3",
                "$base/lecture-en-ligne/invalid.html"
            )
        )

        assertTrue(result.isEmpty())
    }

    @Test
    fun handlesEmptyChapterList() {
        assertTrue(
            parser.parse(
                Jsoup.parse("<html></html>", base)
            ).isEmpty()
        )
    }

    @Test
    fun doesNotUseCommentLinksAsChapters() {
        val doc = Jsoup.parse(
            """
            <ul>
                <li class="chapitre">
                    <a class="a_news_comment"
                       href="$base/publications/Test_123.html">
                       13
                    </a>
                </li>
            </ul>
            """.trimIndent(),
            base
        )

        assertTrue(parser.parse(doc).isEmpty())
    }
}