package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.model.*
import java.util.concurrent.TimeUnit

class LireScanMetadataLiveTest {

    @Test
    @EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_LS_METADATA",
        matches = "1"
    )
    fun validateMetadata() = runBlocking {
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                println("HTTP ${response.code} ${chain.request().url}")
                response
            }
            .build()

        val parser = LireScan(
            PepperCarrotFrTest.Context(client)
        )

        val options = parser.getFilterOptions()

        val results = parser.getList(
            0,
            SortOrder.UPDATED,
            MangaListFilter(query = "Tokyo Revengers")
        )

        val manga = results.first {
            it.title.equals("Tokyo Revengers", true)
        }

        val details = parser.getDetails(manga)

        println("TITRE : ${details.title}")
        println("ID : ${details.id}")
        println("STATUT : ${details.state}")
        println("AUTEURS : ${details.authors}")
        println("DESCRIPTION : ${details.description}")
        println("GENRES : ${details.tags}")
        println("CHAPITRES : ${details.chapters?.size}")

        check(details.id == manga.id)

        check(!details.description.isNullOrBlank())

        check(!details.chapters.isNullOrEmpty())

        val expected = setOf("3", "19", "43", "113")
        val actual = details.tags.map { it.key }.toSet()

        check(actual.containsAll(expected)) {
            "Genres manquants : ${expected - actual}"
        }

        check(details.tags.all { it in options.availableTags })

        check(details.authors.none {
            it.equals("Lire-Manga", true)
        })

        println("METADATA LIRESCAN VALIDEE")
    }
}