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

internal class ScanMangaDetailsIntegrationTest {

    private class Fixture {

        val catalogueRequests = AtomicInteger(0)
        val detailsRequests = AtomicInteger(0)



        private val catalogue by lazy {
            ScanMangaFixtures.catalogue
                .readText(Charsets.UTF_8)
        }

        private val details by lazy {
            ScanMangaFixtures.details
                .readText(Charsets.UTF_8)
        }

        private val client = OkHttpClient.Builder()
            .addInterceptor { chain ->

                val request = chain.request()

                assertEquals(
                    "m.scan-manga.com",
                    request.url.host
                )

                val path = request.url.encodedPath

                val html = when {

                    path == "/scanlation/liste_series.html" -> {
                        catalogueRequests.incrementAndGet()
                        catalogue
                    }

                    path == "/16296-86845/Colorist.html" -> {
                        detailsRequests.incrementAndGet()
                        details
                    }

                    else -> error(
                        "Unexpected request: $path"
                    )
                }

                Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(
                        html.toResponseBody(
                            "text/html; charset=utf-8"
                                .toMediaType()
                        )
                    )
                    .build()
            }.build()

        val parser = ScanManga(
            PepperCarrotFrTest.Context(client)
        )

        suspend fun findColorist(): Manga =
            parser.getList(
                0,
                SortOrder.ALPHABETICAL,
                MangaListFilter(query = "Colorist")
            ).single()
    }

    @Test
    fun loadsCompleteMangaDetails() = runBlocking<Unit> {

        val fixture = Fixture()

        val manga = fixture.findColorist()
        val details = fixture.parser.getDetails(manga)

        assertEquals("Colorist", details.title)
        assertEquals(manga.id, details.id)
        assertEquals(manga.source, details.source)
        assertEquals(manga.publicUrl, details.publicUrl)

        assertFalse(details.coverUrl.isNullOrBlank())
        assertFalse(details.description.isNullOrBlank())
        assertTrue(details.authors.isNotEmpty())
        assertTrue(details.tags.isNotEmpty())

        assertEquals(MangaState.ONGOING, details.state)

        val chapters = requireNotNull(details.chapters)

        assertEquals(52, chapters.size)

        assertEquals(
            (1..52).map { it.toFloat() },
            chapters.map { it.number }
        )

        assertEquals(
            52,
            chapters.map { it.id }.toSet().size
        )

        assertTrue(
            chapters.all { it.source == manga.source }
        )

        println("FICHE COMPLETE : OK")
        println("TITRE : ${details.title}")
        println("COUVERTURE : ${details.coverUrl}")
        println("AUTEURS : ${details.authors}")
        println("GENRES : ${details.tags.map { it.title }}")
        println("NOTE : ${details.rating}")
        println("CHAPITRES : ${chapters.size}")
    }

    @Test
    fun loadsDetailsWithoutExtraChapterRequests() =
        runBlocking<Unit> {

            val fixture = Fixture()

            val manga = fixture.findColorist()
            val details = fixture.parser.getDetails(manga)

            assertEquals(52, details.chapters?.size)

            assertEquals(
                1,
                fixture.catalogueRequests.get()
            )

            assertEquals(
                1,
                fixture.detailsRequests.get()
            )

            println("REQUETES CATALOGUE : 1")
            println("REQUETES FICHE : 1")
            println("REQUETES CHAPITRES SUPPLEMENTAIRES : 0")
        }

    @Test
    fun preservesChapterIdentifiersAcrossRefresh() =
        runBlocking<Unit> {

            val fixture = Fixture()
            val manga = fixture.findColorist()

            val first = requireNotNull(
                fixture.parser.getDetails(manga).chapters
            )

            val second = requireNotNull(
                fixture.parser.getDetails(manga).chapters
            )

            assertEquals(52, first.size)

            assertEquals(
                first.map { it.id },
                second.map { it.id }
            )

            assertEquals(
                first.map { it.url },
                second.map { it.url }
            )

            assertTrue(
                second.all { it.uploadDate == 0L }
            )

            println("STABILITE CHAPITRES : OK")
            println("DATES INCONNUES NON INVENTEES : OK")
        }

    @Test
    fun reusesCachedCoverWithoutExtraRequests() =
        runBlocking<Unit> {

            val fixture = Fixture()
            val manga = fixture.findColorist()

            val details = fixture.parser.getDetails(manga)
            val cover = requireNotNull(details.coverUrl)

            assertTrue(cover.isNotBlank())

            val refreshed = fixture.findColorist()

            assertEquals(manga.id, refreshed.id)
            assertEquals(cover, refreshed.coverUrl)

            assertEquals(1, fixture.catalogueRequests.get())
            assertEquals(1, fixture.detailsRequests.get())

            println("CACHE COUVERTURE : OK")
            println("REQUETES SUPPLEMENTAIRES : 0")
        }
}