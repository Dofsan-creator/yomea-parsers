package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.model.*
import java.util.concurrent.TimeUnit

class LireScanFiltersLiveTest {

    @Test
    @EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_LS_FILTERS",
        matches = "1"
    )
    fun validateFilters() = runBlocking {
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                val response = chain.proceed(request)
                println("HTTP ${response.code} ${request.url}")
                response
            }
            .build()

        val parser = LireScan(
            PepperCarrotFrTest.Context(client)
        )

        val options = parser.getFilterOptions()

        println("GENRES : ${options.availableTags.size}")
        println("STATUTS : ${options.availableStates}")
        println("TYPES : ${options.availableContentTypes}")
        println("TRIS : ${parser.availableSortOrders}")

        check(options.availableTags.size >= 100)
        check(options.availableStates.size == 3)
        check(options.availableContentTypes.size == 4)
        check(parser.availableSortOrders.size == 5)

        val action = options.availableTags.first {
            it.key == "3"
        }

        val aventure = options.availableTags.first {
            it.key == "16"
        }

        println("GENRE ACTION : $action")
        println("GENRE AVENTURE : $aventure")

        val errors = mutableListOf<String>()

        suspend fun verify(
            name: String,
            order: SortOrder,
            filter: MangaListFilter,
            pagination: Boolean = false,
            requireResults: Boolean = true
        ) {
            try {
                val first = parser.getList(0, order, filter)

                println("$name : ${first.size} resultats")
                println("TITRES : ${first.take(5).map { it.title }}")

                if (requireResults) {
                    check(first.isNotEmpty()) {
                        "$name : catalogue vide"
                    }
                }

                check(first.map { it.id }.distinct().size == first.size)

                if (pagination && first.isNotEmpty()) {
                    val second = parser.getList(
                        first.size, order, filter
                    )

                    val duplicates = first.map { it.id }.toSet()
                        .intersect(second.map { it.id }.toSet())

                    println(
                        "$name : page2=${second.size}, " +
                            "doublons=${duplicates.size}"
                    )

                    check(second.isNotEmpty()) {
                        "$name : deuxieme page vide"
                    }

                    check(duplicates.isEmpty()) {
                        "$name : pagination repetee"
                    }
                }
            } catch (e: Exception) {
                errors.add("$name : ${e.message}")
            }

            delay(1000)
        }

        for (order in parser.availableSortOrders) {
            verify(
                "TRI $order",
                order,
                MangaListFilter()
            )
        }

        verify(
            "GENRE ACTION",
            SortOrder.UPDATED,
            MangaListFilter(tags = setOf(action)),
            pagination = true
        )

        verify(
            "GENRES MULTIPLES",
            SortOrder.UPDATED,
            MangaListFilter(
                tags = setOf(action, aventure)
            )
        )

        for (state in options.availableStates) {
            verify(
                "STATUT $state",
                SortOrder.UPDATED,
                MangaListFilter(states = setOf(state)),
                requireResults = false
            )
        }

        for (type in options.availableContentTypes) {
            verify(
                "TYPE $type",
                SortOrder.UPDATED,
                MangaListFilter(types = setOf(type)),
                requireResults = false
            )
        }

        verify(
            "FILTRES COMBINES",
            SortOrder.ALPHABETICAL,
            MangaListFilter(
                tags = setOf(action),
                types = setOf(ContentType.MANGA),
                states = setOf(MangaState.ONGOING)
            )
        )

        verify(
            "RECHERCHE EXISTANTE",
            SortOrder.UPDATED,
            MangaListFilter(query = "manga"),
            pagination = true
        )

        check(errors.isEmpty()) {
            errors.joinToString("\n")
        }

        println("AUDIT LIRESCAN TERMINE")
    }
}