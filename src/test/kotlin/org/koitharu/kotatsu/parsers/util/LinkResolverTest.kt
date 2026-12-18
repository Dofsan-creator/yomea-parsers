package org.koitharu.kotatsu.parsers.util

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.koitharu.kotatsu.parsers.site.fr.PepperCarrotFrTest
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.MangaLoaderContextMock
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import kotlin.time.Duration.Companion.minutes

internal class LinkResolverTest {

	private val context = MangaLoaderContextMock

	@Test
	fun supportedSource() = runTest(timeout = 2.minutes) {
    val mangaId = "00000000-0000-4000-8000-000000000001"
    val chapterId = "00000000-0000-4000-8000-000000000002"

    val client = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        check(request.url.host == "api.mangadex.org")

        val body = when (request.url.encodedPath) {
            "/manga/$mangaId" -> """
                {"result":"ok","data":{
                    "id":"$mangaId",
                    "type":"manga",
                    "attributes":{
                        "title":{"fr":"Yomea Test"},
                        "tags":[],
                        "status":"completed",
                        "contentRating":"safe"
                    },
                    "relationships":[]
                }}
            """.trimIndent()

            "/manga/$mangaId/feed" -> """
                {"result":"ok","total":1,"data":[{
                    "id":"$chapterId",
                    "attributes":{
                        "chapter":"1",
                        "volume":"1",
                        "translatedLanguage":"fr",
                        "title":"Chapitre de test",
                        "publishAt":"2026-01-01T00:00:00+00:00",
                        "externalUrl":null
                    },
                    "relationships":[]
                }]}
            """.trimIndent()

            else -> error("Unexpected request: ${request.url}")
        }

        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody("application/json".toMediaType()))
            .build()
    }.build()

    val ctx = PepperCarrotFrTest.Context(client)
    val resolver = ctx.newLinkResolver("https://mangadex.org/title/$mangaId")

    Assertions.assertEquals(MangaParserSource.MANGADEX, resolver.getSource())

    val manga = requireNotNull(resolver.getManga())

    Assertions.assertEquals(resolver.link.toString(), manga.publicUrl)
    Assertions.assertEquals("Yomea Test", manga.title)
    Assertions.assertEquals(mangaId, manga.url)
    Assertions.assertEquals(MangaParserSource.MANGADEX, manga.source)
    Assertions.assertEquals(chapterId, requireNotNull(manga.chapters).single().url)
}

	@Test
	fun sharedDomainPrefersWorkingSourceWithMatchingLocale() = runTest {
		val cases = mapOf(
			"https://www.webtoons.com/en/fantasy/example/list?title_no=123" to MangaParserSource.WEBTOONS_EN,
			"https://www.webtoons.com/de/canvas/example/list?title_no=123" to MangaParserSource.WEBTOONS_DE,
			"https://m.webtoons.com/zh-hant/fantasy/example/ep-1/viewer?title_no=123" to MangaParserSource.WEBTOONS_ZH,
			"https://webtoons.com/id/fantasy/example/list?title_no=123" to MangaParserSource.WEBTOONS_ID,
		)
		for ((url, expected) in cases) {
			Assertions.assertEquals(expected, context.newLinkResolver(url).getSource(), url)
		}
	}

	@Test
	fun frenchWebtoonsResolvesFrenchLinks() = runTest {
		val url = "https://www.webtoons.com/fr/fantasy/example/list?title_no=123"
		val source = requireNotNull(context.newLinkResolver(url).getSource())
		Assertions.assertEquals(MangaParserSource.WEBTOONS_FR, source)
		Assertions.assertFalse(source.isBroken)
		Assertions.assertTrue(source.name.startsWith("WEBTOONS_"))
	}

	@Test
	fun exactHostWinsOverSharedTopDomain() = runTest {
		val cases = mapOf(
			"https://www.niadd.com/manga/example.html" to MangaParserSource.NINEMANGA_EN,
			"https://es.niadd.com/manga/example.html" to MangaParserSource.NINEMANGA_ES,
			"https://br.niadd.com/manga/example.html" to MangaParserSource.NINEMANGA_BR,
			"https://fr.niadd.com/manga/example.html" to MangaParserSource.NINEMANGA_FR,
		)
		for ((url, expected) in cases) {
			Assertions.assertEquals(expected, context.newLinkResolver(url).getSource(), url)
		}
	}

	@Test
	fun unsupportedSource2() = runTest(timeout = 2.minutes) {
    val routes = mutableListOf<String>()

    val client = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        check(request.url.host == "xbato.co.uk")

        val path = request.url.encodedPath
        synchronized(routes) { routes.add(path) }

        val body = when (path) {
            "/manga/yomea-test" -> """
                <h1>Yomea Test</h1>
                <a href="/read/yomea-test/chapter-1">Chapter 1</a>
            """.trimIndent()

            "/filter" -> {
                Assertions.assertEquals(
                    "Yomea Test",
                    request.url.queryParameter("keyword")
                )
                """
                    <div class="unit">
                        <a href="/manga/yomea-test">
                            <img src="/cover.jpg" alt="Yomea Test">
                        </a>
                        <div class="info">
                            <a href="/manga/yomea-test">Yomea Test</a>
                        </div>
                    </div>
                """.trimIndent()
            }

            else -> error("Unexpected request: ${request.url}")
        }

        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody("text/html; charset=utf-8".toMediaType()))
            .build()
    }.build()

    val ctx = PepperCarrotFrTest.Context(client)
    val resolver = ctx.newLinkResolver("https://xbato.co.uk/manga/yomea-test")

    Assertions.assertEquals(MangaParserSource.XBATCAT, resolver.getSource())

    val manga = requireNotNull(resolver.getManga())

    Assertions.assertEquals(resolver.link.toString(), manga.publicUrl)
    Assertions.assertEquals("Yomea Test", manga.title)
    Assertions.assertEquals(MangaParserSource.XBATCAT, manga.source)
    Assertions.assertEquals("/manga/yomea-test", manga.url)
    Assertions.assertEquals(1f, requireNotNull(manga.chapters).single().number)
    Assertions.assertTrue("/filter" in routes)
}
}
