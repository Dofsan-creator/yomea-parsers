package org.koitharu.kotatsu.parsers.site.fr

import org.koitharu.kotatsu.parsers.bitmap.Bitmap
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Response
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanManga
import java.util.concurrent.atomic.AtomicInteger

internal class ScanMangaBrowserActionTest {

    private val requests = AtomicInteger(0)

    private val client = OkHttpClient.Builder()
        .addInterceptor {
            requests.incrementAndGet()
            error("Unexpected HTTP request")
        }
        .build()

    private val baseContext =
        PepperCarrotFrTest.Context(client)

    private class BrowserRequested(
        val targetUrl: String,
        val targetParser: MangaParser
    ) : RuntimeException("Browser requested")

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
        ): String? = null

        override suspend fun evaluateJs(
            baseUrl: String,
            script: String,
            timeout: Long
        ): String? = null

        override fun createBitmap(
            width: Int,
            height: Int
        ) = baseContext.createBitmap(width, height)

        override fun redrawImageResponse(response: Response, redraw: (Bitmap) -> Bitmap): Response = response

        override fun requestBrowserAction(
            parser: MangaParser,
            url: String
        ): Nothing {
            throw BrowserRequested(url, parser)
        }
    }

    private val parser = ScanManga(context)

    private val relativeUrl =
        "/lecture-en-ligne/Colorist-Chapitre-52-FR_596086.html"

    private val absoluteUrl =
        "https://www.scan-manga.com$relativeUrl"

    private fun chapter(url: String) = MangaChapter(
        id = 596086L,
        title = null,
        number = 52f,
        volume = 0,
        url = url,
        scanlator = null,
        uploadDate = 0L,
        branch = null,
        source = MangaParserSource.SCANMANGA,
    )

    private suspend fun capture(
        chapter: MangaChapter
    ): BrowserRequested {

        val failure = runCatching {
            parser.getPages(chapter)
        }.exceptionOrNull()

        assertTrue(
            failure is BrowserRequested,
            "Expected browser action: $failure"
        )

        return failure as BrowserRequested
    }

    @Test
    fun forwardsRelativeChapterUrl() = runBlocking<Unit> {
        val action = capture(chapter(relativeUrl))
        assertEquals("https://m.scan-manga.com$relativeUrl", action.targetUrl)
    }

    @Test
    fun preservesAbsoluteChapterUrl() = runBlocking<Unit> {
        val action = capture(chapter(absoluteUrl))
        assertEquals(absoluteUrl, action.targetUrl)
    }

    @Test
    fun forwardsCorrectParser() = runBlocking<Unit> {
        val action = capture(chapter(relativeUrl))
        assertSame(parser, action.targetParser)
    }

    @Test
    fun requestsBrowserWithoutHttpDownload() = runBlocking<Unit> {
        capture(chapter(relativeUrl))
        assertEquals(0, requests.get())
    }

    @Test
    fun rejectsForeignChapterSource() = runBlocking<Unit> {
        val foreign = chapter(relativeUrl).copy(
            source = MangaParserSource.MANGADEX
        )

        val failure = runCatching {
            parser.getPages(foreign)
        }.exceptionOrNull()

        assertTrue(failure is IllegalArgumentException)
        assertEquals(0, requests.get())
    }
}