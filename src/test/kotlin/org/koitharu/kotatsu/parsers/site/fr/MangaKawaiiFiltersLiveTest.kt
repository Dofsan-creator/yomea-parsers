package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.model.*
import java.util.concurrent.TimeUnit

class MangaKawaiiFiltersLiveTest {

    @Test
    @EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_MK_FILTERS",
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

        val parser = MangaKawaii(
            PepperCarrotFrTest.Context(client)
        )

        val options = parser.getFilterOptions()

        println("GENRES : ${options.availableTags.size}")
        println("STATUTS : ${options.availableStates}")
        println("TYPES : ${options.availableContentTypes}")

        check(options.availableTags.size >= 30)
        check(options.availableStates.size == 4)
        check(options.availableContentTypes.size == 6)

        val action = options.availableTags.first {
            it.key == "action"
        }

        val aventure = options.availableTags.first {
            it.key == "aventure"
        }

        val romance = options.availableTags.first {
            it.key == "romance"
        }

        val errors = mutableListOf<String>()

        suspend fun verify(
            name: String,
            order: SortOrder,
            filter: MangaListFilter,
            requireResults: Boolean = true,
            pagination: Boolean = false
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

                    check(duplicates.isEmpty())
                }
            } catch (e: Exception) {
                errors.add("$name : ${e.message}")
            }

            kotlinx.coroutines.delay(800)
        }

        for (order in parser.availableSortOrders) {
            verify(
                "TRI $order",
                order,
                MangaListFilter()
            )
        }

        val filters = linkedMapOf(
            "GENRE ACTION" to MangaListFilter(
                tags = setOf(action)
            ),
            "GENRES MULTIPLES" to MangaListFilter(
                tags = setOf(action, aventure)
            ),
            "EXCLUSION" to MangaListFilter(
                tags = setOf(action),
                tagsExclude = setOf(romance)
            ),
            "TERMINE" to MangaListFilter(
                states = setOf(MangaState.FINISHED)
            ),
            "MANHWA" to MangaListFilter(
                types = setOf(ContentType.MANHWA)
            ),
            "ANNEE 2024" to MangaListFilter(
                year = 2024
            ),
            "AUTEUR" to MangaListFilter(
                author = "Oda"
            ),
            "RECHERCHE COMBINEE" to MangaListFilter(
                query = "solo",
                tags = setOf(action)
            )
        )

        for ((name, filter) in filters) {
            verify(
                name,
                SortOrder.UPDATED,
                filter,
                requireResults = false,
                pagination = name == "GENRE ACTION" ||
                    name == "RECHERCHE COMBINEE"
            )
        }

        check(errors.isEmpty()) {
            errors.joinToString("\n")
        }

        println("AUDIT MANGAKAWAII TERMINE")
    }
}