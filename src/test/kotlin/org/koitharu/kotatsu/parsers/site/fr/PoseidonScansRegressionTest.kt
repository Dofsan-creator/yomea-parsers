package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.generateUid

class PoseidonScansRegressionTest {

    private fun parser(
        responder: (HttpUrl) -> String
    ): PoseidonScans {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()

                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        responder(request.url).toResponseBody(
                            "text/html; charset=utf-8".toMediaType()
                        )
                    )
                    .build()
            }
            .build()

        return PoseidonScans(
            PepperCarrotFrTest.Context(client)
        )
    }

    private fun card(slug: String): String =
        """
        <a href="/serie/$slug">
            <h2>Test $slug</h2>
            <img src="/cover.jpg" alt="Cover">
        </a>
        """.trimIndent()

    @Test
    fun dynamicFilterOptions() = runBlocking<Unit> {
        val parser = parser { url ->
            assertEquals("/series", url.encodedPath)

            """
            <script>
            self.__next_f.push([1,"{\"allTags\":[\"Action\",\"Magie\",\"Action\"]}"])
            </script>
            """.trimIndent()
        }

        val options = parser.getFilterOptions()

        assertEquals(
            setOf("Action", "Magie"),
            options.availableTags.map { it.key }.toSet()
        )

        assertEquals(
            setOf(
                MangaState.ONGOING,
                MangaState.FINISHED,
                MangaState.PAUSED,
                MangaState.ABANDONED
            ),
            options.availableStates
        )

        assertFalse(
            parser.filterCapabilities.isMultipleTagsSupported
        )

        assertFalse(
            parser.filterCapabilities.isSearchWithFiltersSupported
        )
    }

    @Test
    fun sortingAndFilterParameters() = runBlocking<Unit> {
        val requests = mutableListOf<HttpUrl>()

        val parser = parser { url ->
            requests.add(url)
            card("test")
        }

        val sorts = mapOf(
            SortOrder.UPDATED to "latest_chapter",
            SortOrder.POPULARITY to "popular",
            SortOrder.ALPHABETICAL to "alpha",
            SortOrder.ADDED to "recent"
        )

        for ((order, expected) in sorts) {
            parser.getList(0, order, MangaListFilter())

            assertEquals(
                expected,
                requests.last().queryParameter("sortBy")
            )
        }

        val tag = MangaTag(
            key = "Action",
            title = "Action",
            source = parser.source
        )

        parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(
                tags = setOf(tag),
                states = setOf(MangaState.FINISHED)
            )
        )

        val url = requests.last()

        assertEquals("Action", url.queryParameter("tags"))
        assertEquals("termin\u00e9", url.queryParameter("status"))
        assertEquals("alpha", url.queryParameter("sortBy"))

        parser.getList(
            0,
            SortOrder.UPDATED,
            MangaListFilter(query = "solo")
        )

        assertEquals(
            "solo",
            requests.last().queryParameter("search")
        )
    }

    @Test
    fun paginationAndStableIds() = runBlocking<Unit> {
        val pages = mutableListOf<String>()

        val parser = parser { url ->
            val page = url.queryParameter("page") ?: error("No page")

            pages.add(page)

            when (page) {
                "1" -> card("alpha") +
                    card("alpha") +
                    card("beta")

                "2" -> card("gamma")

                else -> "<html></html>"
            }
        }

        val filter = MangaListFilter()

        val first = parser.getList(
            0, SortOrder.UPDATED, filter
        )

        val second = parser.getList(
            first.size, SortOrder.UPDATED, filter
        )

        val third = parser.getList(
            first.size + second.size,
            SortOrder.UPDATED,
            filter
        )

        assertEquals(2, first.size)
        assertEquals(1, second.size)
        assertTrue(third.isEmpty())

        assertEquals(
            listOf("1", "2", "3"),
            pages
        )

        val all = first + second

        assertEquals(3, all.map { it.id }.distinct().size)

        for (manga in all) {
            assertEquals(
                parser.generateUid(manga.url),
                manga.id
            )
        }
    }

    @Test
    fun rejectsUnsupportedFilters() {
        val parser = parser {
            error("Invalid filter must not trigger HTTP")
        }

        val action = MangaTag(
            key = "Action",
            title = "Action",
            source = parser.source
        )

        val magic = MangaTag(
            key = "Magie",
            title = "Magie",
            source = parser.source
        )

        val filters = listOf(
            MangaListFilter(
                tags = setOf(action, magic)
            ),
            MangaListFilter(
                states = setOf(
                    MangaState.ONGOING,
                    MangaState.FINISHED
                )
            ),
            MangaListFilter(
                query = "solo",
                tags = setOf(action)
            ),
            MangaListFilter(
                types = setOf(ContentType.MANHWA)
            )
        )

        for (filter in filters) {
            assertThrows(
                IllegalArgumentException::class.java
            ) {
                runBlocking {
                    parser.getList(
                        0,
                        SortOrder.UPDATED,
                        filter
                    )
                }
            }
        }
    }
}