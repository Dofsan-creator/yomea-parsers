package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.model.*
import java.util.concurrent.TimeUnit

class AnimeSamaFiltersLiveTest {

    @Test
    @EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_ANIMESAMA",
        matches = "1"
    )
    fun filtersAndPagination() = runBlocking<Unit> {

        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                println("HTTP ${response.code} ${response.request.url}")
                response
            }
            .build()

        val context = PepperCarrotFrTest.Context(client)

        val parser = context.newParserInstance(
            MangaParserSource.ANIMESAMA
        )

        val options = parser.getFilterOptions()

        println("GENRES: ${options.availableTags.size}")
        println("STATUTS: ${options.availableStates.size}")

        check(options.availableTags.size >= 100)
        check(options.availableStates.size == 2)

        for (order in parser.availableSortOrders) {
            val items = parser.getList(
                0, order, MangaListFilter()
            )

            println("TRI $order : ${items.size}")
            check(items.isNotEmpty())
            delay(1000)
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
            SortOrder.ADDED, filter
        )

        val all = first + second + third

        println(
            "PAGINATION: ${first.size}/${second.size}/${third.size}"
        )

        println(
            "DOUBLONS: ${all.size - all.distinctBy { it.id }.size}"
        )

        check(first.isNotEmpty())
        check(second.isNotEmpty())
        check(third.isNotEmpty())
        check(all.distinctBy { it.id }.size == all.size)

        val action = options.availableTags.first {
            it.title.equals("Action", true)
        }

        val romance = options.availableTags.first {
            it.title.equals("Romance", true)
        }

        val filters = listOf(
            "ACTION" to MangaListFilter(
                tags = setOf(action)
            ),
            "MULTIPLE" to MangaListFilter(
                tags = setOf(action, romance)
            ),
            "EXCLUSION" to MangaListFilter(
                tags = setOf(action),
                tagsExclude = setOf(romance)
            ),
            "EN COURS" to MangaListFilter(
                states = setOf(MangaState.ONGOING)
            ),
            "TERMINE" to MangaListFilter(
                states = setOf(MangaState.FINISHED)
            ),
            "RECHERCHE ET GENRE" to MangaListFilter(
                query = "solo",
                tags = setOf(action)
            )
        )

        for ((name, current) in filters) {
            val items = parser.getList(
                0, SortOrder.ADDED, current
            )

            println("$name : ${items.size}")

            check(items.distinctBy { it.id }.size == items.size)
            delay(1000)
        }

        val search = MangaListFilter(query = "solo")

        val searchFirst = parser.getList(
            0, SortOrder.RELEVANCE, search
        )

        check(searchFirst.isNotEmpty())

        val searchSecond = parser.getList(
            searchFirst.size,
            SortOrder.RELEVANCE,
            search
        )

        println(
            "RECHERCHE: ${searchFirst.size}/${searchSecond.size}"
        )

        val searchAll = searchFirst + searchSecond

        check(
            searchAll.distinctBy { it.id }.size ==
                searchAll.size
        )

        println("VALIDATION FILTRES ANIMESAMA TERMINEE")
    }
}