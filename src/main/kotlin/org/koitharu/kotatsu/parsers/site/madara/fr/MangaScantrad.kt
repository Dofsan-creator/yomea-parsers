package org.koitharu.kotatsu.parsers.site.madara.fr

import org.koitharu.kotatsu.parsers.Broken
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.koitharu.kotatsu.parsers.exception.AuthRequiredException
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaPage
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.site.madara.MadaraParser
import org.koitharu.kotatsu.parsers.util.*

@Broken("FR: pending reading validation")
@MangaSourceParser("MANGA_SCANTRAD", "Manga Scantrad", "fr")
internal class MangaScantrad(context: MangaLoaderContext) :
	MadaraParser(context, MangaParserSource.MANGA_SCANTRAD, "manga-scantrad.com") {
	override val withoutAjax = true
	override val datePattern = "d MMMM yyyy"

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val doc = webClient.httpGet(chapter.url.toAbsoluteUrl(domain)).parseHtml()
		if (doc.selectFirst(selectRequiredLogin) != null || doc.getElementById("chapter-protector-data") != null) {
			throw AuthRequiredException(source)
		}
		val pages = doc.selectFirstOrThrow(selectBodyPage).select(selectPage)
		if (pages.isEmpty()) doc.parseFailed("Aucune page sur cette fiche")
		val seen = HashSet<String>()
		return pages.map { page ->
			val img = page.selectFirstOrThrow("img")
			// Keep the URL supplied by the reader unchanged. Its temporary query is not part of the ID.
			val raw = img.attr("data-mst-reader-src").trim().ifEmpty { img.requireSrc() }
			val url = raw.toAbsoluteUrl(domain)
			val parsed = url.toHttpUrlOrNull()
			if (parsed == null || !parsed.isHttps || (parsed.host != domain && parsed.host != "stockage.$domain") ||
				!seen.add(parsed.encodedPath)) page.parseFailed("Lien de page invalide ou dupliqué")
			MangaPage(generateUid(parsed.encodedPath), url, null, source)
		}
	}
}
