package org.koitharu.kotatsu.parsers.site.all

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.site.fr.PepperCarrotFrTest

/** The site as rebuilt in 2026, on pages cut down to what the parser reads. */
class OniSagaTest {

	private val requests = ArrayList<String>()
	private var expiry = System.currentTimeMillis() / 1000 + 3600

	private val parser = OniSagaParser.French(
		PepperCarrotFrTest.Context(
			OkHttpClient.Builder().addInterceptor { chain ->
				val url = chain.request().url
				requests += url.toString()
				val html = when {
					url.queryParameter("cursor") == "b" -> card("two", "Two")
					url.encodedPath == "/browse" ->
						card("one", "One") + """<a href="/browse?lang=fr&amp;medium=comic&amp;cursor=b">Load more</a>"""
					url.queryParameter("cc") == "x" ->
						"""<details><summary>Volume 2Ch 3</summary>${unit("33", "3.5")}</details>"""
					url.encodedPath == "/title/one" -> TITLE
					url.encodedPath == "/read/one/11" -> reader()
					else -> error("Unexpected request: $url")
				}
				Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
					.body(html.toResponseBody("text/html; charset=utf-8".toMediaType())).build()
			}.build(),
		),
	)

	private fun card(slug: String, title: String) = """<li data-ui="work-card" data-card-rating="safe">
		<a href="/title/$slug"><span>No cover on file</span>
		<img src="https://media.onisaga.com/api/covers/$slug?w=240"><h3>$title</h3></a></li>"""

	private fun reader() = listOf("a", "b", "a").joinToString("") {
		"""<img src="https://media.onisaga.com/api/media/$it?k=p&amp;e=$expiry&amp;g=signed">"""
	}

	private fun list(offset: Int) = runBlocking { parser.getList(offset, SortOrder.UPDATED, MangaListFilter.EMPTY) }

	@Test
	fun theListFollowsTheCursorOfTheSite() {
		val first = list(0)
		assertEquals(listOf("One"), first.map { it.title })
		assertEquals("/title/one", first.single().url)
		val second = runBlocking { parser.getListPage(2, SortOrder.UPDATED, MangaListFilter.EMPTY) }
		assertEquals(listOf("Two"), second.map { it.title })
		assertEquals(2, requests.size, "The first page is not asked for again")
	}

	@Test
	fun onlyTheChaptersInTheLanguageAreListed() {
		val details = runBlocking { parser.getDetails(list(0).single()) }
		assertEquals(listOf("/read/one/11", "/read/one/22", "/read/one/33"), details.chapters?.map { it.url })
		assertEquals(listOf(1f, 2f, 3.5f), details.chapters?.map { it.number })
		assertEquals(listOf(1, 1, 2), details.chapters?.map { it.volume })
		assertEquals(listOf(null, "The end", null), details.chapters?.map { it.title })
		assertEquals(1757310118000L, details.chapters?.first()?.uploadDate)
		assertEquals(setOf("girls-love"), details.tags.map { it.key }.toSet())
		assertEquals(setOf("Un"), details.altTitles)
	}

	@Test
	fun anExpiredImageAddressIsAskedForAgain() = runBlocking<Unit> {
		val chapter = requireNotNull(parser.getDetails(list(0).single()).chapters).first()
		val pages = parser.getPages(chapter)
		assertEquals(listOf("/read/one/11#a", "/read/one/11#b"), pages.map { it.url })
		val count = requests.size
		assertEquals("https://media.onisaga.com/api/media/b?k=p&e=$expiry&g=signed", parser.getPageUrl(pages[1]))
		assertEquals(count, requests.size)
		expiry = 1L
		parser.getPages(chapter)
		expiry = 2L
		assertEquals("https://media.onisaga.com/api/media/b?k=p&e=2&g=signed", parser.getPageUrl(pages[1]))
	}

	private companion object {

		fun unit(release: String, number: String, title: String = """<span class="sr-only">Chapter $number</span>""") =
			"""<div data-unit="u$release" data-releases="$release">
			<span id="u$release-n"><span class="sr-only">Read. </span>Ch $number</span><span id="u$release-t">$title</span>
			<time datetime="2025-09-08T05:41:58.000000Z">Sep 8, 2025</time><a href="/read/one/$release"></a></div>"""

		val TITLE = """<script type="application/ld+json">{"@type":"ComicSeries","name":"One","alternateName":["Un"],
			"description":"Text","author":[{"name":"A"}],"genre":["Girls' Love"]}</script>
			<details><summary>Volume 1Ch 1 – 2</summary>
			<a data-unit="u11" data-releases="11" href="/read/one/11"><span id="u11-n">Ch 1</span>
			<span id="u11-t"><span class="sr-only">Chapter 1</span></span>
			<time datetime="2025-09-08T05:41:58.000000Z"></time></a>
			<div data-unit="u0" data-releases=""><span id="u0-n">Ch 1.5</span>Not available here</div>
			${unit("22", "2", "The end")}</details>
			<a href="/title/one?tab=details&amp;lang=fr&amp;chapters=all&amp;cc=x">Details</a>
			<a href="/title/one?lang=fr&amp;chapters=all&amp;cc=x">Next</a>
			<a href="/title/one?tab=related&amp;lang=fr&amp;chapters=all&amp;cc=x">Related</a>"""
	}
}
