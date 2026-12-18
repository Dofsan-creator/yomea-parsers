package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.site.madara.fr.AstralManga
import java.io.IOException

class AstralMangaRegressionTest {

    private val parser = AstralManga(
        PepperCarrotFrTest.Context(
            OkHttpClient.Builder().build()
        )
    )

    private fun image(index: Int): JSONObject =
        JSONObject()
            .put("id", "image-$index")
            .put("chapterId", "test-chapter")
            .put("orderId", index)
            .put(
                "link",
                "https://example.org/page-$index.png"
            )

    private fun fixture(vararg indices: Int): JSONArray =
        JSONArray().apply {
            indices.forEach { put(image(it)) }
        }

    @Test
    fun thirteenPagesAndStableIds() {
        val input = fixture(
            *(0..12).reversed().toList().toIntArray()
        )

        val pages = parser.validateReaderPages(
            "test-chapter", input
        )

        assertEquals(13, pages.size)
        assertEquals(13, pages.map { it.id }.distinct().size)

        assertEquals(
            (0..12).map {
                "https://example.org/page-$it.png"
            },
            pages.map { it.url }
        )

        assertEquals(
            pages,
            parser.validateReaderPages("test-chapter", input)
        )
    }

    @Test
    fun rejectsEmptyChapter() {
        assertThrows(IOException::class.java) {
            parser.validateReaderPages(
                "test-chapter", JSONArray()
            )
        }
    }

    @Test
    fun rejectsDuplicatePages() {
        assertThrows(IOException::class.java) {
            parser.validateReaderPages(
                "test-chapter", fixture(0, 1, 1)
            )
        }
    }

    @Test
    fun rejectsMissingPages() {
        assertThrows(IOException::class.java) {
            parser.validateReaderPages(
                "test-chapter", fixture(0, 2)
            )
        }
    }

    @Test
    fun rejectsWrongChapter() {
        assertThrows(IOException::class.java) {
            parser.validateReaderPages(
                "another-chapter", fixture(0)
            )
        }
    }

    @Test
    fun rejectsInsecureImageUrl() {
        val input = JSONArray().put(
            image(0).put(
                "link", "http://example.org/page.png"
            )
        )

        assertThrows(IOException::class.java) {
            parser.validateReaderPages(
                "test-chapter", input
            )
        }
    }

    @Test
    fun rejectsDuplicateImageIds() {
        val input = JSONArray()
            .put(image(0))
            .put(image(1).put("id", "image-0"))

        assertThrows(IOException::class.java) {
            parser.validateReaderPages(
                "test-chapter", input
            )
        }
    }
}