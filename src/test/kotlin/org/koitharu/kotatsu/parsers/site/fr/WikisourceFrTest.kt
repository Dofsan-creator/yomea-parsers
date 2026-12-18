package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.jsoup.Jsoup
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.newLinkResolver
import java.io.IOException

class WikisourceFrTest {
    private fun client(handler: (Request) -> String): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request()
            check(request.url.isHttps && request.url.host == "fr.wikisource.org")
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(handler(request).toResponseBody("application/json".toMediaType())).build()
        }.build()

    @Test fun curatedCatalogueAndReadingContract() = runBlocking<Unit> {
        val ctx = PepperCarrotFrTest.Context(client { request ->
            assertEquals("/w/api.php", request.url.encodedPath)
            assertEquals("parse", request.url.queryParameter("action"))
            assertTrue(request.url.queryParameter("page").orEmpty().contains("Chat botté"))
            JSONObject().put("parse", JSONObject().put("revid", 123L)
                .put("text", "<p>Exemple de texte français.</p><script>bad()</script><img src='https://example.org/p.png'>")).toString()
        })
        val parser = WikisourceFr(ctx)
        assertEquals(ContentType.BOOK, parser.source.contentType)
        val all = parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter())
        assertEquals(4, all.size)
        assertEquals(4, all.map { it.id }.distinct().size)
        assertTrue(parser.getList(1, SortOrder.ALPHABETICAL, MangaListFilter()).isEmpty())
        assertEquals(2, parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter(author = "perrault")).size)
        val book = parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter(query = "chat botte")).single()
        val details = parser.getDetails(book)
        assertEquals(book.id, details.id)
        val page = parser.getPages(details.chapters!!.single()).single()
        val prefix = "data:text/html;charset=utf-8;base64,"
        val data = parser.getPageUrl(page)
        assertTrue(data.startsWith(prefix))
        val html = String(ctx.decodeBase64(data.removePrefix(prefix)), Charsets.UTF_8)
        val doc = Jsoup.parse(html)
        assertTrue(doc.text().contains("Exemple de texte français."))
        assertTrue(doc.text().contains("Wikisource"))
        assertTrue(doc.select("script,img").isEmpty())
        assertTrue(doc.select("a").any { it.attr("href").contains("oldid=123") })
    }

    @Test fun sharedLinksRestoreCuratedBooksWithoutNetwork() = runBlocking<Unit> {
        val ctx = PepperCarrotFrTest.Context(client { error("Link resolution must be local") })
        val parser = WikisourceFr(ctx)
        for (book in parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter())) {
            val resolved = requireNotNull(ctx.newLinkResolver(book.publicUrl + "#texte").getManga())
            assertEquals(book.id, resolved.id)
            assertEquals(book.url, resolved.url)
            assertEquals(book.publicUrl, resolved.publicUrl)
            assertEquals(book.title, resolved.title)
            assertEquals(parser.getDetails(book).chapters, resolved.chapters)
        }
    }

    @Test fun catalogueFilteringIsLocalAndRespectsContentType() = runBlocking<Unit> {
        val parser = WikisourceFr(PepperCarrotFrTest.Context(client { error("Catalogue filtering must be local") }))
        assertEquals(4, parser.getList(0, SortOrder.ALPHABETICAL,
            MangaListFilter(types = setOf(ContentType.BOOK))).size)
        assertTrue(parser.getList(0, SortOrder.ALPHABETICAL,
            MangaListFilter(types = setOf(ContentType.COMICS))).isEmpty())
        assertTrue(parser.getList(0, SortOrder.ALPHABETICAL,
            MangaListFilter(author = "auteur absent")).isEmpty())
        assertEquals(1, parser.getList(0, SortOrder.ALPHABETICAL,
            MangaListFilter(query = "CHAT BOTTE", author = "PERRAULT")).size)
    }

    @Test fun catalogueRespectsLanguageAndFinishedStateWithoutNetwork() = runBlocking<Unit> {
        val parser = WikisourceFr(PepperCarrotFrTest.Context(client { error("Catalogue filtering must be local") }))
        val matching = MangaListFilter(
            locale = java.util.Locale.forLanguageTag("fr-CI"),
            states = setOf(MangaState.FINISHED),
            query = "CHAT BOTTE",
            author = "PERRAULT",
        )
        val book = parser.getList(0, SortOrder.ALPHABETICAL, matching).single()
        val options = parser.getFilterOptions()
        assertEquals(setOf(MangaState.FINISHED), options.availableStates)
        assertEquals(setOf(ContentType.BOOK), options.availableContentTypes)
        assertTrue(options.availableContentRating.isEmpty())
        assertTrue(parser.filterCapabilities.isSearchWithFiltersSupported)
        assertEquals(book.id, parser.getList(0, SortOrder.ALPHABETICAL,
            matching.copy(locale = java.util.Locale.ROOT)).single().id)
        assertTrue(parser.getList(0, SortOrder.ALPHABETICAL,
            matching.copy(locale = java.util.Locale.ENGLISH)).isEmpty())
        assertTrue(parser.getList(0, SortOrder.ALPHABETICAL,
            matching.copy(states = setOf(MangaState.ONGOING))).isEmpty())
    }

    @Test fun apiErrorDoesNotBecomeAnEmptyBook() {
        val parser = WikisourceFr(PepperCarrotFrTest.Context(client { """{"error":{"code":"maxlag"}}""" }))
        assertThrows(IOException::class.java) {
            runBlocking {
                val book = parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter()).first()
                parser.getPageUrl(parser.getPages(parser.getDetails(book).chapters!!.single()).single())
            }
        }
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "YOMEA_LIVE_WIKISOURCE", matches = "1")
    fun officialTexts() = runBlocking<Unit> {
        val ctx = PepperCarrotFrTest.Context(OkHttpClient.Builder()
            .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(40, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(false)
            .addInterceptor { chain ->
                check(chain.request().url.host == "fr.wikisource.org" && chain.request().url.isHttps)
                chain.proceed(chain.request())
            }.build())
        val parser = WikisourceFr(ctx)
        for (book in parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter())) {
            val data = parser.getPageUrl(parser.getPages(parser.getDetails(book).chapters!!.single()).single())
            val html = String(ctx.decodeBase64(data.substringAfter(",")), Charsets.UTF_8)
            val doc = Jsoup.parse(html)
            val body = doc.body().children().filter { it.tagName() != "hr" && !it.text().startsWith("Source :") }
                .joinToString(" ") { it.text() }
            assertTrue(body.length > 200, "Missing text: " + book.title)
            println(book.title + ": text returned, " + body.length + " characters")
        }
    }
}
