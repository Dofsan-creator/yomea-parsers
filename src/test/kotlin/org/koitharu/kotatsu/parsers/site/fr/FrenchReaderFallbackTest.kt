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
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.model.RATING_UNKNOWN
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.site.hotcomics.fr.TooMicsFr
import org.koitharu.kotatsu.parsers.site.madara.fr.HentaiScantradVf
import org.koitharu.kotatsu.parsers.site.madara.fr.ToonFr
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
	fun aToomicsSeriesIsAskedForFromItsOwnPage() {
		val url = "https://toomics.com/fr/webtoon/episode/toon/5162"
		val parser = TooMicsFr(PepperCarrotFrTest.Context(OkHttpClient.Builder().addInterceptor { chain ->
			val html = if (chain.request().header("Referer") == url) {
				"""<a class="js-episode-link" onclick="location.href='/fr/webtoon/detail/code/1/ep/1/toon/5162'"></a>"""
			} else {
				"<div id=\"load_image_0\"></div>"
			}
			Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
				.body(html.toResponseBody("text/html; charset=utf-8".toMediaType())).build()
		}.build()))
		val manga = Manga(
			id = 1L, title = "T", altTitles = emptySet(), url = "/webtoon/episode/toon/5162", publicUrl = url,
			rating = RATING_UNKNOWN, contentRating = null, coverUrl = null, tags = emptySet(), state = null,
			authors = emptySet(), source = MangaParserSource.TOOMICSFR,
		)
		assertEquals(1, runBlocking { parser.getDetails(manga) }.chapters?.size)
	}

	@Test
	fun toonFrCoversAreAskedForInHttps() {
		val parser = ToonFr(context("""<div class="page-item-detail"><a href="https://toonfr.com/webtoon/a/">
			<img src="http://toonfr.com/wp-content/a.jpg"></a><div class="item-summary"><h3>A</h3></div></div>
			<div class="page-item-detail"><a href="https://toonfr.com/webtoon/b/">
			<img src="http://elsewhere.example/b.jpg"></a><div class="item-summary"><h3>B</h3></div></div>"""))
		val found = runBlocking { parser.getList(0, SortOrder.UPDATED, MangaListFilter.EMPTY) }
		assertEquals(
			listOf("https://toonfr.com/wp-content/a.jpg", "http://elsewhere.example/b.jpg"),
			found.map { it.coverUrl },
		)
	}

	@Test
	fun scanVfSearchesWhateverTheOrder() {
		val parser = ScanVf(context("""{"suggestions":[{"value":"One Piece","data":"one_piece"}]}"""))
		val found = runBlocking { parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "piece")) }
		assertEquals(listOf("/one_piece"), found.map { it.url })
		assertEquals("https://www.scan-vf.net/search?query=piece", requests.single())
	}
}
