package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.bitmap.Bitmap
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanManga
import java.util.concurrent.atomic.AtomicInteger

internal class ScanMangaDynamicCatalogueTest {

    private val shell = """
        <html>
        <head><title>Scantrad | Scan-Manga</title></head>
        <body><div id="catalogue"></div></body>
        </html>
    """.trimIndent()

    private val rendered = """
        <html>
        <head><title>Scantrad | Scan-Manga</title></head>
        <body>
            <div class="listing seinenlisting">
                <a href="/15445/Test.html">Test Manga</a>
            </div>
            <div class="listing shonenlisting">
                <a href="/828/Alpha.html">Alpha</a>
            </div>
        </body>
        </html>
    """.trimIndent()

    private class Fixture(
        html: String,
        private val jsResult: String?
    ) {
        val requests = AtomicInteger(0)
        val evaluations = AtomicInteger(0)

        private val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                requests.incrementAndGet()

                val request = chain.request()

                assertEquals(
                    "www.scan-manga.com",
                    request.url.host
                )

                assertEquals(
                    "/scanlation/liste_series.html",
                    request.url.encodedPath
                )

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

        private val baseContext =
            PepperCarrotFrTest.Context(client)

        private val context = object : MangaLoaderContext() {

            override val httpClient get() = client

            override val parsers get() = baseContext.parsers

            override val cookieJar get() = baseContext.cookieJar

            override fun getConfig(source: MangaSource) =
                baseContext.getConfig(source)

            override fun getDefaultUserAgent() =
                baseContext.getDefaultUserAgent()

            @Deprecated("Test")
            override suspend fun evaluateJs(
                script: String
            ): String? = error("Unexpected legacy JS call")

            override suspend fun evaluateJs(
                baseUrl: String,
                script: String,
                timeout: Long
            ): String? {
                evaluations.incrementAndGet()

                assertEquals(
                    "https://www.scan-manga.com/scanlation/liste_series.html",
                    baseUrl
                )

                assertEquals(25000L, timeout)

                assertTrue(script.contains(".listing"))
                assertTrue(script.contains("SCANMANGA_ACCESS_RESTRICTED"))

                return jsResult
            }

            override fun createBitmap(
                width: Int,
                height: Int
            ) = baseContext.createBitmap(width, height)

            override fun redrawImageResponse(
                response: Response,
                redraw: (Bitmap) -> Bitmap
            ): Response = response
        }

        val parser = ScanManga(context)

        suspend fun load(query: String? = null) =
            parser.getList(
                0,
                SortOrder.ALPHABETICAL,
                MangaListFilter(query = query)
            )
    }

    @Test
    fun staticCatalogueDoesNotExecuteJavascript() = runBlocking<Unit> {
        val fixture = Fixture(rendered, null)

        assertEquals(2, fixture.load().size)
        assertEquals(1, fixture.requests.get())
        assertEquals(0, fixture.evaluations.get())
    }

    @Test
    fun loadsDynamicCatalogue() = runBlocking<Unit> {
        val fixture = Fixture(shell, rendered)

        val result = fixture.load()

        assertEquals(2, result.size)
        assertTrue(result.any { it.title == "Test Manga" })
        assertTrue(result.any { it.title == "Alpha" })
        assertEquals(1, fixture.evaluations.get())
    }

    @Test
    fun decodesJsonEncodedHtml() = runBlocking<Unit> {
        val encoded = org.json.JSONObject.quote(rendered)

        val fixture = Fixture(shell, encoded)

        assertEquals(2, fixture.load().size)
        assertEquals(1, fixture.evaluations.get())
    }

    @Test
    fun cachesRenderedCatalogue() = runBlocking<Unit> {
        val fixture = Fixture(shell, rendered)

        assertEquals(2, fixture.load().size)
        assertEquals(1, fixture.load("Alpha").size)

        assertEquals(1, fixture.requests.get())
        assertEquals(1, fixture.evaluations.get())
    }

    @Test
    fun handlesNullJavascriptResult() = runBlocking<Unit> {
        val fixture = Fixture(shell, null)

        val failure = runCatching {
            fixture.load()
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals(1, fixture.evaluations.get())
    }

    @Test
    fun doesNotRenderBlockedPage() = runBlocking<Unit> {
        val blocked = """
            <html>
            <head><title>Attention Required</title></head>
            <body>Sorry, you have been blocked</body>
            </html>
        """.trimIndent()

        val fixture = Fixture(blocked, rendered)

        val failure = runCatching {
            fixture.load()
        }.exceptionOrNull()

        assertNotNull(failure)
        assertEquals(0, fixture.evaluations.get())
    }

    @Test
    fun stopsWhenWebViewReportsRestriction() = runBlocking<Unit> {
        val fixture = Fixture(
            shell,
            "SCANMANGA_ACCESS_RESTRICTED"
        )

        val failure = runCatching {
            fixture.load()
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)

        assertTrue(
            failure?.message.orEmpty().contains("access restricted")
        )

        assertEquals(1, fixture.evaluations.get())
    }

    @Test
    fun doesNotRenderUnknownPage() = runBlocking<Unit> {
        val unknown = """
            <html>
            <head><title>Unknown page</title></head>
            <body>Unexpected content</body>
            </html>
        """.trimIndent()

        val fixture = Fixture(unknown, rendered)

        val failure = runCatching {
            fixture.load()
        }.exceptionOrNull()

        assertNotNull(failure)
        assertEquals(0, fixture.evaluations.get())
    }
}