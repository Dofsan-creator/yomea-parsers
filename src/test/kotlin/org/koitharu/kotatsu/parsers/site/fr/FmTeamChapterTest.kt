package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.site.pizzareader.fr.FmTeam

class FmTeamChapterTest {

	private val parser = FmTeam(PepperCarrotFrTest.Context(OkHttpClient.Builder().build()))

	private fun chapter(number: Any?, sub: Any?) = JSONObject()
		.put("chapter", number ?: JSONObject.NULL)
		.put("subchapter", sub ?: JSONObject.NULL)
		.put("updated_at", "2026-12-02T14:18:24.000000Z")
		.put("published_on", "2026-11-27T20:51:00.000000Z")

	@Test
	fun usesPublishedChapterNumbers() {
		assertEquals(371f, parser.chapterNumber(chapter(371, null), 2))
		assertEquals(370.1f, parser.chapterNumber(chapter(370, 1), 0))
		assertEquals(370.2f, parser.chapterNumber(chapter(370, 2), 1))
	}

	@Test
	fun fallsBackToPositionWithoutNumber() {
		assertEquals(3f, parser.chapterNumber(chapter(null, null), 2))
	}

	@Test
	fun prefersPublicationDate() {
		assertEquals("2026-11-27T20:51:00.000000Z", parser.chapterDate(chapter(370, 1)))
		assertEquals("2026-12-02T14:18:24.000000Z", parser.chapterDate(chapter(370, 1).put("published_on", JSONObject.NULL)))
	}
}
