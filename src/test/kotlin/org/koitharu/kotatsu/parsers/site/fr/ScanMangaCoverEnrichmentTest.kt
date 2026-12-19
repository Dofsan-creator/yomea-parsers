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
import java.util.concurrent.atomic.AtomicInteger

internal class ScanMangaCoverEnrichmentTest {

    @Test
    fun enrichesCachesLimitsAndStopsOnRefusal() =
        runBlocking<Unit> {

            val requests = AtomicInteger(0)
            var blocked = false

            val catalogue = """
                <html>
                <head>
                    <title>Scantrad | Scan-Manga</title>
                </head>
                <body>
                ${(1..8).joinToString("") { i ->
                    """
                    <div class="listing shonenlisting">
                        <a href="/${990000 + i}/CoverTest$i.html">
                            CoverTest$i
                        </a>
                    </div>
                    """
                }}
                </body>
                </html>
            """.trimIndent()

            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->

                    val request = chain.request()

                    assertEquals(
                        "m.scan-manga.com",
                        request.url.host
                    )

                    val isCatalogue =
                        request.url.encodedPath ==
                            "/scanlation/liste_series.html"

                    if (!isCatalogue) {
                        requests.incrementAndGet()
                    }

                    val status = if (
                        !isCatalogue && blocked
                    ) 403 else 200

                    val html = when {
                        isCatalogue -> catalogue

                        blocked -> """
                            <html>
                            <title>Access denied</title>
                            <body>Access denied</body>
                            </html>
                        """

                        else -> """
                            <html>
                            <head>
                                <title>Test | Scan-Manga</title>
                                <meta property="og:image"
                                    content="https://static.scan-manga.com/img/manga/Test.jpg">
                            </head>
                            <body>
                                <div id="carouselTOPContainer">
                                    Test
                                </div>
                            </body>
                            </html>
                        """
                    }

                    Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(status)
                        .message(
                            if (status == 200) "OK"
                            else "Forbidden"
                        )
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

            val mangas = parser.getList(
                0,
                SortOrder.ALPHABETICAL,
                MangaListFilter()
            )

            assertEquals(8, mangas.size)
            assertTrue(mangas.all {
                it.coverUrl.isNullOrBlank()
            })
            assertEquals(0, requests.get())

            val first = parser.enrichCovers(mangas)

            assertEquals(8, first.size)
            assertEquals(4, requests.get())
            assertEquals(4, first.count {
                !it.coverUrl.isNullOrBlank()
            })

            println("COUVERTURES AUTOMATIQUES : OK")
            println("LIMITE DE 4 REQUETES : OK")

            val cached = parser.enrichCovers(
                mangas.take(4)
            )

            assertEquals(4, requests.get())
            assertTrue(cached.all {
                !it.coverUrl.isNullOrBlank()
            })

            println("CACHE SANS REQUETE : OK")

            blocked = true

            val refused = parser.enrichCovers(mangas)

            assertEquals(5, requests.get())
            assertEquals(8, refused.size)

            val after = parser.enrichCovers(mangas)

            assertEquals(5, requests.get())
            assertEquals(8, after.size)
            assertEquals(
                mangas.map { it.id },
                after.map { it.id }
            )

            println("ARRET HTTP 403 : OK")
            println("CATALOGUE CONSERVE : OK")
        }
}