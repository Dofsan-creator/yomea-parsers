package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.exception.NotFoundException
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.RATING_UNKNOWN
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.site.mangareader.fr.LelManga
import java.util.Calendar
import java.util.TimeZone

class LelMangaListTest {

	private fun parser(code: Int, html: String) = LelManga(
		PepperCarrotFrTest.Context(
			OkHttpClient.Builder().addInterceptor { chain ->
				Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code)
					.message(if (code == 200) "OK" else "Not Found")
					.body(html.toResponseBody("text/html; charset=utf-8".toMediaType())).build()
			}.build(),
		),
	)

	@Test
	fun searchPastLastPageIsEndOfList() = runBlocking<Unit> {
		val parser = parser(404, "<html><body>Not found</body></html>")
		val filter = MangaListFilter(query = "Gourmet")
		assertTrue(parser.getListPage(2, SortOrder.RELEVANCE, filter).isEmpty())
		assertThrows(NotFoundException::class.java) {
			runBlocking { parser.getListPage(1, SortOrder.RELEVANCE, filter) }
		}
	}

	@Test
	fun readsFrenchChapterDates() = runBlocking<Unit> {
		val parser = parser(
			200,
			"""<html><body><div id="chapterlist"><ul>
			<li><a href="https://www.lelmanga.com/gourmet-gaming-2/"><span class="chapternum">Chapitre 2</span>
			<span class="chapterdate">décembre 20, 2026</span></a></li>
			<li><a href="https://www.lelmanga.com/gourmet-gaming-1/"><span class="chapternum">Chapitre 1</span>
			<span class="chapterdate">février 3, 2026</span></a></li>
			</ul></div></body></html>""",
		)
		val manga = Manga(
			id = 1L, title = "Gourmet Gaming", altTitles = emptySet(), url = "/manga/gourmet-gaming/",
			publicUrl = "https://www.lelmanga.com/manga/gourmet-gaming/", rating = RATING_UNKNOWN,
			contentRating = null, coverUrl = null, tags = emptySet(), state = null, authors = emptySet(),
			source = parser.source,
		)
		val chapters = parser.getDetails(manga).chapters.orEmpty()
		assertEquals(2, chapters.size)
		val dates = chapters.map { ms ->
			Calendar.getInstance(TimeZone.getDefault()).apply { timeInMillis = ms.uploadDate }
				.let { Triple(it.get(Calendar.YEAR), it.get(Calendar.MONTH) + 1, it.get(Calendar.DAY_OF_MONTH)) }
		}
		assertEquals(listOf(Triple(2026, 2, 3), Triple(2026, 12, 20)), dates)
	}
}
