package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.MediaType.Companion.toMediaType
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.util.generateUid
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mangareader.fr.RevolutionScantrad

class MangAnimEDenRegressionTest {

    private fun card(
        id: Int,
        title: String,
        genres: String,
        state: String,
        rating: String,
    ) = """
        <a class="manga-card" href="/catalogue/series/$id/">
            <h3 class="manga-title">$title</h3>
            <img class="manga-image" src="/covers/$id.jpg">
            <span class="badge-status">$state</span>
            <span class="badge-rating">$rating</span>
            <div class="manga-meta">$genres</div>
        </a>
    """.trimIndent()

    private val first = card(
        13, "Solo_Leveling", "Action, Fantasy",
        "Termin\u00e9", "4"
    )

    private val second = card(
        14, "Solo Leveling Ragnarok", "Action, Aventure",
        "En cours", "5"
    )

    private val third = card(
        16, "Nano Machine", "Action, Combat",
        "En cours", "3"
    )

    private fun parser(
        handler: (okhttp3.HttpUrl) -> String
    ): RevolutionScantrad {

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->

                val request = chain.request()

                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        handler(request.url).toResponseBody(
                            "text/html; charset=utf-8"
                                .toMediaType()
                        )
                    )
                    .build()
            }.build()

        return RevolutionScantrad(
            PepperCarrotFrTest.Context(client)
        )
    }

    @Test
    fun catalogueAndStableIds() = runBlocking {

        val parser = parser {
            first + second + third + first
        }

        val list = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter()
        )

        check(list.size == 3)

        check(list.map { it.title } == listOf(
            "Nano Machine",
            "Solo Leveling",
            "Solo Leveling Ragnarok"
        ))

        check(list.all {
            it.id == parser.generateUid("/" + it.url)
        })

        check(list.all {
            !it.coverUrl.isNullOrBlank()
        })
    }

    @Test
    fun searchAndPagination() = runBlocking {

        var requests = 0

        val parser = parser { url ->
            requests++
            check(url.queryParameter("q") == "solo")
            first + second
        }

        val filter = MangaListFilter(query = "solo")

        val list = parser.getList(
            0, SortOrder.ALPHABETICAL, filter
        )

        check(list.size == 2)

        val next = parser.getList(
            list.size,
            SortOrder.ALPHABETICAL,
            filter
        )

        check(next.isEmpty())
        check(requests == 1)
    }

    @Test
    fun dynamicFilters() = runBlocking {

        val parser = parser {
            first + second + third
        }

        val options = parser.getFilterOptions()

        check(options.availableTags.size == 4)

        check(options.availableStates == setOf(
            MangaState.ONGOING,
            MangaState.FINISHED
        ))
    }

    @Test
    fun combinedFilters() = runBlocking {

        val parser = parser {
            first + second + third
        }

        val options = parser.getFilterOptions()

        val action = options.availableTags.first {
            it.key == "action"
        }

        val fantasy = options.availableTags.first {
            it.key == "fantasy"
        }

        val combat = options.availableTags.first {
            it.key == "combat"
        }

        val result = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(
                tags = setOf(action),
                tagsExclude = setOf(fantasy, combat),
                states = setOf(MangaState.ONGOING)
            )
        )

        check(result.size == 1)
        check(result.first().title == "Solo Leveling Ragnarok")

        val multiple = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(
                tags = setOf(action, fantasy)
            )
        )

        check(multiple.size == 1)
        check(multiple.first().title == "Solo Leveling")
    }

    @Test
    fun ratingSorts() = runBlocking {

        val parser = parser {
            first + second + third
        }

        val descending = parser.getList(
            0, SortOrder.RATING, MangaListFilter()
        )

        val ascending = parser.getList(
            0, SortOrder.RATING_ASC, MangaListFilter()
        )

        check(descending.map { it.rating } ==
            descending.map { it.rating }.sortedDescending())

        check(ascending.map { it.rating } ==
            ascending.map { it.rating }.sorted())
    }

    @Test
    fun chapterNumbersAndMetadata() = runBlocking {

        val parser = parser { url ->

            if (url.encodedPath == "/catalogue/") {
                first
            } else {
                """
                <h1 class="detail-title">Solo_Leveling</h1>

                <img class="detail-image" src="/cover.jpg">

                <div class="detail-genres">
                    <span class="genre-tag">Action</span>
                    <span class="genre-tag">Fantasy</span>
                </div>

                <div class="detail-stats">
                    <span class="stat-item">Auteur Test</span>
                </div>

                <span class="badge-status-pill">
                    Termin&eacute;
                </span>

                <span id="average-rating-display">4.5</span>

                <div id="info">
                    <div class="info-content-box">
                        Synopsis de test
                    </div>
                </div>

                <div id="chapters">

                    <a class="chapter-item" href="/chapter/2/">
                        <span class="chapter-date">12 Dec 2026</span>
                    </a>

                    <a class="chapter-item" href="/chapter/0/">
                        <span class="chapter-date">10 Dec 2026</span>
                    </a>

                    <a class="chapter-item" href="/chapter/1.5/">
                        <span class="chapter-date">11 Dec 2026</span>
                    </a>

                    <a class="chapter-item" href="/chapter/2/">
                        <span class="chapter-date">12 Dec 2026</span>
                    </a>

                </div>
                """.trimIndent()
            }
        }

        val manga = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter()
        ).single()

        val details = parser.getDetails(manga)
        val chapters = details.chapters.orEmpty()

        check(details.id == manga.id)
        check(details.title == "Solo Leveling")
        check(details.description == "Synopsis de test")
        check(details.authors.contains("Auteur Test"))
        check(details.tags.size == 2)
        check(details.state == MangaState.FINISHED)
        check(details.rating == 0.9f)

        check(chapters.map { it.number } ==
            listOf(0f, 1.5f, 2f))

        check(chapters.all { it.uploadDate > 0 })
        check(chapters.distinctBy { it.id }.size == 3)
    }
}