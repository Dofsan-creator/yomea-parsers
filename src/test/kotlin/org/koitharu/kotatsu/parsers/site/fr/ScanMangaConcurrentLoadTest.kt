package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanManga
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaCatalogue
import java.util.concurrent.atomic.AtomicInteger

internal class ScanMangaConcurrentLoadTest {

    private val html = buildString {
        append("<html><body>")
        repeat(100) { index ->
            append(
                """<div class="listing shonenlisting">
                <a href="/${990000 + index}/Test.html">
                Manga ${index.toString().padStart(3, '0')}
                </a></div>"""
            )
        }
        append("</body></html>")
    }

    @Test
    fun concurrentLoadsUseSingleRequest() = runBlocking<Unit> {
        val requests = AtomicInteger(0)

        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                requests.incrementAndGet()

                Thread.sleep(200)

                Response.Builder()
                    .request(chain.request())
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

        val context = PepperCarrotFrTest.Context(client)

        val results = withTimeout(15000L) {
            coroutineScope {
                List(32) {
                    async(Dispatchers.Default) {
                        ScanManga(context).getList(
                            0,
                            SortOrder.ALPHABETICAL,
                            MangaListFilter()
                        )
                    }
                }.awaitAll()
            }
        }

        assertEquals(32, results.size)
        assertEquals(1, requests.get())

        val expected = results.first().map { it.id }

        assertEquals(30, expected.size)

        results.forEach {
            assertEquals(expected, it.map { manga -> manga.id })
        }

        println("CHARGEMENTS_SIMULTANES=32")
        println("REQUETES_HTTP_SIMULEES=${requests.get()}")
        println("CATALOGUES_IDENTIQUES=OK")
    }

    @Test
    fun unfilteredCatalogueReusesSortedList() = runBlocking<Unit> {
        val engine = ScanMangaCatalogue()

        val entries = engine.catalogue {
            org.jsoup.Jsoup.parse(
                html,
                "https://m.scan-manga.com/scanlation/liste_series.html"
            )
        }

        val filtered = engine.filterEntries(entries)

        assertEquals(100, filtered.size)
        assertSame(entries, filtered)

        println("REUTILISATION_LISTE_TRIEE=OK")
    }

    @Test
    fun descendingOrderPreservesEntries() = runBlocking<Unit> {
        val engine = ScanMangaCatalogue()

        val entries = engine.catalogue {
            org.jsoup.Jsoup.parse(
                html,
                "https://m.scan-manga.com/scanlation/liste_series.html"
            )
        }

        val descending = engine.filterEntries(
            entries,
            descending = true
        )

        assertEquals(entries.reversed(), descending)
        assertEquals(100, descending.size)

        println("TRI_DESCENDANT=OK")
    }

    @Test
    fun searchRemainsFunctional() = runBlocking<Unit> {
        val engine = ScanMangaCatalogue()

        val entries = engine.catalogue {
            org.jsoup.Jsoup.parse(
                html,
                "https://m.scan-manga.com/scanlation/liste_series.html"
            )
        }

        val result = engine.filterEntries(
            entries,
            query = "Manga 042"
        )

        assertEquals(1, result.size)
        assertEquals("Manga 042", result.single().title)

        println("RECHERCHE_APRES_OPTIMISATION=OK")
    }
}