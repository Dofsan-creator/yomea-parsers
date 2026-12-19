package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanManga

internal class ScanMangaReaderTest {

    private val client = OkHttpClient.Builder()
        .addInterceptor {
            error("Unexpected HTTP request")
        }
        .build()

    private val parser = ScanManga(
        PepperCarrotFrTest.Context(client)
    )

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

    private suspend fun reject(url: String) {
        val failure = runCatching {
            parser.getPages(chapter(url))
        }.exceptionOrNull()

        assertTrue(
            failure is IllegalArgumentException,
            "Expected invalid URL rejection: $failure"
        )
    }

    @Test
    fun rejectsForeignDomain() = runBlocking<Unit> {
        reject(
            "https://example.org/lecture-en-ligne/Test_1.html"
        )
    }

    @Test
    fun rejectsInsecureHttp() = runBlocking<Unit> {
        reject(
            "http://www.scan-manga.com/lecture-en-ligne/Test_1.html"
        )
    }

    @Test
    fun rejectsInvalidReaderPath() = runBlocking<Unit> {
        reject(
            "https://www.scan-manga.com/publications/Test_1.html"
        )
    }

    @Test
    fun rejectsUnexpectedPort() = runBlocking<Unit> {
        reject(
            "https://www.scan-manga.com:8080/lecture-en-ligne/Test_1.html"
        )
    }

    @Test
    fun rejectsDeceptiveDomain() = runBlocking<Unit> {
        reject(
            "https://www.scan-manga.com.example.org/lecture-en-ligne/Test_1.html"
        )
    }

    @Test
    fun rejectsEmbeddedCredentials() = runBlocking<Unit> {
        reject(
            "https://test@www.scan-manga.com/lecture-en-ligne/Test_1.html"
        )
    }
}