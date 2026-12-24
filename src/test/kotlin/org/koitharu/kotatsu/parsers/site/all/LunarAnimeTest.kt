package org.koitharu.kotatsu.parsers.site.all

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.exception.ParseException
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.site.fr.PepperCarrotFrTest

/** Lunar Manga after its move to lunarx.cz: the API for the catalogue, the site's own page for reading. */
class LunarAnimeTest {

	private val requests = ArrayList<String>()

	private val parser = LunarAnime(
		PepperCarrotFrTest.Context(
			OkHttpClient.Builder().addInterceptor { chain ->
				val url = chain.request().url
				synchronized(requests) { requests += url.toString() }
				val json = when (url.encodedPath) {
					"/api/manga/recent" -> """{"our_mangas":[{"slug":"one","title":"One","genres":"[\"Drama\"]"}]}"""
					"/api/manga/title/one" -> """{"manga":{"slug":"one","title":"One","publication_status":"ongoing"}}"""
					"/api/manga/one" -> """{"data":[
						{"chapter":"0","chapter_number":0,"language":"en"},
						{"chapter":"1","chapter_number":1,"language":"en"},
						{"chapter":"1","chapter_number":1,"language":"fr"}]}"""
					else -> "{}"
				}
				Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
					.body(json.toResponseBody("application/json".toMediaType())).build()
			}.build(),
		),
	)

	@Test
	fun catalogueAndChaptersComeFromTheNewAddress() = runBlocking {
		val manga = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		assertEquals("/manga/one", manga.url)
		val chapters = parser.getDetails(manga).chapters.orEmpty()
		assertEquals(listOf("/manga/one/0?lang=en", "/manga/one/1?lang=en", "/manga/one/1?lang=fr"), chapters.map { it.url })
		assertTrue(requests.all { it.startsWith("https://api.lunarx.cz/") }, requests.toString())
	}

	@Test
	fun readingIsHandedToTheSiteWithoutAnyToken() = runBlocking {
		val manga = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		val chapter = parser.getDetails(manga).chapters!!.first()
		requests.clear()
		val failure = runCatching { parser.getPages(chapter) }.exceptionOrNull()
		// The test context has no browser: the default contract refuses, which proves the hand-off is requested
		assertTrue(failure is UnsupportedOperationException, failure.toString())
		assertTrue(requests.isEmpty(), requests.toString())
		val invalid = runCatching { parser.getPages(chapter.copy(url = "https://elsewhere.example/x")) }.exceptionOrNull()
		assertTrue(invalid is ParseException, invalid.toString())
	}
}
