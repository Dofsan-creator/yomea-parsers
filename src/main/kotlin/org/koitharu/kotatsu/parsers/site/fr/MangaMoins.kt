package org.koitharu.kotatsu.parsers.site.fr

import org.json.JSONArray
import org.json.JSONObject
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.SinglePageMangaParser
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.MangaListFilterCapabilities
import org.koitharu.kotatsu.parsers.model.MangaListFilterOptions
import org.koitharu.kotatsu.parsers.model.MangaPage
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.model.MangaState
import org.koitharu.kotatsu.parsers.model.RATING_UNKNOWN
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.util.generateUid
import org.koitharu.kotatsu.parsers.util.json.getStringOrNull
import org.koitharu.kotatsu.parsers.util.parseJson
import org.koitharu.kotatsu.parsers.util.urlEncoded
import org.jsoup.parser.Parser
import java.util.EnumSet
import java.util.Locale

/**
 * MangaMoins now serves a public JSON API (the one its own pages call):
 * `/api/v1/mangas?page=N[&q=]` latest releases, one entry per chapter;
 * `/api/v1/manga?manga={slug}&chapterLimit=N` series info and chapters;
 * `/api/v1/scan?slug={chapter}` page count and image base URL.
 *
 * Identifiers are kept from the previous parser so favourites and history survive:
 * a series is `generateUid(prefix)` where the prefix is its chapter slug without the number
 * ("OP" for OP1202), and a chapter is `generateUid("https://mangamoins.com/?scan={slug}")`.
 */
@MangaSourceParser("MANGAMOINS", "MangaMoins", "fr")
internal class MangaMoins(context: MangaLoaderContext) :
	SinglePageMangaParser(context, MangaParserSource.MANGAMOINS) {

	override val configKeyDomain = ConfigKey.Domain("mangamoins.com")
	override val availableSortOrders: Set<SortOrder> = EnumSet.of(SortOrder.UPDATED)
	override val filterCapabilities = MangaListFilterCapabilities(
		isSearchSupported = true,
	)

	override suspend fun getFilterOptions(): MangaListFilterOptions = MangaListFilterOptions()

	override suspend fun getList(order: SortOrder, filter: MangaListFilter): List<Manga> {
		val query = filter.query.orEmpty().trim()
		val entries = ArrayList<JSONObject>()
		var page = 1
		while (page <= MAX_LIST_PAGES) {
			val url = buildString {
				append("https://").append(domain).append("/api/v1/mangas?page=").append(page)
				if (query.isNotEmpty()) append("&q=").append(query.urlEncoded())
			}
			val json = webClient.httpGet(url).parseJson()
			val data = json.optJSONArray("data") ?: break
			if (data.length() == 0) break
			for (i in 0 until data.length()) data.optJSONObject(i)?.let(entries::add)
			val total = json.optInt("total", 0)
			val limit = json.optInt("limit", data.length()).coerceAtLeast(1)
			if (page * limit >= total) break
			page++
		}
		return parseLatest(entries)
	}

	/** Latest releases list one entry per chapter: keep the newest entry of each series. */
	internal fun parseLatest(entries: List<JSONObject>): List<Manga> {
		val seen = LinkedHashMap<String, Manga>()
		for (e in entries) {
			val mangaSlug = e.getStringOrNull("mangaSlug") ?: continue
			if (mangaSlug in seen) continue
			val prefix = prefixOf(e.getStringOrNull("slug")) ?: continue
			seen[mangaSlug] = Manga(
				id = generateUid(prefix),
				title = decode(e.getStringOrNull("title") ?: continue),
				altTitles = emptySet(),
				url = "/manga/$mangaSlug",
				publicUrl = "https://$domain/manga/$mangaSlug",
				rating = RATING_UNKNOWN,
				contentRating = null,
				coverUrl = e.getStringOrNull("cover"),
				tags = emptySet(),
				state = null,
				authors = emptySet(),
				source = source,
			)
		}
		return seen.values.toList()
	}

	override suspend fun getDetails(manga: Manga): Manga {
		val mangaSlug = mangaSlugOf(manga)
		val json = webClient.httpGet(
			"https://$domain/api/v1/manga?manga=${mangaSlug.urlEncoded()}&chapterLimit=$CHAPTER_LIMIT",
		).parseJson()
		return parseDetails(manga, mangaSlug, json)
	}

	internal fun parseDetails(manga: Manga, mangaSlug: String, json: JSONObject): Manga {
		val info = json.optJSONObject("info")
		val chapters = json.optJSONArray("chapters") ?: JSONArray()
		val list = (0 until chapters.length()).mapNotNull { i ->
			val c = chapters.optJSONObject(i) ?: return@mapNotNull null
			val slug = c.getStringOrNull("slug") ?: return@mapNotNull null
			val number = c.optDouble("num", Double.NaN).takeIf { !it.isNaN() }?.toFloat() ?: return@mapNotNull null
			val name = c.getStringOrNull("title")?.let(::decode)?.trim()?.takeIf { it.isNotEmpty() }
			MangaChapter(
				id = generateUid("https://mangamoins.com/?scan=$slug"),
				title = name?.let { "Chapitre ${formatNumber(number)} : $it" } ?: "Chapitre ${formatNumber(number)}",
				number = number,
				volume = 0,
				url = "/scan/$slug",
				scanlator = null,
				uploadDate = c.optLong("time", 0L) * 1000L,
				branch = null,
				source = source,
			)
		}.distinctBy { it.id }.sortedBy { it.number }
		return manga.copy(
			title = info?.getStringOrNull("title")?.let(::decode) ?: manga.title,
			url = "/manga/$mangaSlug",
			publicUrl = "https://$domain/manga/$mangaSlug",
			coverUrl = info?.getStringOrNull("cover") ?: manga.coverUrl,
			authors = info?.getStringOrNull("author")?.split(',', '&')?.map { it.trim() }
				?.filter { it.isNotEmpty() }?.toSet() ?: manga.authors,
			description = info?.getStringOrNull("description")?.let(::decode),
			state = when (info?.getStringOrNull("status")?.lowercase(Locale.ROOT)) {
				"en cours" -> MangaState.ONGOING
				"terminé", "termine", "fini" -> MangaState.FINISHED
				else -> manga.state
			},
			chapters = list,
		)
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val slug = chapterSlugOf(chapter.url)
		val json = webClient.httpGet("https://$domain/api/v1/scan?slug=${slug.urlEncoded()}").parseJson()
		return parsePages(json)
	}

	internal fun parsePages(json: JSONObject): List<MangaPage> {
		val count = json.optInt("pageNumbers", 0)
		val base = json.getStringOrNull("pagesBaseUrl")?.trimEnd('/')
		if (count <= 0 || base == null || !base.startsWith("https://")) return emptyList()
		return (1..count).map { n ->
			val url = "$base/${String.format(Locale.ROOT, "%02d", n)}.webp"
			MangaPage(id = generateUid(url), url = url, preview = null, source = source)
		}
	}

	/** Saved favourites may still carry the old prefix ("OP"); resolve it through the latest releases. */
	private suspend fun mangaSlugOf(manga: Manga): String {
		if (manga.url.startsWith("/manga/")) return manga.url.removePrefix("/manga/").trim('/')
		val prefix = manga.url.trim()
		var page = 1
		while (page <= MAX_LIST_PAGES) {
			val json = webClient.httpGet("https://$domain/api/v1/mangas?page=$page").parseJson()
			val data = json.optJSONArray("data") ?: break
			if (data.length() == 0) break
			for (i in 0 until data.length()) {
				val e = data.optJSONObject(i) ?: continue
				if (prefixOf(e.getStringOrNull("slug")) == prefix) {
					e.getStringOrNull("mangaSlug")?.let { return it }
				}
			}
			page++
		}
		throw org.koitharu.kotatsu.parsers.exception.ParseException("Série MangaMoins introuvable : $prefix", manga.url)
	}

	internal companion object {
		const val MAX_LIST_PAGES = 20
		const val CHAPTER_LIMIT = 10000

		/** "OP1202" -> "OP", "LCDL76.2" -> "LCDL". */
		fun prefixOf(chapterSlug: String?): String? =
			chapterSlug?.trim()?.replace(Regex("""\d+(?:\.\d+)?$"""), "")?.takeIf { it.isNotEmpty() }

		/** "/scan/OP1202" or the old "https://mangamoins.com/?scan=OP1202" -> "OP1202". */
		fun chapterSlugOf(url: String): String =
			url.substringAfter("?scan=", url.substringAfterLast("/scan/")).substringBefore('&').trim('/')

		fun formatNumber(n: Float): String = if (n % 1f == 0f) n.toInt().toString() else n.toString()

		fun decode(s: String): String = Parser.unescapeEntities(s, false)
	}
}
