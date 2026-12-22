package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Synthetic data only, shaped like the JSON returned by the reader script. */
class MangaKawaiiReaderTest {

	private val parser = MangaKawaii(PepperCarrotFrTest.Context(OkHttpClient.Builder().build()))

	@Test
	fun renderedPagesKeepSiteAddressesInOrderWithoutDuplicates() {
		val raw = """[
			"https://cdn2.example.test/i/manga/x/chapters_fr/42/01.jpg?e=1&st=a",
			"https://cdn2.example.test/i/manga/x/chapters_fr/42/02.jpg?e=1&st=b",
			"https://cdn2.example.test/i/manga/x/chapters_fr/42/01.jpg?e=1&st=a",
			"https://cdn2.example.test/logo.png",
			"/relative/chapters_fr/42/03.jpg"
		]"""
		val pages = parser.parseRenderedPages(raw)
		assertEquals(
			listOf(
				"https://cdn2.example.test/i/manga/x/chapters_fr/42/01.jpg?e=1&st=a",
				"https://cdn2.example.test/i/manga/x/chapters_fr/42/02.jpg?e=1&st=b",
			),
			pages.map { it.url },
		)
	}

	@Test
	fun unexpectedContentGivesNoPage() {
		assertTrue(parser.parseRenderedPages("not json").isEmpty())
		assertTrue(parser.parseRenderedPages("[]").isEmpty())
	}

	@Test
	fun webViewStringsAreDecoded() {
		assertEquals("[\"a\"]", MangaKawaii.decodeJsString("\"[\\\"a\\\"]\""))
		assertEquals("YOMEA_CF", MangaKawaii.decodeJsString("\"YOMEA_CF\""))
		assertNull(MangaKawaii.decodeJsString("null"))
	}

	@Test
	fun onlyBrowserOnlyRefusalsHandTheChapterToTheSite() {
		assertTrue(MangaKawaii.isBrowserOnlyRefusal(org.jsoup.HttpStatusException("Forbidden", 403, "https://x.test/a.jpg")))
		assertTrue(MangaKawaii.isBrowserOnlyRefusal(java.io.IOException("Blocked by CloudFlare")))
		assertFalse(MangaKawaii.isBrowserOnlyRefusal(org.jsoup.HttpStatusException("Not found", 404, "https://x.test/a.jpg")))
		assertFalse(MangaKawaii.isBrowserOnlyRefusal(java.net.SocketTimeoutException("timeout")))
	}

	@Test
	fun readerScriptNeverAnswersChallenges() {
		val script = MangaKawaii.READER_SCRIPT
		assertTrue(script.contains("YOMEA_CF"))
		for (forbidden in listOf("click(", "submit(", "turnstile.render", "cf_clearance", "canvas", "atob(")) {
			assertFalse(script.contains(forbidden), forbidden)
		}
	}
}
