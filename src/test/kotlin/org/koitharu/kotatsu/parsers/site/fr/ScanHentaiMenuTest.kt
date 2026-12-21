package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.ContentRating
import org.koitharu.kotatsu.parsers.model.MangaState
import org.koitharu.kotatsu.parsers.site.madara.fr.ScanHentaiMenu
import org.koitharu.kotatsu.parsers.util.generateUid

/** Synthetic metadata only (no real titles or images). */
class ScanHentaiMenuTest {

	private val parser = ScanHentaiMenu(PepperCarrotFrTest.Context(OkHttpClient.Builder().build()))

	@Test
	fun listKeepsHistoricalSeriesUrl() {
		val list = parser.parseList(JSONArray("""[
			{"title":"Serie A","slug":"serie-a","coverPath":"/covers/serie-a.webp","status":"ONGOING"},
			{"title":"Serie A","slug":"serie-a"},
			{"title":"","slug":"vide"}]"""))
		assertEquals(1, list.size)
		assertEquals("/manga/serie-a/", list.single().url)
		assertEquals(parser.generateUid("/manga/serie-a/"), list.single().id)
		assertEquals("https://x-manga.org/covers/serie-a.webp", list.single().coverUrl)
		assertEquals(ContentRating.ADULT, list.single().contentRating)
		assertEquals(MangaState.ONGOING, list.single().state)
	}

	@Test
	fun detailsReadChaptersAndPeople() {
		val manga = parser.parseList(JSONArray("""[{"title":"Serie A","slug":"serie-a"}]""")).single()
		val details = parser.parseDetails(manga, JSONObject("""{"title":"Serie A","description":"d",
			"artists":[{"name":"Artiste"}],"tags":[{"name":"Tag"}],
			"chapters":[{"id":"c2","chapterNumber":2,"title":"Chapitre 2","publishedAt":"2026-12-20T15:51:18.814Z"},
			            {"id":"c1","chapterNumber":1,"title":"Chapitre 1","publishedAt":"2026-12-19T10:00:00.000Z"}]}"""))
		val chapters = details.chapters.orEmpty()
		assertEquals(listOf(1f, 2f), chapters.map { it.number })
		assertEquals("/read/c1/", chapters.first().url)
		assertTrue(chapters.all { it.uploadDate > 0 })
		assertEquals(setOf("Artiste"), details.authors)
	}

	@Test
	fun readerPagesFromEscapedPayload() {
		val html = """<script>self.__next_f.push([1,"{\"cdnUrl\":\"https://cdn.example\",\"pages\":[""" +
			"""{\"id\":\"b\",\"pageNumber\":2,\"filePath\":\"/serie-a/chap-1/002.webp\"},""" +
			"""{\"id\":\"a\",\"pageNumber\":1,\"filePath\":\"/serie-a/chap-1/001.webp\"}]}"])</script>"""
		val pages = parser.parseReaderPages(html)
		assertEquals(
			listOf("https://cdn.example/serie-a/chap-1/001.webp", "https://cdn.example/serie-a/chap-1/002.webp"),
			pages.map { it.url },
		)
	}
}
