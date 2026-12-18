package org.koitharu.kotatsu.parsers.site.fr

import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.PagedMangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.*

@MangaSourceParser("LIRESCAN", "LireScan", "fr")
internal class LireScan(context: MangaLoaderContext) : PagedMangaParser(context, MangaParserSource.LIRESCAN, 20) {

	override val availableSortOrders: Set<SortOrder> = EnumSet.of(SortOrder.UPDATED)

	override val configKeyDomain = ConfigKey.Domain("www.lire-manga.com")

	override val filterCapabilities: MangaListFilterCapabilities
		get() = MangaListFilterCapabilities(
			isSearchSupported = true,
		)

	override suspend fun getFilterOptions() = MangaListFilterOptions(
		availableTags = fetchAvailableTags(),
	)

	override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
		super.onCreateConfig(keys)
		keys.add(userAgentKey)
	}

	private var searchQuery: String? = null
    private var searchLastPage: Int? = null

    private val searchMutex = Mutex()

    override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> =
        searchMutex.withLock {
            loadListPage(page, order, filter)
        }

    private suspend fun loadListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
        val query = filter.query

        if (page == 1 || searchQuery != query) {
            searchQuery = query
            searchLastPage = null
        }

        if (!query.isNullOrEmpty() &&
            searchLastPage?.let { page > it } == true
        ) {
            return emptyList()
        }

        val url = buildString {
                append("https://")
                append(domain)
                append('/')

                if (page > 1) {
                        append("page/")
                        append(page)
                        append('/')
                }

                if (!filter.query.isNullOrEmpty()) {
                        append("?s=")
                        append(filter.query.urlEncoded())
                }
        }

        val doc = webClient.httpGet(url).parseHtml()

        if (!query.isNullOrEmpty()) {
            val hasNext = doc.selectFirst(
                ".pagination a.next, .pagination a.nextpostslink"
            ) != null

            if (!hasNext) {
                searchLastPage = page
            }
        }

        return doc.select(".bsx:not(.popularslider .bsx)").mapNotNull { div ->
                val a = div.selectFirst("a[href*=/manga/]")
                        ?: return@mapNotNull null

                val href = a.attrAsRelativeUrl("href")

                val title = a.attr("title").trim()
                        .ifEmpty { div.select(".tt").text().trim() }

                if (title.isBlank()) return@mapNotNull null

                val image = div.selectFirst("img")
                        ?: return@mapNotNull null

                Manga(
                        id = generateUid(href),
                        title = title,
                        altTitles = emptySet(),
                        url = href,
                        publicUrl = href.toAbsoluteUrl(domain),
                        rating = div.selectFirst(".numscore")
                                ?.text()?.replace(',', '.')
                                ?.toFloatOrNull()?.div(10f)
                                ?: RATING_UNKNOWN,
                        contentRating = null,
                        coverUrl = image.attrAsAbsoluteUrl("src"),
                        tags = emptySet(),
                        state = null,
                        authors = emptySet(),
                        source = source,
                )
        }.distinctBy { it.id }
}
override suspend fun getDetails(manga: Manga): Manga {
		val root = webClient.httpGet(manga.url.toAbsoluteUrl(domain)).parseHtml()
		val dateFormat = SimpleDateFormat("dd-MM-yyyy", Locale.FRANCE)
		val author = root.select("ul.pmovie__list li:contains(Artist(s):)").text()
			.replace("Artist(s):", "")
			.nullIfEmpty()
		return manga.copy(
			altTitles = setOfNotNull(
				root.select("ul.pmovie__list li:contains(Nom Alternatif:)").text()
					.replace("Nom Alternatif:", "").nullIfEmpty(),
			),
			state = when (root.select("ul.pmovie__list li:contains(Status:)").text()) {
				"Status: OnGoing", "Status: En cours" -> MangaState.ONGOING
				"Status: Fini" -> MangaState.FINISHED
				else -> null
			},
			tags = root.select("ul.pmovie__list li:contains(Genre:)").text()
				.replace("Genre:", "").split(" / ").mapToSet { tag ->
					MangaTag(
						key = tag.lowercase(),
						title = tag.toTitleCase(sourceLocale),
						source = source,
					)
				},
			authors = setOfNotNull(author),
			description = root.selectFirst("div.pmovie__text")?.html(),
			chapters = root.select("#chapterlist li[data-num]")
    .mapNotNull { row ->
        val a = row.selectFirst(".eph-num a[href]")
            ?: return@mapNotNull null

        val number = row.attr("data-num")
            .replace(',', '.')
            .toFloatOrNull()
            ?: return@mapNotNull null

        val href = a.attrAsRelativeUrl("href")

        val dateText = row.selectFirst(".chapterdate")
            ?.text()?.trim()

        val modernDateFormat = SimpleDateFormat(
            "MMMM d, yyyy", Locale.FRANCE
        ).apply {
            isLenient = false
        }

        MangaChapter(
            id = generateUid(href),
            title = row.selectFirst(".chapternum")
                ?.text()?.takeIf { it.isNotBlank() }
                ?: "Chapitre $number",
            number = number,
            volume = 0,
            url = href,
            scanlator = null,
            uploadDate = modernDateFormat.parseSafe(dateText),
            branch = null,
            source = source,
        )
    }.distinctBy { it.id }
    .sortedBy { it.number }
    .ifEmpty {
        root.select("ul li div.chapter")
				.mapChapters(reversed = true) { i, div ->
					val a = div.selectFirstOrThrow("a")
					val href = a.attrAsRelativeUrl("href")
					val name = a.text()
					val dateText = div.select("p").last()?.text()
					MangaChapter(
						id = generateUid(href),
						title = name,
						number = i.toFloat(),
						volume = 0,
						url = href,
						scanlator = null,
						uploadDate = dateFormat.parseSafe(dateText),
						branch = null,
						source = source,
					)
                }
				},
		)
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val fullUrl = chapter.url.toAbsoluteUrl(domain)
		val doc = webClient.httpGet(fullUrl).parseHtml()
		val pages = lireScanPages(doc.selectFirstOrThrow("script:containsData(chapter1)").data())
		return pages.map { img ->
			MangaPage(
				id = generateUid(img),
				url = img,
				preview = null,
				source = source,
			)
		}
	}

	private suspend fun fetchAvailableTags(): Set<MangaTag> {
		val doc = webClient.httpGet("https://$domain/").parseHtml()
		return doc.select(".nav-menu li a").mapToSet { a ->
			val key = a.attr("href").removeSuffix('/').substringAfterLast("manga/", "")
			MangaTag(
				key = key,
				title = a.text(),
				source = source,
			)
		}
	}
}
