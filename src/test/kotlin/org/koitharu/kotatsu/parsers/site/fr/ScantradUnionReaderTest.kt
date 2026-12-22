package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaParserSource

/** Reading is handed to the site: the parser never extracts images from its reader. */
class ScantradUnionReaderTest {

	private val parser = ScantradUnion(PepperCarrotFrTest.Context(OkHttpClient.Builder().build()))

	@Test
	fun readingIsHandedToTheSite() {
		val chapter = MangaChapter(
			id = 1L, title = "Ch. 1", number = 1f, volume = 0, url = "/read/x/chapter-1.00/page-1/",
			scanlator = null, uploadDate = 0L, branch = null, source = MangaParserSource.SCANTRADUNION,
		)
		// The test context has no browser: the hand-off surfaces as UnsupportedOperationException.
		assertThrows(UnsupportedOperationException::class.java) {
			runBlocking { parser.getPages(chapter) }
		}
	}
}
