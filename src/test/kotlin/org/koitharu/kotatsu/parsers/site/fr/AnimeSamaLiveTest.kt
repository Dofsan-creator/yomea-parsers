package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.model.*
import java.util.concurrent.TimeUnit

class AnimeSamaLiveTest {

    @Test
    @EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_ANIMESAMA",
        matches = "1"
    )
    fun editionsAndChapters() = runBlocking<Unit> {

        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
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
            MangaParserSource.ANIMESAMA
        )

        val errors = mutableListOf<String>()

        for (title in listOf(
            "One Piece",
            "Solo Leveling",
            "07 Ghost"
        )) {
            try {
                println("\n===== $title =====")

                val results = parser.getList(
                    0,
                    SortOrder.UPDATED,
                    MangaListFilter(query = title)
                )

                println("RECHERCHE: ${results.size}")

                val manga = results.firstOrNull {
                    it.title.equals(title, ignoreCase = true)
                } ?: error("Titre exact introuvable")

                delay(1500)

                val details = parser.getDetails(manga)
                val chapters = details.chapters.orEmpty()

                println("TITRE: ${details.title}")
                println("ID STABLE: ${manga.id == details.id}")
                println("CHAPITRES: ${chapters.size}")

                check(manga.id == details.id)

                check(
                    chapters.map { it.id }.distinct().size ==
                        chapters.size
                ) {
                    "Identifiants dupliques"
                }

                val branches = chapters.groupBy {
                    it.branch ?: "Principale"
                }

                for ((branch, items) in branches) {
                    println("EDITION: $branch")
                    println("TOTAL: ${items.size}")
                    println("PREMIER: ${items.first().number}")
                    println("DERNIER: ${items.last().number}")
                }

                if (title != "07 Ghost") {
                    check(chapters.isNotEmpty()) {
                        "Aucun chapitre disponible"
                    }

                    check(branches.size >= 2) {
                        "Editions multiples non detectees"
                    }
                }

                if (title == "07 Ghost") {
                    println(
                        "DISPONIBILITE: ${chapters.isNotEmpty()}"
                    )
                }

            } catch (e: Exception) {
                errors.add("$title : ${e.message}")
                println("ECHEC: ${e.message}")
            }

            delay(2000)
        }

        check(errors.isEmpty()) {
            errors.joinToString("\n")
        }

        println("VALIDATION ANIMESAMA TERMINEE")
    }
}