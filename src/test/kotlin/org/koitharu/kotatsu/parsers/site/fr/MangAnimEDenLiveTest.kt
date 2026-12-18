package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.model.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assumptions.assumeTrue
import java.util.concurrent.TimeUnit

class MangAnimEDenLiveTest {

    @Test
    fun catalogueSearchAndDetails() = runBlocking {

        assumeTrue(
            System.getenv("YOMEA_LIVE_MANGANIMEDEN") == "1"
        )

        val client = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(false)
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                println(
                    "HTTP ${response.code} ${response.request.url}"
                )
                response
            }
            .build()

        val context = PepperCarrotFrTest.Context(client)

        val parser = context.newParserInstance(
            MangaParserSource.REVOLUTIONSCANTRAD
        )

        val catalogue = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter()
        )

        check(catalogue.isNotEmpty()) {
            "Catalogue vide"
        }

        check(catalogue.distinctBy { it.id }.size ==
            catalogue.size)

        check(catalogue.all {
            it.title.isNotBlank() &&
            !it.coverUrl.isNullOrBlank()
        })

        println("CATALOGUE=${catalogue.size}")

        val descending = parser.getList(
            0,
            SortOrder.ALPHABETICAL_DESC,
            MangaListFilter()
        )

        check(catalogue.map { it.id }.toSet() ==
            descending.map { it.id }.toSet())

        check(catalogue.map { it.title.lowercase() } ==
            catalogue.map { it.title.lowercase() }.sorted())

        check(descending.map { it.title.lowercase() } ==
            descending.map { it.title.lowercase() }
                .sortedDescending())

        println("TRIS=OK")

        val options = parser.getFilterOptions()

        check(options.availableTags.isNotEmpty())
        check(options.availableStates.isNotEmpty())

        println("GENRES=${options.availableTags.size}")
        println("STATUTS=${options.availableStates}")

        val action = options.availableTags.first {
            it.key == "action"
        }

        val filtered = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(tags = setOf(action))
        )

        check(filtered.isNotEmpty())
        check(filtered.all {
            manga -> manga.tags.any { it.key == action.key }
        })

        println("FILTRE_ACTION=${filtered.size}")

        val excluded = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(tagsExclude = setOf(action))
        )

        check(excluded.none {
            manga -> manga.tags.any { it.key == action.key }
        })

        check(filtered.size + excluded.size == catalogue.size)

        println("EXCLUSION_ACTION=${excluded.size}")

        for (state in options.availableStates) {

            val result = parser.getList(
                0,
                SortOrder.ALPHABETICAL,
                MangaListFilter(states = setOf(state))
            )

            check(result.isNotEmpty())
            check(result.all { it.state == state })

            println("FILTRE_STATUT=$state : ${result.size}")
        }

        val rated = parser.getList(
            0,
            SortOrder.RATING,
            MangaListFilter()
        )

        val ratings = rated.map { it.rating }
            .filter { it != RATING_UNKNOWN }

        check(ratings.isNotEmpty())
        check(ratings == ratings.sortedDescending())

        println("TRI_NOTE=OK")

        val combined = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(
                query = "solo",
                tags = setOf(action)
            )
        )

        check(combined.isNotEmpty())

        check(combined.all { manga ->
            manga.title.contains("solo", ignoreCase = true) &&
                manga.tags.any { it.key == action.key }
        })

        println("RECHERCHE_COMBINEE=${combined.size}")
        println("FILTRES_V4=OK")


        val next = parser.getList(
            catalogue.size,
            SortOrder.ALPHABETICAL,
            MangaListFilter()
        )

        check(next.isEmpty()) {
            "Pagination dupliquee"
        }

        println("PAGINATION=OK")

        val search = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(query = "solo")
        )

        check(search.isNotEmpty()) {
            "Recherche vide"
        }

        check(search.any {
            it.title.contains(
                "Solo Leveling",
                ignoreCase = true
            )
        })

        println("RECHERCHE=${search.size}")

        for (item in search) {
            val original = catalogue.find {
                it.title.equals(
                    item.title,
                    ignoreCase = true
                )
            }

            if (original != null) {
                check(original.id == item.id) {
                    "Identifiant instable : ${item.title}"
                }
            }
        }

        println("IDENTIFIANTS=OK")

        var total = 0
        val errors = mutableListOf<String>()

        for (manga in catalogue) {
            try {
                val details = parser.getDetails(manga)

                check(details.id == manga.id)

                val chapters = details.chapters.orEmpty()

                check(chapters.isNotEmpty()) {
                    "Aucun chapitre"
                }

                check(chapters.distinctBy { it.id }.size ==
                    chapters.size)

                check(chapters.all {
                    it.number.isFinite() &&
                    it.number >= 0f
                })

                check(chapters.map { it.number } ==
                    chapters.map { it.number }.sorted())

                total += chapters.size

                println(
                    "OEUVRE=${details.title}" +
                    " | CHAPITRES=${chapters.size}" +
                    " | PREMIER=${chapters.first().number}" +
                    " | DERNIER=${chapters.last().number}" +
                    " | DATES=${chapters.count { it.uploadDate > 0 }}" +
                    " | GENRES=${details.tags.map { it.title }}" +
                    " | AUTEURS=${details.authors}" +
                    " | STATUT=${details.state}" +
                    " | NOTE=${details.rating}" +
                    " | SYNOPSIS=${!details.description.isNullOrBlank()}"
                )

            } catch (e: Exception) {
                errors.add("${manga.title}: ${e.message}")
                println("ERREUR=${manga.title}: ${e.message}")
            }

            kotlinx.coroutines.delay(1000)
        }

        println("TOTAL_CHAPITRES=$total")
        println("TOTAL_ERREURS=${errors.size}")

        check(errors.isEmpty()) {
            errors.joinToString("\n")
        }
    }
}