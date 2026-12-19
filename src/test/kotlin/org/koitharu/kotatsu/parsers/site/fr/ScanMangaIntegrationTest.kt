package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanManga
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

internal class ScanMangaIntegrationTest {

    private class Fixture {

        val requests = AtomicInteger(0)

        private val file = ScanMangaFixtures.catalogue

        private val html = file.readText(Charsets.UTF_8)

        private val client = OkHttpClient.Builder()
            .addInterceptor { chain ->

                val request = chain.request()

                assertEquals(
                    "www.scan-manga.com",
                    request.url.host
                )

                assertEquals(
                    "/scanlation/liste_series.html",
                    request.url.encodedPath
                )

                requests.incrementAndGet()

                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        html.toResponseBody(
                            "text/html; charset=utf-8".toMediaType()
                        )
                    )
                    .build()
            }
            .build()

        val parser = ScanManga(
            PepperCarrotFrTest.Context(client)
        )
    }

    @Test
    fun loadsCatalogueThroughParser() = runBlocking<Unit> {

        val fixture = Fixture()

        val result = fixture.parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter()
        )

        assertEquals(30, result.size)

        assertTrue(result.all {
            it.title.isNotBlank() &&
                it.publicUrl.startsWith(
                    "https://www.scan-manga.com/"
                )
        })

        assertEquals(
            30,
            result.map { it.id }.distinct().size
        )

        assertEquals(1, fixture.requests.get())

        println("CATALOGUE PARSEUR: OK")
    }

    @Test
    fun paginatesWithoutDuplicates() = runBlocking<Unit> {

        val fixture = Fixture()
        val parser = fixture.parser

        val first = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter()
        )

        val second = parser.getList(
            30,
            SortOrder.ALPHABETICAL,
            MangaListFilter()
        )

        assertEquals(30, first.size)
        assertEquals(30, second.size)

        assertEquals(
            60,
            (first + second).map { it.id }.distinct().size
        )

        assertEquals(1, fixture.requests.get())

        println("PAGINATION PARSEUR: OK")
        println("CACHE PARSEUR: OK")
    }

    @Test
    fun searchesColorist() = runBlocking<Unit> {

        val fixture = Fixture()

        val result = fixture.parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(query = "COLORIST")
        )

        assertEquals(1, result.size)
        assertEquals("Colorist", result.single().title)

        println("RECHERCHE PARSEUR: OK")
    }

    @Test
    fun filtersPublicationState() = runBlocking<Unit> {

        val fixture = Fixture()

        val result = fixture.parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(
                states = setOf(MangaState.ONGOING)
            )
        )

        assertEquals(30, result.size)

        assertTrue(result.all {
            it.state == MangaState.ONGOING
        })

        println("FILTRE STATUT: OK")
    }

    @Test
    fun filtersDemographic() = runBlocking<Unit> {

        val fixture = Fixture()
        val parser = fixture.parser

        val options = parser.getFilterOptions()

        val shonen = options.availableTags.single {
            it.key == "Shonen"
        }

        val result = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(tags = setOf(shonen))
        )

        assertEquals(30, result.size)

        assertTrue(result.all {
            shonen in it.tags
        })

        println("FILTRE SHONEN: OK")
    }

    @Test
    fun preservesIdentifiersAcrossSearch() = runBlocking<Unit> {

        val fixture = Fixture()
        val parser = fixture.parser

        val first = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter()
        ).first()

        val search = parser.getList(
            0,
            SortOrder.ALPHABETICAL,
            MangaListFilter(query = first.title)
        )

        assertTrue(search.any {
            it.id == first.id &&
                it.url == first.url
        })

        println("STABILITE IDENTIFIANTS: OK")
    }
}