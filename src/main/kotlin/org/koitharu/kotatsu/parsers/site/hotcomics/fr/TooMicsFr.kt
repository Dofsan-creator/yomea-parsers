package org.koitharu.kotatsu.parsers.site.hotcomics.fr

import org.koitharu.kotatsu.parsers.Broken
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.hotcomics.HotComicsParser
import org.koitharu.kotatsu.parsers.util.toAbsoluteUrl

@Broken("FR: pending reading validation")
@MangaSourceParser("TOOMICSFR", "TooMicsFr", "fr")
internal class TooMicsFr(context: MangaLoaderContext) :
	HotComicsParser(context, MangaParserSource.TOOMICSFR, "toomics.com") {
	override val isSearchSupported = false
	override val mangasUrl: String
		get() = if (domain.endsWith("/fr")) "/webtoon/ranking/genre" else "/fr/webtoon/ranking/genre"
	override val selectMangas = "li > div.visual"
	override val selectMangaChapters = "li.normal_ep:has(.coin-type1)"
	override val selectTagsList = "div.genre_list li:not(.on) a"
	override val selectPages = "div[id^=load_image_] img"
	override val onePage = true

	// Saved domains can still include /fr. Keep the unprefixed paths used for historical IDs.
	private fun frenchUrl(path: String): String =
		path.removePrefix("/fr/").toAbsoluteUrl(domain.removeSuffix("/fr") + "/fr")

	override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		if (!filter.query.isNullOrEmpty()) return emptyList()
		return super.getListPage(page, order, filter).map { it.copy(publicUrl = frenchUrl(it.url)) }
	}

	override suspend fun getDetails(manga: Manga): Manga {
		val url = frenchUrl(manga.url)
		return super.getDetails(manga.copy(url = url)).copy(url = manga.url, publicUrl = url)
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> =
		super.getPages(chapter.copy(url = frenchUrl(chapter.url)))
}
