package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.test.runTest
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.SourceConfigMock
import org.koitharu.kotatsu.parsers.bitmap.Bitmap
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.MangaSource
import org.koitharu.kotatsu.parsers.model.SortOrder

internal class LireScanFlowUtilsTest {
	@Test
	fun catalogueSearchDetailsAndPages() = runTest {
		val context = TestContext { path ->
			when (path) {
				"/", "/index.php" -> """<div class="sect__content grid-items"><div class="item-poster">
					<a href="/work"><img src="/cover.jpg"></a><span class="item-poster__title">Orbite</span>
					</div></div>"""
				"/work" -> """<ul class="pmovie__list"><li>Genre: Aventure</li><li>Status: En cours</li>
					<li><div class="chapter"><a href="/chapter">Orbite 1</a><p>01-12-2026</p></div></li></ul>"""
				"/chapter" -> """<script>const manga = {chapter1: ["https://images.example/1.png", "https://images.example/2.png"]};</script>"""
				else -> error("Unexpected path $path")
			}
		}
		val parser = LireScan(context)
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		assertEquals("Orbite", book.title)
		val found = parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "Orbite")).single()
		assertEquals(book.id, found.id)
		val chapter = requireNotNull(parser.getDetails(found).chapters).single()
		assertEquals("Orbite 1", chapter.title)
		val pages = parser.getPages(chapter)
		assertEquals(2, pages.size)
		assertEquals("https://images.example/1.png", parser.getPageUrl(pages.first()))
		assertTrue(pages.first().id != pages.last().id)
	}

	private class TestContext(
		private val responder: (path: String) -> String,
	) : MangaLoaderContext() {
		override val parsers: org.koitharu.kotatsu.parsers.ParsersBundle
			get() = org.koitharu.kotatsu.parsers.core.ParsersBundleImpl

		override val cookieJar: CookieJar = CookieJar.NO_COOKIES
		override val httpClient: OkHttpClient = OkHttpClient.Builder()
			.addInterceptor { chain ->
				val req = chain.request()
				Response.Builder()
					.request(req)
					.protocol(Protocol.HTTP_1_1)
					.code(200)
					.message("OK")
					.body(responder(req.url.encodedPath).toResponseBody("text/html; charset=utf-8".toMediaType()))
					.build()
			}
			.build()

		override fun getConfig(source: MangaSource) = SourceConfigMock()
		override fun getDefaultUserAgent(): String = "TestAgent/1.0"
		@Deprecated("Test")
		override suspend fun evaluateJs(script: String): String? = null
		override suspend fun evaluateJs(baseUrl: String, script: String, timeout: Long): String? = null
		override fun redrawImageResponse(response: Response, redraw: (Bitmap) -> Bitmap): Response = response
		override fun createBitmap(width: Int, height: Int): Bitmap = throw UnsupportedOperationException()
	}
}
