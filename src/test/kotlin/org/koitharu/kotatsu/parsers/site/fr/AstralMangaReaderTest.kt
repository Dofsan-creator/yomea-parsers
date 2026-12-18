package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.madara.fr.AstralManga
import java.io.IOException

class AstralMangaReaderTest {

    private val chapterUrl =
        "/manga/test-manga-url/chapter/test-chapter"

    private fun chapter() = MangaChapter(
        id = 123L,
        title = "Chapitre 1",
        number = 1f,
        volume = 0,
        url = chapterUrl,
        scanlator = null,
        uploadDate = 1577836800000L,
        branch = null,
        source = MangaParserSource.ASTRALMANGA,
    )

    private fun html(
        locked: Boolean = false,
        privateManga: Boolean = false,
        wrongManga: Boolean = false,
        empty: Boolean = false,
    ): String {

        val images = JSONArray()

        if (!empty) {
            for (index in 12 downTo 0) {
                images.put(
                    JSONObject()
                        .put("id", "image-$index")
                        .put("chapterId", "test-chapter")
                        .put("orderId", index)
                        .put(
                            "link",
                            "https://example.org/page-$index.png"
                        )
                )
            }
        }

        val chapter = JSONObject()
            .put("id", "test-chapter")
            .put("mangaId", "test-manga")
            .put("isPrivate", false)
            .put("isLocked", locked)
            .put("publishDate", "2020-01-01T00:00:00.000Z")
            .put("images", images)

        val manga = JSONObject()
            .put(
                "id",
                if (wrongManga) "wrong-manga" else "test-manga"
            )
            .put("urlId", "test-manga-url")
            .put("isPrivate", privateManga)

        val payload = JSONObject()
            .put("chapter", chapter)
            .put("manga", manga)

        val flight = JSONArray()
            .put(1)
            .put(payload.toString())

        return "<html><body><script>" +
            "self.__next_f.push($flight);" +
            "</script></body></html>"
    }

    private fun parser(html: String): AstralManga {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->

                assertEquals(
                    "astral-manga.fr",
                    chain.request().url.host
                )

                assertEquals(
                    chapterUrl,
                    chain.request().url.encodedPath
                )

                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        html.toResponseBody(
                            "text/html; charset=utf-8".toMediaType()
                        )
                    )
                    .build()
            }
            .build()

        return AstralManga(
            PepperCarrotFrTest.Context(client)
        )
    }

    @Test
    fun readsThirteenOrderedPages() {
        runBlocking {
            val parser = parser(html())
            val pages = parser.getPages(chapter())

            assertEquals(13, pages.size)
            assertEquals(13, pages.map { it.id }.distinct().size)

            assertEquals(
                (0..12).map {
                    "https://example.org/page-$it.png"
                },
                pages.map { it.url }
            )

            assertEquals(
                pages.map { it.id },
                parser.getPages(chapter()).map { it.id }
            )
        }
    }

    @Test
    fun rejectsLockedChapter() {
        assertThrows(IOException::class.java) {
            runBlocking {
                parser(html(locked = true)).getPages(chapter())
            }
        }
    }

    @Test
    fun rejectsPrivateManga() {
        assertThrows(IOException::class.java) {
            runBlocking {
                parser(html(privateManga = true)).getPages(chapter())
            }
        }
    }

    @Test
    fun rejectsWrongManga() {
        assertThrows(IOException::class.java) {
            runBlocking {
                parser(html(wrongManga = true)).getPages(chapter())
            }
        }
    }

    @Test
    fun rejectsEmptyChapter() {
        assertThrows(IOException::class.java) {
            runBlocking {
                parser(html(empty = true)).getPages(chapter())
            }
        }
    }

    @Test
    fun rejectsMissingReaderData() {
        assertThrows(IOException::class.java) {
            runBlocking {
                parser("<html></html>").getPages(chapter())
            }
        }
    }
}