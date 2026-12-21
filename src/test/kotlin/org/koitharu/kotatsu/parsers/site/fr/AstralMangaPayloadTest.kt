package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.site.madara.fr.AstralManga
import java.io.IOException

class AstralMangaPayloadTest {

    private val parser = AstralManga(
        PepperCarrotFrTest.Context(
            OkHttpClient.Builder().build()
        )
    )

    private fun manga() = JSONObject()
        .put("id", "test-manga")
        .put("isPrivate", false)

    private fun chapter() = JSONObject()
        .put("id", "test-chapter")
        .put("mangaId", "test-manga")
        .put("isPrivate", false)
        .put("isLocked", false)
        .put("publishDate", "2020-01-01T00:00:00.000Z")
        .put("images", JSONArray().apply {
            for (index in 0..12) {
                put(JSONObject()
                    .put("id", "image-$index")
                    .put("chapterId", "test-chapter")
                    .put("orderId", index)
                    .put("link", "https://example.org/page-$index.png"))
            }
        })

    @Test
    fun acceptsValidChapter() {
        val pages = parser.parseReaderPayload(
            "test-chapter", chapter(), manga()
        )
        assertEquals(13, pages.size)
        assertEquals(13, pages.map { it.id }.distinct().size)
    }

    @Test
    fun acceptsOneBasedPagePositions() {
        val payload = chapter()
        val images = payload.getJSONArray("images")
        for (index in 0 until images.length()) {
            images.getJSONObject(index).put("orderId", index + 1)
        }
        val pages = parser.parseReaderPayload("test-chapter", payload, manga())
        assertEquals((0..12).map { "https://example.org/page-$it.png" }, pages.map { it.url })
    }

    @Test
    fun chapterTitleIgnoresMissingName() {
        assertEquals("Chapitre 0", parser.chapterTitle("0", JSONObject().put("name", JSONObject.NULL)))
        assertEquals("Chapitre 1", parser.chapterTitle("1", JSONObject()))
        assertEquals("Chapitre 2", parser.chapterTitle("2", JSONObject().put("name", "  ")))
        assertEquals(
            "Chapitre 1 - Notre existence.",
            parser.chapterTitle("1", JSONObject().put("name", "Notre existence.")),
        )
    }

    @Test
    fun rejectsWrongChapterId() {
        assertThrows(IOException::class.java) {
            parser.parseReaderPayload(
                "wrong-chapter", chapter(), manga()
            )
        }
    }

    @Test
    fun rejectsWrongMangaId() {
        assertThrows(IOException::class.java) {
            parser.parseReaderPayload(
                "test-chapter",
                chapter(),
                manga().put("id", "wrong-manga")
            )
        }
    }

    @Test
    fun rejectsPrivateManga() {
        assertThrows(IOException::class.java) {
            parser.parseReaderPayload(
                "test-chapter",
                chapter(),
                manga().put("isPrivate", true)
            )
        }
    }

    @Test
    fun rejectsPrivateChapter() {
        assertThrows(IOException::class.java) {
            parser.parseReaderPayload(
                "test-chapter",
                chapter().put("isPrivate", true),
                manga()
            )
        }
    }

    @Test
    fun rejectsLockedChapter() {
        assertThrows(IOException::class.java) {
            parser.parseReaderPayload(
                "test-chapter",
                chapter().put("isLocked", true),
                manga()
            )
        }
    }

    @Test
    fun rejectsFutureChapter() {
        assertThrows(IOException::class.java) {
            parser.parseReaderPayload(
                "test-chapter",
                chapter().put(
                    "publishDate",
                    "2099-01-01T00:00:00.000Z"
                ),
                manga()
            )
        }
    }

    @Test
    fun rejectsInvalidPublicationDate() {
        assertThrows(IOException::class.java) {
            parser.parseReaderPayload(
                "test-chapter",
                chapter().put("publishDate", "invalid"),
                manga()
            )
        }
    }
}