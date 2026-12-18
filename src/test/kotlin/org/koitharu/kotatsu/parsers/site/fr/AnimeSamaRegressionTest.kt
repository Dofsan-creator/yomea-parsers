package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.generateUid

class AnimeSamaRegressionTest {

    private fun parser(
        responder: (HttpUrl) -> String
    ): AnimeSama {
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

        return AnimeSama(
            PepperCarrotFrTest.Context(client)
        )
    }

    private fun card(
        slug: String,
        title: String = slug,
        badge: String = "scan"
    ): String = """
        <a class="as-carte-lien"
           href="https://anime-sama.tv/catalogue/$slug/">
            <div class="as-carte-image">
                <img src="https://anime-sama.tv/cover.jpg">
            </div>
            <h3 class="as-carte-titre">$title</h3>
            <span class="as-badge-$badge"></span>
        </a>
    """.trimIndent()

    @Test
    fun simpleSearchPreservesWorkingRoute() =
        runBlocking<Unit> {

        val requests = mutableListOf<HttpUrl>()

        val parser = parser { url ->
            requests.add(url)

            card("one-piece", "One Piece") +
            card("solo-leveling", "Solo Leveling", "webtoon") +
            card("anime-only", "Anime", "anime")
        }

        val items = parser.getList(
            0,
            SortOrder.ADDED,
            MangaListFilter(query = "solo")
        )

        val url = requests.single()

        assertEquals("/catalogue/", url.encodedPath)
        assertEquals("solo", url.queryParameter("search"))
        assertEquals(
            listOf("Scans"),
            url.queryParameterValues("type[]")
        )

        assertNull(url.queryParameter("tri"))
        assertNull(url.queryParameter("page"))
        assertNull(url.queryParameter("search_text"))

        assertEquals(
            setOf("One Piece", "Solo Leveling"),
            items.map { it.title }.toSet()
        )
    }

    @Test
    fun dynamicGenresAndStates() = runBlocking<Unit> {

        val parser = parser {
            """
            <input name="genre[]" value="Action">
            <input name="genre[]" value="Romance">
            <input name="genre[]" value="Action">
            <input name="genre[]" value="">
            """.trimIndent()
        }

        val options = parser.getFilterOptions()

        assertEquals(
            setOf("Action", "Romance"),
            options.availableTags.map { it.key }.toSet()
        )

        assertEquals(
            setOf(MangaState.ONGOING, MangaState.FINISHED),
            options.availableStates
        )
    }

    @Test
    fun sortingAndAdvancedFilters() = runBlocking<Unit> {

        val requests = mutableListOf<HttpUrl>()

        val parser = parser { url ->
            requests.add(url)
            card("test")
        }

        val action = MangaTag(
            key = "Action",
            title = "Action",
            source = MangaParserSource.ANIMESAMA
        )

        val romance = MangaTag(
            key = "Romance",
            title = "Romance",
            source = MangaParserSource.ANIMESAMA
        )

        val sorts = mapOf(
            SortOrder.ADDED to "ajout",
            SortOrder.ALPHABETICAL to "titre",
            SortOrder.RELEVANCE to "pertinence",
            SortOrder.NEWEST to "recent",
            SortOrder.NEWEST_ASC to "ancien",
            SortOrder.RATING to "note"
        )

        for ((order, value) in sorts) {

            parser.getList(
                0, order, MangaListFilter()
            )

            assertEquals(
                value,
                requests.last().queryParameter("tri")
            )
        }

        parser.getList(
            0,
            SortOrder.ADDED,
            MangaListFilter(
                query = "test",
                tags = setOf(action),
                tagsExclude = setOf(romance),
                states = setOf(MangaState.FINISHED)
            )
        )

        val url = requests.last()

        assertEquals(
            setOf("Scans", "Webtoon"),
            url.queryParameterValues("type[]").toSet()
        )

        assertEquals("test", url.queryParameter("search"))
        assertEquals("Action", url.queryParameter("genre[]"))
        assertEquals("Romance", url.queryParameter("genre_ex[]"))

        assertEquals(
            "Termin\u00e9",
            url.queryParameter("current[]")
        )
    }

    @Test
    fun paginationAndStableIds() = runBlocking<Unit> {

        val requests = mutableListOf<Int>()

        val parser = parser { url ->

            val page = url.queryParameter("page")
                ?.toIntOrNull() ?: 1

            requests.add(page)

            when (page) {
                1 -> card("first") +
                     card("first") +
                     card("second", badge = "webtoon") +
                     """<a href="?page=2">Suivant</a>"""

                2 -> card("third")

                else -> error("Unexpected page $page")
            }
        }

        val filter = MangaListFilter()

        val first = parser.getList(
            0, SortOrder.ADDED, filter
        )

        val second = parser.getList(
            first.size, SortOrder.ADDED, filter
        )

        val third = parser.getList(
            first.size + second.size,
            SortOrder.ADDED,
            filter
        )

        assertEquals(2, first.size)
        assertEquals(1, second.size)
        assertTrue(third.isEmpty())

        assertEquals(listOf(1, 2), requests)

        val all = first + second

        assertEquals(3, all.distinctBy { it.id }.size)

        assertEquals(
            parser.generateUid(
                "https://anime-sama.tv/catalogue/first"
            ),
            first.first().id
        )
    }

    @Test
    fun editionsAndMetadata() = runBlocking<Unit> {

        val parser = parser { url ->

            when (url.encodedPath) {

                "/catalogue/" ->
                    card("test", "Test")

                "/catalogue/test" ->
                    """
                    <meta name="description"
                          content="Test description">
                    <meta itemprop="image"
                          content="https://anime-sama.tv/new.jpg">
                    <h1 id="titreOeuvre">Test</h1>
                    <div id="titreAlter">Alias, Test</div>
                    <script>
                    panneauScan("nom","scan/vf");
                    panneauScan("Couleur","scan/vf");
                    panneauScan("Original","scan_nb/vf");
                    panneauScan("Original","scan_nb/vf");
                    panneauScan("Absent","scan_absent/vf");
                    </script>
                    """.trimIndent()

                "/catalogue/test/scan/vf/" ->
                    """<h1 id="titreOeuvre">Test Color</h1>"""

                "/catalogue/test/scan_nb/vf/" ->
                    """<h1 id="titreOeuvre">Test</h1>"""

                "/catalogue/test/scan_absent/vf/" ->
                    """<h1 id="titreOeuvre">Absent</h1>"""

                "/s2/scans/get_nb_chap_et_img.php" ->
                    when (url.queryParameter("oeuvre")) {
                        "Test Color" -> """{"1":5,"2":8,"3":0}"""
                        "Test" -> """{"1":4,"2":6}"""
                        "Absent" -> """{"error":"not found"}"""
                        else -> error("Unexpected edition")
                    }

                else -> error("Unexpected URL $url")
            }
        }

        val manga = parser.getList(
            0,
            SortOrder.ADDED,
            MangaListFilter(query = "test")
        ).single()

        val details = parser.getDetails(manga)
        val chapters = requireNotNull(details.chapters)

        assertEquals(manga.id, details.id)
        assertEquals("Test description", details.description)
        assertTrue(details.altTitles.contains("Alias"))

        assertEquals(4, chapters.size)
        assertEquals(4, chapters.distinctBy { it.id }.size)

        assertEquals(
            setOf("Couleur", "Original"),
            chapters.map { it.branch }.toSet()
        )

        assertEquals(
            listOf(1f, 2f),
            chapters.filter {
                it.branch == "Couleur"
            }.map { it.number }
        )
    }

    @Test
    fun unavailableWorkReturnsNoChapters() =
        runBlocking<Unit> {

        val parser = parser { url ->
            when (url.encodedPath) {

                "/catalogue/" ->
                    card("unavailable")

                "/catalogue/unavailable" ->
                    """<h1 id="titreOeuvre">Unavailable</h1>"""

                "/catalogue/unavailable/scan/vf/" ->
                    """<h1 id="titreOeuvre">Unavailable</h1>"""

                "/s2/scans/get_nb_chap_et_img.php" ->
                    """{"error":"not found"}"""

                else -> error("Unexpected URL $url")
            }
        }

        val manga = parser.getList(
            0, SortOrder.ADDED, MangaListFilter()
        ).single()

        val details = parser.getDetails(manga)

        assertEquals(manga.id, details.id)
        assertTrue(requireNotNull(details.chapters).isEmpty())
    }

    @Test
    fun searchStopsWithoutRepeatedRequest() =
        runBlocking<Unit> {

        var requests = 0

        val parser = parser {
            requests++
            card("test")
        }

        val filter = MangaListFilter(query = "test")

        val first = parser.getList(
            0, SortOrder.RELEVANCE, filter
        )

        val second = parser.getList(
            first.size, SortOrder.RELEVANCE, filter
        )

        assertEquals(1, first.size)
        assertTrue(second.isEmpty())
        assertEquals(1, requests)
    }
}