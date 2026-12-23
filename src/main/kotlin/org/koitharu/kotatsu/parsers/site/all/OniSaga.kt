package org.koitharu.kotatsu.parsers.site.all

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.PagedMangaParser
import org.koitharu.kotatsu.parsers.exception.ParseException
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.network.UserAgents
import org.koitharu.kotatsu.parsers.util.*
import java.text.SimpleDateFormat
import java.util.EnumSet
import java.util.LinkedHashMap
import java.util.Locale
import java.util.TimeZone

/**
 * The site as rebuilt in 2026 (Next.js): everything needed is in the HTML it serves. Elements are found by their
 * links and data attributes, the class names being generated at each of its builds.
 *
 * - list: `/browse`, whose next page is a link holding a cursor;
 * - title: `/title/{slug}?lang=..&chapters=all`, by hundreds, the next ones behind a `cc` cursor. Chapters with
 *   nothing in the language asked for are listed too, without a release;
 * - reader: `/read/{slug}/{release}`, with the image addresses. Those expire, so a page keeps its place in the
 *   reader and its address is asked for when it is loaded, which a download may do much later.
 */
internal abstract class OniSagaParser(
	context: MangaLoaderContext,
	source: MangaParserSource,
	private val siteLanguage: String,
) : PagedMangaParser(context, source, PAGE_SIZE) {

	override val configKeyDomain = ConfigKey.Domain("onisaga.com")
	override val userAgentKey = ConfigKey.UserAgent(UserAgents.CHROME_DESKTOP)

	override val availableSortOrders: Set<SortOrder> = EnumSet.of(
		SortOrder.UPDATED,
		SortOrder.NEWEST,
		SortOrder.ALPHABETICAL,
	)

	override val filterCapabilities = MangaListFilterCapabilities(
		isMultipleTagsSupported = true,
		isSearchSupported = true,
		isSearchWithFiltersSupported = true,
	)

	/** Address of the page that follows, by the address of a list page. */
	private val nextPages = lruCache<String, String>(NEXT_PAGES_CACHE_SIZE)
	private val readers = lruCache<String, Reader>(READERS_CACHE_SIZE)
	private val readerMutex = Mutex()

	override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
		super.onCreateConfig(keys)
		keys.add(userAgentKey)
		keys.add(ConfigKey.InterceptCloudflare(defaultValue = true))
	}

	override fun getRequestHeaders(): Headers = super.getRequestHeaders().newBuilder()
		.set("Referer", "https://$domain/")
		.build()

	override suspend fun getFilterOptions() = MangaListFilterOptions(
		availableTags = GENRES.mapTo(linkedSetOf()) { MangaTag(key = it.toGenreKey(), title = it, source = source) },
		availableStates = EnumSet.of(
			MangaState.ONGOING,
			MangaState.FINISHED,
			MangaState.PAUSED,
			MangaState.ABANDONED,
		),
		availableContentTypes = EnumSet.of(ContentType.MANGA, ContentType.MANHWA, ContentType.MANHUA),
	)

	override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		var url = listUrl(order, filter)
		// The pages before this one are known from having been listed; the site is only asked again if they are not
		repeat(page - 1) {
			url = synchronized(nextPages) { nextPages[url] }
				?: loadList(url).nextPageUrl(url)
				?: return emptyList()
		}
		val document = loadList(url)
		document.nextPageUrl(url)
		val state = filter.states.singleOrNull()
		return document.select("[data-ui=work-card]").mapNotNull { it.toManga(state) }.distinctBy { it.url }
	}

	private fun listUrl(order: SortOrder, filter: MangaListFilter): String = "https://$domain/browse".toHttpUrl()
		.newBuilder()
		.apply {
			addQueryParameter("lang", siteLanguage)
			// The site has novels in text too, which there are no pages of
			addQueryParameter("medium", "comic")
			filter.query?.trim()?.nullIfEmpty()?.let { addQueryParameter("q", it) }
			filter.tags.map { it.key }.sorted().forEach { addQueryParameter("genre", it) }
			filter.states.sorted().forEach { state -> state.toSiteStatus()?.let { addQueryParameter("status", it) } }
			filter.types.sorted().forEach { type -> type.toSiteOrigin()?.let { addQueryParameter("origin", it) } }
			when (order) {
				SortOrder.NEWEST -> addQueryParameter("sort", "new")
				SortOrder.ALPHABETICAL -> addQueryParameter("sort", "title")
				else -> Unit
			}
		}.build().toString()

	private suspend fun loadList(url: String): Document = webClient.httpGet(url).parseHtml()

	private fun Document.nextPageUrl(url: String): String? = selectLast("a[href*='cursor=']")
		?.attr("href")
		?.toAbsoluteUrl(domain)
		?.takeIf { it != url }
		?.also { next -> synchronized(nextPages) { nextPages[url] = next } }

	private fun Element.toManga(state: MangaState?): Manga? {
		val slug = selectFirst("a[href^='/title/']")?.attr("href")?.toSlug() ?: return null
		return newManga(slug).copy(
			title = selectFirst("h3")?.text()?.nullIfEmpty() ?: return null,
			coverUrl = selectFirst("img[src*='/api/covers/']")?.attr("src")?.toAbsoluteUrl(domain),
			contentRating = when (attr("data-card-rating")) {
				"safe" -> ContentRating.SAFE
				"suggestive" -> ContentRating.SUGGESTIVE
				"" -> null
				else -> ContentRating.ADULT
			},
			state = state,
		)
	}

	private fun newManga(slug: String) = Manga(
		// Made of the address the site had before, for the titles already in a library to stay the same ones
		id = generateUid("/manga/$slug"),
		title = slug.replace('-', ' ').replaceFirstChar { it.titlecase(Locale.ROOT) },
		altTitles = emptySet(),
		url = "/title/$slug",
		publicUrl = "https://$domain/title/$slug?lang=$siteLanguage",
		rating = RATING_UNKNOWN,
		contentRating = null,
		coverUrl = null,
		tags = emptySet(),
		state = null,
		authors = emptySet(),
		source = source,
	)

	override suspend fun getDetails(manga: Manga): Manga {
		val slug = manga.url.toSlug() ?: throw ParseException("OniSaga: not a title", manga.url)
		val first = "https://$domain/title/$slug?lang=$siteLanguage&chapters=all"
		var document = webClient.httpGet(first).parseHtml()
		val series = document.select("script[type='application/ld+json']").firstNotNullOfOrNull { script ->
			runCatching { JSONObject(script.data()) }.getOrNull()?.takeIf { it.optString("@type") == "ComicSeries" }
		}
		val cover = document.selectFirst("img[src*='/api/covers/']")?.attr("src")?.nullIfEmpty()?.toAbsoluteUrl(domain)
		val chapters = LinkedHashMap<String, MangaChapter>()
		val visited = hashSetOf(first)
		while (true) {
			document.select("[data-unit]").forEach { unit ->
				unit.toChapter(chapters.size)?.let { chapters.putIfAbsent(it.url, it) }
			}
			val next = document.select("a[href*='cc=']")
				.map { it.attr("href").toAbsoluteUrl(domain) }
				.lastOrNull { it.toHttpUrl().queryParameter("tab") == null }
				?: break
			if (!visited.add(next)) break
			document = webClient.httpGet(next).parseHtml()
		}
		return manga.copy(
			title = series?.optString("name")?.nullIfEmpty() ?: manga.title,
			altTitles = series?.optJSONArray("alternateName").strings(),
			description = series?.optString("description")?.nullIfEmpty() ?: manga.description,
			// The "image" the page declares answers 404 for some titles; the cover it shows does not
			largeCoverUrl = null,
			coverUrl = manga.coverUrl ?: cover ?: series?.optString("image")?.nullIfEmpty(),
			authors = series?.let { it.optJSONArray("author").names() + it.optJSONArray("creator").names() }.orEmpty(),
			tags = series?.optJSONArray("genre").strings().mapTo(linkedSetOf()) {
				MangaTag(key = it.toGenreKey(), title = it, source = source)
			},
			publicUrl = "https://$domain/title/$slug?lang=$siteLanguage",
			chapters = chapters.values.toList(),
		)
	}

	private fun Element.toChapter(index: Int): MangaChapter? {
		// Without a release, the chapter is one the site has nothing of in this language
		if (attr("data-releases").isEmpty()) return null
		val link = if (attr("href").startsWith("/read/")) this else selectFirst("a[href^='/read/']")
		val url = link?.attr("href")?.substringBefore('?')?.nullIfEmpty() ?: return null
		val name = visibleText("[id$='-n']")
		return MangaChapter(
			id = generateUid(url),
			title = visibleText("[id$='-t']"),
			number = CHAPTER_NUMBER.find(name.orEmpty())?.groupValues?.get(1)?.toFloatOrNull() ?: (index + 1f),
			volume = parents().firstOrNull { it.tagName() == "details" }?.selectFirst("summary")?.text()
				?.let { VOLUME_NUMBER.find(it) }?.groupValues?.get(1)?.toIntOrNull() ?: 0,
			url = url,
			scanlator = null,
			uploadDate = selectFirst("time[datetime]")?.attr("datetime").parseDate(),
			branch = null,
			source = source,
		)
	}

	/** Some text is there for screen readers only, and repeats the number of the chapter as its title. */
	private fun Element.visibleText(selector: String): String? = selectFirst(selector)?.clone()
		?.also { it.select(".sr-only").remove() }
		?.text()?.nullIfEmpty()

	private fun String?.parseDate(): Long {
		val seconds = this?.substringBefore('.')?.substringBefore('Z') ?: return 0L
		val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT)
		format.timeZone = TimeZone.getTimeZone("UTC")
		return format.parseSafe(seconds)
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val images = loadReader(chapter.url, isFresh = true).images
		if (images.isEmpty()) throw ParseException("OniSaga: no page found in the chapter", chapter.url)
		return images.keys.map { imageId ->
			val url = "${chapter.url}#$imageId"
			MangaPage(id = generateUid(url), url = url, preview = null, source = source)
		}
	}

	override suspend fun getPageUrl(page: MangaPage): String {
		val chapterUrl = page.url.substringBefore('#')
		val imageId = page.url.substringAfter('#')
		return loadReader(chapterUrl, isFresh = false).images[imageId]
			?: throw ParseException("OniSaga: the page is not in the chapter any more", page.url)
	}

	/** The reader of a chapter, from memory while the addresses of its images are good. */
	private suspend fun loadReader(chapterUrl: String, isFresh: Boolean): Reader = readerMutex.withLock {
		val now = System.currentTimeMillis()
		readers[chapterUrl]?.takeIf { !isFresh && it.expiresAt - EXPIRY_MARGIN_MS > now }?.let { return@withLock it }
		val images = LinkedHashMap<String, String>()
		webClient.httpGet(chapterUrl.toAbsoluteUrl(domain)).parseHtml().select("img[src*='/api/media/']").forEach {
			val url = it.attr("src").toAbsoluteUrl(domain)
			images.putIfAbsent(url.toHttpUrl().pathSegments.last(), url)
		}
		val expiresAt = images.values.mapNotNull { it.toHttpUrl().queryParameter("e")?.toLongOrNull() }
			.minOrNull()?.times(1000L) ?: (now + DEFAULT_EXPIRY_MS)
		Reader(images, expiresAt).also { readers[chapterUrl] = it }
	}

	override suspend fun resolveLink(resolver: LinkResolver, link: HttpUrl): Manga? {
		if (link.host != domain) return null
		val slug = link.encodedPath.toSlug() ?: return null
		return getDetails(newManga(slug))
	}

	/** Of a title or a chapter, and of a title as its address was before (`/manga/..`). */
	private fun String.toSlug(): String? {
		val segments = substringBefore('?').trim('/').split('/')
		return segments.getOrNull(1)?.takeIf { it.isNotEmpty() && segments[0] in TITLE_PATHS }
	}

	private fun String.toGenreKey() = lowercase(Locale.ROOT).replace("'", "").replace("\u2019", "").replace(' ', '-')

	private fun MangaState.toSiteStatus(): String? = when (this) {
		MangaState.ONGOING -> "releasing"
		MangaState.FINISHED -> "completed"
		MangaState.PAUSED -> "hiatus"
		MangaState.ABANDONED -> "cancelled"
		else -> null
	}

	private fun ContentType.toSiteOrigin(): String? = when (this) {
		ContentType.MANGA -> "manga"
		ContentType.MANHWA -> "manhwa"
		ContentType.MANHUA -> "manhua"
		else -> null
	}

	private fun JSONArray?.strings(): Set<String> =
		if (this == null) emptySet() else (0 until length()).mapNotNullTo(linkedSetOf()) { optString(it).nullIfEmpty() }

	private fun JSONArray?.names(): Set<String> = if (this == null) {
		emptySet()
	} else {
		(0 until length()).mapNotNullTo(linkedSetOf()) { optJSONObject(it)?.optString("name")?.nullIfEmpty() }
	}

	/** Image addresses by the identifier the site gives each image, in reading order. */
	private class Reader(val images: Map<String, String>, val expiresAt: Long)

	// The last argument is the language as the site writes it in its addresses
	@MangaSourceParser("ONISAGA_EN", "OniSaga (English)", "en")
	class English(context: MangaLoaderContext) : OniSagaParser(context, MangaParserSource.ONISAGA_EN, "en")

	@MangaSourceParser("ONISAGA_FR", "OniSaga (Français)", "fr")
	class French(context: MangaLoaderContext) : OniSagaParser(context, MangaParserSource.ONISAGA_FR, "fr")

	@MangaSourceParser("ONISAGA_JA", "OniSaga (日本語)", "ja")
	class Japanese(context: MangaLoaderContext) : OniSagaParser(context, MangaParserSource.ONISAGA_JA, "ja")

	@MangaSourceParser("ONISAGA_PT_BR", "OniSaga (Português Brasileiro)", "pt")
	class BrazilianPortuguese(context: MangaLoaderContext) :
		OniSagaParser(context, MangaParserSource.ONISAGA_PT_BR, "pt-BR")

	@MangaSourceParser("ONISAGA_PT", "OniSaga (Português)", "pt")
	class Portuguese(context: MangaLoaderContext) : OniSagaParser(context, MangaParserSource.ONISAGA_PT, "pt")

	@MangaSourceParser("ONISAGA_ES_419", "OniSaga (Español Latinoamérica)", "es")
	class LatinAmericanSpanish(context: MangaLoaderContext) :
		OniSagaParser(context, MangaParserSource.ONISAGA_ES_419, "es-419")

	@MangaSourceParser("ONISAGA_ES", "OniSaga (Español)", "es")
	class Spanish(context: MangaLoaderContext) : OniSagaParser(context, MangaParserSource.ONISAGA_ES, "es")

	private companion object {
		const val PAGE_SIZE = 60
		const val NEXT_PAGES_CACHE_SIZE = 256
		const val READERS_CACHE_SIZE = 8
		const val EXPIRY_MARGIN_MS = 60_000L
		const val DEFAULT_EXPIRY_MS = 5 * 60_000L
		val TITLE_PATHS = setOf("title", "read", "manga")
		val CHAPTER_NUMBER = Regex("(\\d+(?:\\.\\d+)?)")
		val VOLUME_NUMBER = Regex("^Volume (\\d+)")

		val GENRES = listOf(
			"Action", "Adventure", "Boys Love", "Comedy", "Cooking", "Crime", "Drama", "Fantasy", "Gender Bender",
			"Girls' Love", "Harem", "Historical", "Horror", "Isekai", "Magical Girls", "Martial Arts", "Mecha",
			"Medical", "Music", "Mystery", "Philosophical", "Psychological", "Romance", "Science Fiction",
			"Slice of Life", "Sports", "Superhero", "Supernatural", "Thriller", "Tragedy", "Wuxia",
		)

		fun <K, V> lruCache(size: Int) = object : LinkedHashMap<K, V>(16, 0.75f, true) {
			override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = this.size > size
		}
	}
}
