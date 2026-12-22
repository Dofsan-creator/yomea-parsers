package org.koitharu.kotatsu.parsers.site.madara.fr

import kotlinx.coroutines.CancellationException
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.ContentType
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaPage
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.site.madara.MadaraParser
import org.koitharu.kotatsu.parsers.util.parseHtml
import org.koitharu.kotatsu.parsers.util.toAbsoluteUrl

@MangaSourceParser("MANGAHUB", "MangaHub", "fr", ContentType.HENTAI)
internal class MangaHub(context: MangaLoaderContext) :
	MadaraParser(context, MangaParserSource.MANGAHUB, "mangahub.fr") {
	override val datePattern = "d MMMM yyyy"

	/**
	 * Since December 2026 each chapter sits behind the site's own anti-bot check (a Cloudflare
	 * Turnstile box, then `admin-ajax.php?action=mh_verify_turnstile`) instead of its images.
	 * Yomea never answers that check: the chapter is opened on the site, where the reader ticks
	 * the box. When the site serves the images again, the usual Madara reading is used.
	 */
	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val result = try {
			Result.success(super.getPages(chapter))
		} catch (e: CancellationException) {
			throw e
		} catch (e: Exception) {
			Result.failure(e)
		}
		result.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
		val fullUrl = chapter.url.toAbsoluteUrl(domain)
		val html = webClient.httpGet(fullUrl).parseHtml().body().html()
		if (isVerificationGate(html)) {
			context.requestBrowserAction(this, fullUrl)
		}
		return result.getOrThrow()
	}

	internal companion object {

		/** The chapter body is the site's anti-bot check, not the chapter. */
		internal fun isVerificationGate(html: String): Boolean =
			html.contains("cf-turnstile") || html.contains("mh_verify_turnstile")
	}
}
