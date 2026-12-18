package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.model.*
import java.util.concurrent.TimeUnit

class PoseidonScansLiveTest {

    @Test
    @EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_POSEIDON",
        matches = "1"
    )
    fun filtersAndMetadata() = runBlocking {

        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                println("HTTP ${response.code} ${chain.request().url}")
                response
            }
            .build()

        val context = PepperCarrotFrTest.Context(client)
        val parser = context.newParserInstance(
            MangaParserSource.POSEIDONSCANS
        )

        val options = parser.getFilterOptions()

        println("GENRES: ${options.availableTags.size}")
        println("STATUTS: ${options.availableStates}")
        println("TRIS: ${parser.availableSortOrders}")

        check(options.availableTags.size >= 30)
        check(options.availableStates.size == 4)
        check(parser.availableSortOrders.size == 4)

        val action = options.availableTags.first {
            it.title.equals("Action", true)
        }

        val sortedLists = mutableSetOf<List<Long>>()

        for (order in parser.availableSortOrders) {
            delay(1000)

            val items = parser.getList(
                0, order, MangaListFilter()
            )

            check(items.isNotEmpty())
            check(items.distinctBy { it.id }.size == items.size)

            sortedLists.add(items.map { it.id })

            println("TRI $order : ${items.size}")
        }

        check(sortedLists.size > 1)

        val genreFilter = MangaListFilter(
            tags = setOf(action)
        )

        delay(1000)

        val first = parser.getList(
            0, SortOrder.UPDATED, genreFilter
        )

        delay(1000)

        val second = parser.getList(
            first.size, SortOrder.UPDATED, genreFilter
        )

        check(first.isNotEmpty())
        check(second.isNotEmpty())

        val duplicates = first.map { it.id }.toSet()
            .intersect(second.map { it.id }.toSet())

        check(duplicates.isEmpty())

        println("ACTION: ${first.size} + ${second.size}")
        println("DOUBLONS: ${duplicates.size}")

        for (state in options.availableStates) {
            delay(1000)

            val items = parser.getList(
                0,
                SortOrder.UPDATED,
                MangaListFilter(states = setOf(state))
            )

            println("STATUT $state : ${items.size}")

            if (state == MangaState.ONGOING ||
                state == MangaState.FINISHED) {
                check(items.isNotEmpty())
            }
        }

        delay(1000)

        val combined = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(
                tags = setOf(action),
                states = setOf(MangaState.ONGOING)
            )
        )

        check(combined.isNotEmpty())
        println("FILTRES COMBINES: ${combined.size}")

        delay(1000)

        val search = parser.getList(
            0,
            SortOrder.UPDATED,
            MangaListFilter(query = "omniscient")
        )

        val manga = search.first {
            it.title.contains("omniscient", true)
        }

        delay(1000)

        val details = parser.getDetails(manga)

        check(details.id == manga.id)
        check(!details.description.isNullOrBlank())
        check(details.tags.isNotEmpty())
        check(!details.chapters.isNullOrEmpty())

        check(details.authors.none {
            it.equals("Non sp\u00e9cifi\u00e9", true) ||
                it.equals("Inconnu", true) ||
                it.equals("null", true)
        })

        println("TITRE: ${details.title}")
        println("ID STABLE: ${details.id == manga.id}")
        println("GENRES DETAIL: ${details.tags}")
        println("AUTEURS: ${details.authors}")
        println("STATUT DETAIL: ${details.state}")
        println("NOTE: ${details.rating}")
        println("DESCRIPTION: ${details.description}")
        println("CHAPITRES: ${details.chapters?.size}")

        println("VALIDATION POSEIDON TERMINEE")
    }
}