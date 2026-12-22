package org.koitharu.kotatsu.parsers.site.hotcomics.fr

import org.koitharu.kotatsu.parsers.util.generateUid
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.hotcomics.HotComicsParser
import org.koitharu.kotatsu.parsers.util.toAbsoluteUrl
import org.koitharu.kotatsu.parsers.util.parseHtml
import kotlinx.coroutines.sync.withLock

@MangaSourceParser("TOOMICSFR", "TooMicsFr", "fr")
internal class TooMicsFr(context: MangaLoaderContext) :
	HotComicsParser(context, MangaParserSource.TOOMICSFR, "toomics.com") {
	override val isSearchSupported = true
	override val mangasUrl: String
		get() = if (domain.endsWith("/fr")) "/webtoon/ranking/genre" else "/fr/webtoon/ranking/genre"
	override val selectMangas = "li > div.visual"
	override val selectMangaChapters = "li.normal_ep:has(.coin-type1)"
	override val selectTagsList = "div.genre_list li:not(.on) a"
	override val selectPages = "div[id^=load_image_] img"
	override val onePage = true

	// The base parser forces a desktop Chrome agent. On a phone the verification WebView then claims a
	// desktop while every fingerprint says Android, and Toomics' Cloudflare check loops forever.
	// Use the engine's own agent (the site serves the same catalogue to it).
	override fun getRequestHeaders(): okhttp3.Headers = okhttp3.Headers.Builder()
		.add("User-Agent", context.getDefaultUserAgent())
		.build()

	// Saved domains can still include /fr. Keep the unprefixed paths used for historical IDs.
	private fun frenchUrl(path: String): String =
		path.removePrefix("/fr/").toAbsoluteUrl(domain.removeSuffix("/fr") + "/fr")

	private val searchMutex = kotlinx.coroutines.sync.Mutex()
    private var cachedQuery = ""
    private var nextRawPage = 1
    private var searchFinished = false
    private val searchResults = LinkedHashMap<Long, Manga>()

    override suspend fun getListPage(
        page: Int,
        order: SortOrder,
        filter: MangaListFilter
    ): List<Manga> {
        val query = filter.query?.trim().orEmpty()

        if (query.isEmpty()) {
            // With a phone agent the ranking page is rendered by JavaScript (empty placeholders in HTML);
            // its data comes from this JSON endpoint, which the site's own page calls.
            val all = rankingCatalogue()
            val wanted = filter.tags.mapTo(HashSet()) { it.title.lowercase() }
            val list = if (wanted.isEmpty()) all else all.filter { m -> m.tags.any { it.title.lowercase() in wanted } }
            return list.drop((page - 1) * 20).take(20)
        }

        if (page !in 1..15) return emptyList()

        searchMutex.lock()
        try {
            if (page == 1 || cachedQuery != query) {
                cachedQuery = query
                nextRawPage = 1
                searchFinished = false
                searchResults.clear()
            }

            val target = page * 20

            while (!searchFinished && searchResults.size < target) {
                val (items, rawCount) = fetchSearchPage(query, nextRawPage)

                for (item in items) {
                    searchResults.putIfAbsent(item.id, item)
                }

                nextRawPage++

                if (rawCount < 20 || nextRawPage > 15) {
                    searchFinished = true
                }
            }

            return searchResults.values
                .drop((page - 1) * 20)
                .take(20)
        } finally {
            searchMutex.unlock()
        }
    }

    private suspend fun fetchSearchPage(
        query: String,
        page: Int
    ): Pair<List<Manga>, Int> {
        val host = domain.removeSuffix("/fr")
            val encoded = java.net.URLEncoder.encode(query, "UTF-8")
            val searchUrl = "https://$host/fr/webtoon/get_search_data_v2?keyword=$encoded&page=$page"

            val headers = okhttp3.Headers.Builder()
                .add("Accept", "application/json")
                .add("X-Requested-With", "XMLHttpRequest")
                .add("Referer", "https://$host/fr/webtoon/search_v2")
                .build()



            val json = org.json.JSONObject(
                webClient.httpGet(searchUrl, headers).use {
                    requireNotNull(it.body).string()
                }
            )

            val hits = json.getJSONObject("searchResult")
                .getJSONObject("hits").getJSONArray("hits")

            val results = ArrayList<Manga>()

            for (i in 0 until hits.length()) {
                val item = hits.getJSONObject(i).getJSONObject("_source")
                val idx = item.optLong("toon_idx", 0)
                val title = item.optString("title").trim()

                if (idx <= 0 || title.isBlank()) continue

                val icons = item.optJSONObject("icons")


                // Respect family mode and exclude restricted results.
                if (item.optString("adult_yn") != "N" ||
                    icons?.optString("age18_yn") != "N") continue

                val url = "/webtoon/episode/toon/$idx"
                val author = item.optJSONObject("author")

                results.add(Manga(
                    id = generateUid(url),
                    title = title,
                    altTitles = emptySet(),
                    url = url,
                    publicUrl = frenchUrl(url),
                    coverUrl = item.optJSONObject("image")
                        ?.optString("general_thumbnail")
                        ?.takeIf { it.isNotBlank() },
                    rating = RATING_UNKNOWN,
                    description = null,
                    tags = emptySet(),
                    authors = setOfNotNull(
                        author?.optString("writer"),
                        author?.optString("painter")
                    ).filter { it.isNotBlank() }.toSet(),
                    state = if (icons?.optString("end_yn") == "Y")
                        MangaState.FINISHED else null,
                    source = source,
                    contentRating = null
                ))
            }



        return results.distinctBy { it.id } to hits.length()
    }

	private val rankingMutex = kotlinx.coroutines.sync.Mutex()
	private var rankingCache: List<Manga>? = null

	private suspend fun rankingCatalogue(): List<Manga> = rankingMutex.withLock {
		rankingCache?.let { return@withLock it }
		val host = domain.removeSuffix("/fr")
		val headers = okhttp3.Headers.Builder()
			.add("Accept", "application/json")
			.add("X-Requested-With", "XMLHttpRequest")
			.add("Referer", "https://$host/fr/webtoon/ranking/genre")
			.build()
		val json = org.json.JSONObject(
			webClient.httpGet("https://$host/fr/webtoon/get_ranking_genre", headers).use {
				requireNotNull(it.body).string()
			},
		)
		parseRanking(json).also { rankingCache = it }
	}

	/** `data` is a list of genre groups, each a list of series; a series appears in several groups. */
	internal fun parseRanking(json: org.json.JSONObject): List<Manga> {
		val groups = json.optJSONArray("data") ?: return emptyList()
		val out = LinkedHashMap<String, Manga>()
		for (g in 0 until groups.length()) {
			val items = groups.optJSONArray(g) ?: continue
			for (i in 0 until items.length()) {
				val item = items.optJSONObject(i) ?: continue
				val idx = item.optString("toon_idx").trim().takeIf { it.isNotEmpty() && it != "0" } ?: continue
				if (idx in out) continue
				val title = item.optString("display_title").trim().takeIf { it.isNotEmpty() } ?: continue
				// Same family-mode rule as search: leave out titles flagged 18+.
				if (item.optString("icon_nineteen").isNotBlank()) continue
				val url = "/webtoon/episode/toon/$idx"
				val genres = listOf(item.optString("genre"), item.optString("second_genre"))
					.map { it.trim() }.filter { it.isNotEmpty() }
				out[idx] = Manga(
					id = generateUid(url),
					title = title,
					altTitles = emptySet(),
					url = url,
					publicUrl = frenchUrl(url),
					coverUrl = item.optString("img_path").takeIf { it.startsWith("https://") },
					rating = RATING_UNKNOWN,
					description = null,
					tags = genres.mapTo(LinkedHashSet()) { MangaTag(title = it, key = it, source = source) },
					authors = emptySet(),
					state = if (item.optBoolean("bIsFinish")) MangaState.FINISHED else null,
					source = source,
					contentRating = null,
				)
			}
		}
		return out.values.toList()
	}

	override suspend fun getDetails(manga: Manga): Manga {
		val url = frenchUrl(manga.url)
		// Reached from anywhere else on the site, a series opens on its first episode instead of the list of them.
		// The application names the home page when a request names none
		val doc = webClient.httpGet(url, okhttp3.Headers.headersOf("Referer", url)).parseHtml()
		val links = doc.select("a.js-episode-link")
		if (links.isEmpty()) {
			return super.getDetails(manga.copy(url = url)).copy(url = manga.url, publicUrl = url)
		}
		return parseMobileDetails(manga, doc).copy(url = manga.url, publicUrl = url)
	}

	/**
	 * Mobile series page: one `a.js-episode-link` per episode. Episodes that can be read freely open
	 * the reader directly (`location.href='…'`); the others open the login or coin dialog and are left
	 * out, since Yomea does not sign in or pay.
	 */
	internal fun parseMobileDetails(manga: Manga, doc: org.jsoup.nodes.Document): Manga {
		fun meta(name: String) = doc.selectFirst("meta[property=$name], meta[name=$name]")?.attr("content")
			?.trim()?.takeIf { it.isNotEmpty() }
		val chapters = doc.select("a.js-episode-link").mapNotNull { a ->
			val onclick = a.attr("onclick")
			if (!onclick.contains("location.href='")) return@mapNotNull null
			val href = onclick.substringAfter("location.href='").substringBefore("'")
			if (!href.contains("/webtoon/detail/")) return@mapNotNull null
			val chapterUrl = "/" + href.removePrefix("/").substringAfter('/') // remove /fr
			val number = a.selectFirst(".cell-caption small")?.text()
				?.let { Regex("""(\d+(?:[.,]\d+)?)""").find(it)?.value?.replace(',', '.')?.toFloatOrNull() }
				?: chapterUrl.substringAfter("/ep/").substringBefore('/').toFloatOrNull()
				?: return@mapNotNull null
			MangaChapter(
				id = generateUid(chapterUrl),
				title = a.selectFirst(".cell-caption .title")?.text()?.trim()?.takeIf { it.isNotEmpty() },
				number = number,
				volume = 0,
				url = chapterUrl,
				scanlator = null,
				uploadDate = parseFrenchShortDate(a.selectFirst(".cell-caption time")?.text()),
				branch = null,
				source = source,
			)
		}.distinctBy { it.id }.sortedBy { it.number }
		return manga.copy(
			title = meta("og:title")?.removePrefix("Toomics - ")?.trim() ?: manga.title,
			coverUrl = manga.coverUrl ?: meta("og:image"),
			description = meta("description") ?: manga.description,
			chapters = chapters,
		)
	}

	/** "5 Sept. 2019", "26 janv. 2020" → epoch millis, or 0. */
	internal fun parseFrenchShortDate(text: String?): Long {
		val parts = text?.trim()?.lowercase(java.util.Locale.ROOT)?.split(Regex("""\s+""")) ?: return 0L
		if (parts.size != 3) return 0L
		val day = parts[0].toIntOrNull() ?: return 0L
		val year = parts[2].toIntOrNull() ?: return 0L
		val m = parts[1].trimEnd('.')
		val month = listOf("janv", "févr", "mars", "avr", "mai", "juin", "juil", "août", "sept", "oct", "nov", "déc")
			.indexOfFirst { m.startsWith(it) || it.startsWith(m) }.takeIf { it >= 0 } ?: return 0L
		return java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
			clear(); set(year, month, day)
		}.timeInMillis
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> =
		super.getPages(chapter.copy(url = frenchUrl(chapter.url)))
}
