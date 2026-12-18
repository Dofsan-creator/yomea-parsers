package org.koitharu.kotatsu.parsers.site.hotcomics.fr

import org.koitharu.kotatsu.parsers.util.generateUid
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.hotcomics.HotComicsParser
import org.koitharu.kotatsu.parsers.util.toAbsoluteUrl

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
            return super.getListPage(page, order, filter)
                .map { it.copy(publicUrl = frenchUrl(it.url)) }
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

override suspend fun getDetails(manga: Manga): Manga {
		val url = frenchUrl(manga.url)
		return super.getDetails(manga.copy(url = url)).copy(url = manga.url, publicUrl = url)
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> =
		super.getPages(chapter.copy(url = frenchUrl(chapter.url)))
}
