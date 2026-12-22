package org.koitharu.kotatsu.parsers.site.mmrcms.fr

import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mmrcms.MmrcmsParser
import org.koitharu.kotatsu.parsers.util.*
import java.util.*

@MangaSourceParser("SCANVF", "ScanVf", "fr")
internal class ScanVf(context: MangaLoaderContext) :
	MmrcmsParser(context, MangaParserSource.SCANVF, "www.scan-vf.net") {
	override val sourceLocale: Locale = Locale.ENGLISH

	override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		val query = filter.query?.trim()?.nullIfEmpty()
			?: return super.getListPage(page, order, filter.copy(query = null))
		if (filter.tags.isNotEmpty()) return super.getListPage(page, order, filter)
		return if (page == 1) search(query) else emptyList()
	}

	/** The search of the site: its list only knows the titles that begin with what is asked for. */
	private suspend fun search(query: String): List<Manga> {
		val found = webClient.httpGet("https://$domain/search?query=${query.urlEncoded()}").parseJson()
			.optJSONArray("suggestions") ?: return emptyList()
		return (0 until found.length()).mapNotNull { i ->
			val item = found.optJSONObject(i) ?: return@mapNotNull null
			val slug = item.optString("data").nullIfEmpty() ?: return@mapNotNull null
			Manga(
				id = generateUid("/$slug"),
				url = "/$slug",
				publicUrl = "https://$domain/$slug",
				coverUrl = "https://$domain/uploads/manga/$slug$imgUpdated",
				title = item.optString("value").nullIfEmpty() ?: slug,
				altTitles = emptySet(),
				rating = RATING_UNKNOWN,
				tags = emptySet(),
				authors = emptySet(),
				state = null,
				source = source,
				contentRating = null,
			)
		}
	}
}
