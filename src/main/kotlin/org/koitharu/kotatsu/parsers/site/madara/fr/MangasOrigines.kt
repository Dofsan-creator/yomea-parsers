package org.koitharu.kotatsu.parsers.site.madara.fr

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.nodes.Document
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.SinglePageMangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.*
import java.io.IOException

/** Mangas Origines moved from Madara to Nuxt. Use only links present in the public HTML. */
@MangaSourceParser("MANGASORIGINES", "Mangas Kaï (Mangas Origines)", "fr")
internal class MangasOrigines(context: MangaLoaderContext) :
	SinglePageMangaParser(context, MangaParserSource.MANGASORIGINES) {

	override val configKeyDomain = ConfigKey.Domain("mangaskai.com")
	override val availableSortOrders = setOf(SortOrder.UPDATED)
	override val filterCapabilities = MangaListFilterCapabilities(isSearchSupported = true)
	override suspend fun getFilterOptions() = MangaListFilterOptions()

	override suspend fun getList(order: SortOrder, filter: MangaListFilter): List<Manga> {
		val doc = webClient.httpGet("https://$domain/catalogue/").parseHtml()
		val cards = doc.select("a.ti[href^=/manga/]")
		if (cards.isEmpty()) doc.parseFailed("Catalogue public indisponible")
		return cards.mapNotNull { card ->
			val path = card.attr("href").takeIf { SERIES.matches(it) } ?: return@mapNotNull null
			val title = card.textOrNull() ?: return@mapNotNull null
			if (!title.contains(filter.query.orEmpty().trim(), ignoreCase = true)) return@mapNotNull null
			val cover = card.parent()?.selectFirst("a.cv")
			if (cover?.hasClass("roman") == true) return@mapNotNull null
			Manga(
				id = legacyId(path), title = title, altTitles = emptySet(),
				url = path, publicUrl = path.toAbsoluteUrl(domain),
				coverUrl = cover?.selectFirst("img")?.attr("src")?.let(::publicImage),
				rating = RATING_UNKNOWN, contentRating = null, tags = emptySet(), state = null,
				authors = emptySet(), source = source,
			)
		}.distinctBy { it.id }
	}

	override suspend fun getDetails(manga: Manga): Manga {
		val path = currentPath(manga.url, SERIES)
		val url = path.toAbsoluteUrl(domain)
		val doc = webClient.httpGet(url).parseHtml()
		val chapters = chapters(doc, path)
		if (chapters.isEmpty()) doc.parseFailed("Aucun chapitre public sur cette fiche")
		val count = doc.selectFirst(".compte")?.text()?.substringBefore(' ')?.toIntOrNull()
		val description = doc.selectFirst("meta[name=description]")?.attr("content").orEmpty()
		val notice = if (count != null && count > chapters.size) {
			"Seuls ${chapters.size} des $count chapitres figurent sur la fiche publique.\n\n"
		} else ""
		return manga.copy(
			title = doc.selectFirst("h1")?.textOrNull() ?: manga.title,
			url = path, publicUrl = url, chapters = chapters,
			description = notice + description,
			tags = doc.select(".genres span").mapNotNull { it.textOrNull() }
				.mapTo(LinkedHashSet()) { MangaTag(key = it.lowercase(), title = it, source = source) },
			coverUrl = doc.selectFirst("meta[property=og:image]")?.attr("content")?.let(::publicImage)
				?: manga.coverUrl?.let(::publicImage),
		)
	}

	private fun chapters(doc: Document, path: String): List<MangaChapter> =
		doc.select("a[href]").mapNotNull { link ->
			val href = link.attr("href")
			if (!href.startsWith(path) || link.hasAttr("disabled") || link.attr("aria-disabled") == "true" ||
				link.hasClass("premium") || link.hasClass("locked")) return@mapNotNull null
			val number = CHAPTER.matchEntire(href)?.groupValues?.get(1)?.replace('-', '.')?.toFloatOrNull()
				?: return@mapNotNull null
			MangaChapter(
				id = legacyId(href), title = null, number = number, volume = 0, url = href,
				scanlator = null, uploadDate = 0L, branch = null, source = source,
			)
		}.distinctBy { it.id }.sortedBy { it.number }

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val path = currentPath(chapter.url, CHAPTER)
		val doc = webClient.httpGet(path.toAbsoluteUrl(domain)).parseHtml()
		val images = doc.select("img[alt^=Planche ]")
		if (images.isEmpty()) doc.parseFailed("Aucune planche publique disponible")
		val seen = HashSet<String>()
		return images.mapIndexed { index, img ->
			val number = img.attr("alt").removePrefix("Planche ").toIntOrNull()
			val url = publicImage(img.attr("data-u").ifBlank { img.attr("src") })
			if (number != index + 1 || url == null || !seen.add(url)) {
				doc.parseFailed("Planche manquante, inaccessible ou dupliquée")
			}
			MangaPage(generateUid(url.toRelativeUrl(domain)), url, null, source)
		}
	}

	private fun publicImage(value: String): String? {
		val url = value.toAbsoluteUrl(domain).toHttpUrlOrNull() ?: return null
		// Pages moved from /i/ to the /p/ image proxy; both stay on the site's own host.
		return url.toString().takeIf {
			url.isHttps && url.host == domain &&
				(url.encodedPath.startsWith("/i/") || url.encodedPath.startsWith("/p/"))
		}
	}

	// Backups hash /oeuvre/ links without the old ?style=list reader parameter.
	private fun legacyId(path: String) = generateUid(path.replaceFirst("/manga/", "/oeuvre/"))

	private fun currentPath(value: String, expected: Regex): String {
		val path = value.substringBefore('?').removePrefix("https://mangas-origines.fr")
			.removePrefix("https://$domain").replaceFirst("/oeuvre/", "/manga/").trimEnd('/') + "/"
		if (!expected.matches(path)) throw IOException("Lien Mangas Origines non reconnu")
		return path
	}

	private companion object {
		val SERIES = Regex("""/manga/[\w-]+/""")
		val CHAPTER = Regex("""/manga/[\w-]+/chapitre-(\d+(?:[.\-]\d+)?)/""")
	}
}
