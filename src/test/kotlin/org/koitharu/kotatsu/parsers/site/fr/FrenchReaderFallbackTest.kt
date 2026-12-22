package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.site.madara.fr.HentaiScantradVf
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanVf

class FrenchReaderFallbackTest {

	private val requests = ArrayList<String>()

	private fun context(html: String) = PepperCarrotFrTest.Context(
		OkHttpClient.Builder().addInterceptor { chain ->
			requests += chain.request().url.toString()
			Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
				.body(html.toResponseBody("text/html; charset=utf-8".toMediaType())).build()
		}.build(),
	)

	private val chapter = MangaChapter(
		id = 1L, title = null, number = 1f, volume = 0, url = "/manga/x/chapitre-1/",
		scanlator = null, uploadDate = 0L, branch = null, source = MangaParserSource.HENTAISCANTRADVF,
	)

	@Test
	fun anEncryptedReaderIsHandedToTheSite() {
		val parser = HentaiScantradVf(
			context("""<div class="main-col-inner"><div class="reading-content"><div data-reader-progressive="1"></div></div></div>"""),
		)
		// The test context has no browser: the hand-off surfaces as UnsupportedOperationException
		assertThrows(UnsupportedOperationException::class.java) { runBlocking { parser.getPages(chapter) } }
	}

	@Test
	fun aPlainReaderIsReadAsBefore() {
		val parser = HentaiScantradVf(
			context("""<div class="main-col-inner"><div class="reading-content"><div class="page-break">
			<img src="/a.jpg"></div></div></div>"""),
		)
		assertEquals(1, runBlocking { parser.getPages(chapter) }.size)
	}

	@Test
	fun scanVfSearchesWhateverTheOrder() {
		val parser = ScanVf(context("""{"suggestions":[{"value":"One Piece","data":"one_piece"}]}"""))
		val found = runBlocking { parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "piece")) }
		assertEquals(listOf("/one_piece"), found.map { it.url })
		assertEquals("https://www.scan-vf.net/search?query=piece", requests.single())
	}
}
