package org.koitharu.kotatsu.parsers.site.madara.fr

import org.json.JSONArray
import org.json.JSONObject
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.PagedMangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.generateUid
import org.koitharu.kotatsu.parsers.util.json.getStringOrNull
import org.koitharu.kotatsu.parsers.util.parseJson
import org.koitharu.kotatsu.parsers.util.parseRaw
import org.koitharu.kotatsu.parsers.util.urlEncoded
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * x-manga.org is no longer a Madara site: it is a Next.js app backed by a public JSON API, which its own
 * pages call. `/api/mangas?page=N&sort=date|views|title|rating[&search=]` lists series (20 per page),
 * `/api/mangas/{slug}` gives the series and its chapters, and the reader page `/read/{chapterId}/` embeds
 * the page list (`pages[].filePath`) and the image host (`cdnUrl`). Images need the site as Referer,
 * which Yomea sends by default. Series keep their historical `/manga/{slug}/` URL, hence their IDs.
 */
@MangaSourceParser("SCANHENTAIMENU", "ScanHentai.Menu", "fr", ContentType.HENTAI)
internal class ScanHentaiMenu(context: MangaLoaderContext) :
	PagedMangaParser(context, MangaParserSource.SCANHENTAIMENU, 20) {

	override val configKeyDomain = ConfigKey.Domain("x-manga.org")

	override val availableSortOrders: Set<SortOrder> = linkedSetOf(
		SortOrder.UPDATED, SortOrder.POPULARITY, SortOrder.ALPHABETICAL, SortOrder.RATING,
	)

	override val filterCapabilities = MangaListFilterCapabilities(isSearchSupported = true)

	override suspend fun getFilterOptions(): MangaListFilterOptions = MangaListFilterOptions()

	override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		val sort = when (order) {
			SortOrder.POPULARITY -> "views"
			SortOrder.ALPHABETICAL -> "title"
			SortOrder.RATING -> "rating"
			else -> "date"
		}
		val url = buildString {
			append("https://").append(domain).append("/api/mangas?page=").append(page).append("&sort=").append(sort)
			filter.query?.trim()?.takeIf { it.isNotEmpty() }?.let { append("&search=").append(it.urlEncoded()) }
		}
		val json = webClient.httpGet(url).parseJson()
		val pagination = json.optJSONObject("pagination")
		if (pagination != null && page > pagination.optInt("totalPages", Int.MAX_VALUE)) return emptyList()
		return parseList(json.optJSONArray("mangas") ?: JSONArray())
	}

	internal fun parseList(array: JSONArray): List<Manga> = (0 until array.length()).mapNotNull { i ->
		val o = array.optJSONObject(i) ?: return@mapNotNull null
		val slug = o.getStringOrNull("slug") ?: return@mapNotNull null
		val title = o.getStringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
		val url = "/manga/$slug/"
		Manga(
			id = generateUid(url),
			title = title,
			altTitles = emptySet(),
			url = url,
			publicUrl = "https://$domain$url",
			rating = RATING_UNKNOWN,
			contentRating = ContentRating.ADULT,
			coverUrl = cover(o.getStringOrNull("coverPath")),
			tags = emptySet(),
			state = state(o.getStringOrNull("status")),
			authors = emptySet(),
			source = source,
		)
	}.distinctBy { it.id }

	override suspend fun getDetails(manga: Manga): Manga {
		val slug = manga.url.removePrefix("https://$domain").trim('/').substringAfter("manga/").substringBefore('/')
		val json = webClient.httpGet("https://$domain/api/mangas/${slug.urlEncoded()}").parseJson()
		return parseDetails(manga, json.optJSONObject("manga") ?: JSONObject())
	}

	internal fun parseDetails(manga: Manga, m: JSONObject): Manga {
		fun names(key: String) = m.optJSONArray(key)?.let { a ->
			(0 until a.length()).mapNotNull { a.optJSONObject(it)?.getStringOrNull("name")?.trim()?.takeIf(String::isNotEmpty) }
		}.orEmpty()
		val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).apply {
			timeZone = TimeZone.getTimeZone("UTC")
		}
		val chapters = m.optJSONArray("chapters") ?: JSONArray()
		val list = (0 until chapters.length()).mapNotNull { i ->
			val c = chapters.optJSONObject(i) ?: return@mapNotNull null
			val id = c.getStringOrNull("id") ?: return@mapNotNull null
			val url = "/read/$id/"
			MangaChapter(
				id = generateUid(url),
				title = c.getStringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() },
				number = c.optDouble("chapterNumber", (i + 1).toDouble()).toFloat(),
				volume = 0,
				url = url,
				scanlator = null,
				uploadDate = c.getStringOrNull("publishedAt")?.let { runCatching { dateFormat.parse(it)?.time }.getOrNull() } ?: 0L,
				branch = null,
				source = source,
			)
		}.distinctBy { it.id }.sortedBy { it.number }
		return manga.copy(
			title = m.getStringOrNull("title")?.trim() ?: manga.title,
			altTitles = setOfNotNull(m.getStringOrNull("alternativeName")?.trim()?.takeIf(String::isNotEmpty)),
			description = m.getStringOrNull("description"),
			coverUrl = cover(m.getStringOrNull("coverPath")) ?: manga.coverUrl,
			tags = (names("genres") + names("tags")).mapTo(LinkedHashSet()) { MangaTag(it, it, source) },
			authors = (names("authors") + names("artists")).toSet(),
			state = state(m.getStringOrNull("status")) ?: manga.state,
			contentRating = ContentRating.ADULT,
			chapters = list,
		)
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val html = webClient.httpGet("https://$domain${chapter.url}").parseRaw()
		return parseReaderPages(html)
	}

	/** The reader's server payload is escaped JSON inside `self.__next_f.push`; unescape and read it. */
	internal fun parseReaderPages(html: String): List<MangaPage> {
		val text = html.replace("\\\"", "\"").replace("\\/", "/")
		val cdn = Regex(""""cdnUrl"\s*:\s*"(https://[^"]+)"""").find(text)?.groupValues?.get(1)?.trimEnd('/')
			?: "https://$domain"
		val pages = Regex(""""pageNumber"\s*:\s*(\d+)\s*,\s*"filePath"\s*:\s*"([^"]+)"""").findAll(text)
			.map { it.groupValues[1].toInt() to it.groupValues[2] }
			.distinctBy { it.first }
			.sortedBy { it.first }
			.toList()
		return pages.map { (_, path) ->
			val url = if (path.startsWith("http")) path else cdn + "/" + path.trimStart('/')
			MangaPage(id = generateUid(url), url = url, preview = null, source = source)
		}
	}

	private fun cover(path: String?): String? = when {
		path.isNullOrBlank() -> null
		path.startsWith("http") -> path
		else -> "https://$domain/" + path.trimStart('/')
	}

	private fun state(status: String?): MangaState? = when (status?.uppercase(Locale.ROOT)) {
		"ONGOING" -> MangaState.ONGOING
		"COMPLETED", "FINISHED" -> MangaState.FINISHED
		"HIATUS" -> MangaState.PAUSED
		"CANCELLED", "DROPPED" -> MangaState.ABANDONED
		else -> null
	}
}
