package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.site.all.MangaFireParser
import org.koitharu.kotatsu.parsers.util.generateUid

/** Synthetic data only, shaped like the JSON returned by the parser's DOM scripts. */
class MangaFireDomTest {

	private val parser = MangaFireParser.French(PepperCarrotFrTest.Context(OkHttpClient.Builder().build()))

	@Test
	fun catalogueUrlsUseTheNewBrowseRoute() {
		assertEquals("https://mangafire.to/browse?languages=fr&sort=chapter_updated_at:desc", parser.listUrl(1, SortOrder.UPDATED, null))
		assertEquals("https://mangafire.to/browse?languages=fr&sort=added_at:desc&page=3", parser.listUrl(3, SortOrder.NEWEST, " "))
		assertEquals("https://mangafire.to/browse?languages=fr&keyword=one+piece&page=2", parser.listUrl(2, SortOrder.UPDATED, " one piece "))
	}

	@Test
	fun listKeepsHistoricalTitleIdsAndFullCovers() {
		val json = JSONObject(
			"""{"items":[
				{"u":"/title/ab12c-sample-title","t":"Sample Title","c":"https://s.mfcdn.nl/images/poster/1/23/abc@100.webp"},
				{"u":"/title/ab12c-sample-title","t":"Duplicate","c":""},
				{"u":"/browse?x=1","t":"Not a title","c":""},
				{"u":"/title/zz9-other","t":"","c":""}
			]}""",
		)
		val list = parser.parseList(json)
		assertEquals(1, list.size)
		val manga = list.single()
		assertEquals("/title/ab12c-sample-title", manga.url)
		assertEquals(parser.generateUid("/title/ab12c-sample-title"), manga.id)
		assertEquals("https://mangafire.to/title/ab12c-sample-title", manga.publicUrl)
		assertEquals("https://s.mfcdn.nl/images/poster/1/23/abc.webp", manga.coverUrl)
	}

	@Test
	fun detailsListFrenchChaptersOldestFirst() {
		val manga = parser.parseList(JSONObject("""{"items":[{"u":"/title/ab12c-sample-title","t":"Sample","c":""}]}""")).single()
		val now = 1_800_000_000_000L
		val json = JSONObject(
			"""{"title":"Sample Title","alt":"Autre titre / Sample Title","cover":"https://s.mfcdn.nl/images/poster/1/23/abc.webp",
				"desc":"Résumé.","tags":["Action","Action","Drame"],"authors":["Auteur"],
				"chapters":[
					{"u":"/title/ab12c-sample-title/chapter/c2","l":"Ch. 2.5","n":"Vol 3 - Deuxième","d":"2 days ago"},
					{"u":"/title/ab12c-sample-title/chapter/c1","l":"Ch. 1","n":"","d":"a year ago"},
					{"u":"https://evil.example/chapter/x","l":"Ch. 9","n":"","d":""}
				]}""",
		)
		val details = parser.parseDetails(manga, json, now)
		assertEquals("Sample Title", details.title)
		assertEquals(setOf("Autre titre"), details.altTitles)
		assertEquals(listOf("Action", "Drame"), details.tags.map { it.title })
		val chapters = details.chapters.orEmpty()
		assertEquals(listOf("Ch. 1", "Ch. 2.5 - Vol 3 - Deuxième"), chapters.map { it.title })
		assertEquals(listOf(1f, 2.5f), chapters.map { it.number })
		assertEquals(3, chapters[1].volume)
		assertEquals(parser.generateUid("/title/ab12c-sample-title/chapter/c1"), chapters[0].id)
		assertEquals(now - 2 * 86_400_000L, chapters[1].uploadDate)
		assertEquals(now - 31_536_000_000L, chapters[0].uploadDate)
	}

	@Test
	fun webViewStringsAreDecoded() {
		assertEquals("""{"items":[]}""", MangaFireParser.decodeJsString("\"{\\\"items\\\":[]}\""))
		assertEquals("YOMEA_CF", MangaFireParser.decodeJsString("\"YOMEA_CF\""))
		assertNull(MangaFireParser.decodeJsString("null"))
		assertNull(MangaFireParser.decodeJsString("\"\""))
		assertEquals(0L, MangaFireParser.relativeDate("hier", 5L))
	}

	@Test
	fun readingIsHandedToTheSiteBecausePagesAreTiled() {
		val chapter = MangaChapter(
			id = 1L, title = null, number = 1f, volume = 0, url = "/title/ab12c-sample-title/chapter/c1",
			scanlator = null, uploadDate = 0L, branch = null, source = MangaParserSource.MANGAFIRE_FR,
		)
		val failure = runCatching { runBlocking { parser.getPages(chapter) } }.exceptionOrNull()
		// The test context has no browser: the default contract refuses, which proves the hand-off is requested.
		assertTrue(failure is UnsupportedOperationException, failure.toString())
	}

	@Test
	fun scriptsNeverAnswerChallengesThemselves() {
		for (script in listOf(MangaFireParser.LIST_SCRIPT, MangaFireParser.DETAILS_SCRIPT)) {
			assertTrue("YOMEA_CF" in script)
			assertTrue("turnstile" !in script.substringAfter("return 'YOMEA_CF'"), "no interaction with challenge widgets")
		}
	}
}
