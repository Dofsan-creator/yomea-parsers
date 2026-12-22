package org.koitharu.kotatsu.parsers.site.madara.fr

import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.ContentType
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaPage
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.site.madara.MadaraParser
import org.koitharu.kotatsu.parsers.util.parseHtml
import org.koitharu.kotatsu.parsers.util.toAbsoluteUrl

@MangaSourceParser("HENTAISCANTRADVF", "Hentai-Scantrad", "fr", ContentType.HENTAI)
internal class HentaiScantradVf(context: MangaLoaderContext) :
	MadaraParser(context, MangaParserSource.HENTAISCANTRADVF, "hentai-scantrad.org") {
	override val datePattern = "d MMMM, yyyy"

	/**
	 * Since December 2026 the site encrypts the images of its chapters and draws them itself. Yomea does not
	 * decrypt them: such a chapter is opened on the site. One still served in the usual way is read as before.
	 */
	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val pages = super.getPages(chapter)
		if (pages.isEmpty()) {
			val fullUrl = chapter.url.toAbsoluteUrl(domain)
			if (webClient.httpGet(fullUrl).parseHtml().selectFirst("[data-reader-progressive]") != null) {
				context.requestBrowserAction(this, fullUrl)
			}
		}
		return pages
	}
}
