package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanManga

/** The cover of a title in a list is the one of its page, and not the strip the list shows. */
class ScanMangaListCoverTest {

	private val cover = "https://static.scan-manga.com/img/manga/Alpha_1_10.jpg"
	private val requests = ArrayList<String>()

	private val site = Interceptor { chain ->
		val url = chain.request().url.toString()
		requests += url
		val html = when (url) {
			"https://m.scan-manga.com/" -> """<div class="publi" datetime="100">
				<img src="https://static.scan-manga.com/img/manga/Alpha_2_5.jpg">
				<a class="l_manga" href="/1/Alpha.html">Alpha</a></div>"""
			"https://m.scan-manga.com/1/Alpha.html" ->
				"""<html><head><meta property="og:image" content="$cover"></head><body></body></html>"""
			cover -> "image"
			else -> error(url)
		}
		Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
			.body(html.toResponseBody("text/html; charset=utf-8".toMediaType())).build()
	}

	@Test
	fun theCoverIsLookedUpOnThePageOfTheTitleOnce() {
		val parser = ScanManga(PepperCarrotFrTest.Context(OkHttpClient.Builder().addInterceptor(site).build()))
		val manga = runBlocking { parser.getList(0, SortOrder.UPDATED, MangaListFilter.EMPTY) }.single()
		assertEquals("https://m.scan-manga.com/1/Alpha.html#cover", manga.coverUrl)

		val client = OkHttpClient.Builder().addInterceptor(parser).addInterceptor(site).build()
		requests.clear()
		repeat(2) {
			val request = Request.Builder().url(requireNotNull(manga.coverUrl)).build()
			assertEquals("image", client.newCall(request).execute().use { it.body.string() })
		}
		assertEquals(listOf("https://m.scan-manga.com/1/Alpha.html", cover, cover), requests)
	}
}
