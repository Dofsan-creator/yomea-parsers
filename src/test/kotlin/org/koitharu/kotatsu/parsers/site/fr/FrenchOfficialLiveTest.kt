package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.all.MangaPlusParser
import org.koitharu.kotatsu.parsers.site.all.WebtoonsParser
import org.koitharu.kotatsu.parsers.site.hotcomics.fr.TooMicsFr
import java.util.concurrent.TimeUnit

class FrenchOfficialLiveTest {

    @Test
    @EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_OFFICIAL",
        matches = "1"
    )
    fun officialMetadata() = runBlocking<Unit> {

        val context = PepperCarrotFrTest.Context(
            OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(35, TimeUnit.SECONDS)
                .addInterceptor { chain ->
                    val request = chain.request()
                    val response = chain.proceed(request)
                    println("HTTP ${response.code} ${request.url}")
                    response
                }
                .build()
        )

        val parsers = listOf(
            MangaPlusParser.French(context),
            WebtoonsParser.French(context),
            TooMicsFr(context)
        )

        val errors = mutableListOf<String>()

        for (parser in parsers) {
            val name = parser.source.name
            println("\n========== $name ==========")

            try {
                val order = parser.availableSortOrders.first()
                val catalogue = parser.getList(
                    0, order, MangaListFilter()
                )

                println("CATALOGUE: ${catalogue.size}")

                val book = catalogue.firstOrNull {
                    it.title.isNotBlank()
                } ?: error("Catalogue vide")

                println("TITRE: ${book.title}")

                if (parser.filterCapabilities.isSearchSupported) {
                    val results = parser.getList(
                        0, order,
                        MangaListFilter(query = book.title)
                    )
                    println("RECHERCHE: ${results.size}")
                    check(results.any { it.id == book.id }) {
                        "Titre absent des resultats"
                    }
                } else {
                    println("RECHERCHE: NON IMPLEMENTEE")
                }

                val details = parser.getDetails(book)
                val chapters = details.chapters.orEmpty()

                println("CHAPITRES: ${chapters.size}")

                check(chapters.isNotEmpty()) {
                    "Liste des chapitres vide"
                }

            } catch (e: Exception) {
                val message = "$name : ${e.javaClass.simpleName} : ${e.message}"
                errors.add(message)
                println("ECHEC: $message")
            }
        }

        check(errors.isEmpty()) {
            errors.joinToString("\n")
        }
    }
}
