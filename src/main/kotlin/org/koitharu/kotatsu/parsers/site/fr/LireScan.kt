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

// Display name follows the site's current brand (lire-manga.com); the LIRESCAN id is unchanged.
@MangaSourceParser("LIRESCAN", "Lire Manga", "fr")
internal class LireScan(context: MangaLoaderContext) : PagedMangaParser(context, MangaParserSource.LIRESCAN, 20) {

	override val availableSortOrders: Set<SortOrder> = EnumSet.of(
        SortOrder.UPDATED,
        SortOrder.ALPHABETICAL,
        SortOrder.ALPHABETICAL_DESC,
        SortOrder.ADDED,
        SortOrder.POPULARITY,
    )

	override val configKeyDomain = ConfigKey.Domain("www.lire-manga.com")

	override val filterCapabilities: MangaListFilterCapabilities
        get() = MangaListFilterCapabilities(
            isSearchSupported = true,
            isMultipleTagsSupported = true,
        )

    private val stateKeys = mapOf(
        MangaState.ONGOING to "ongoing",
        MangaState.FINISHED to "completed",
        MangaState.PAUSED to "hiatus",
    )

    private val typeKeys = mapOf(
        ContentType.MANGA to "manga",
        ContentType.MANHWA to "manhwa",
        ContentType.MANHUA to "manhua",
        ContentType.COMICS to "comic",
    )

    override suspend fun getFilterOptions() = MangaListFilterOptions(
        availableTags = fetchAvailableTags(),
        availableStates = stateKeys.keys,
        availableContentTypes = typeKeys.keys,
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
        require(filter.states.size <= 1) {
            "LireScan supports one publication status at a time"
        }

        require(filter.types.size <= 1) {
            "LireScan supports one content type at a time"
        }

        require(filter.states.all { it in stateKeys }) {
            "Unsupported LireScan publication status"
        }

        require(filter.types.all { it in typeKeys }) {
            "Unsupported LireScan content type"
        }

        val query = filter.query

        require(query.isNullOrBlank() || !filter.hasNonSearchOptions()) {
            "LireScan does not support combined text search and filters"
        }

        if (page == 1 || searchQuery != query) {
            searchQuery = query
            searchLastPage = null
        }

        if (!query.isNullOrEmpty() &&
            searchLastPage?.let { page > it } == true
        ) {
            return emptyList()
        }

        val advanced = query.isNullOrEmpty() &&
            (filter.tags.isNotEmpty() ||
                filter.states.isNotEmpty() ||
                filter.types.isNotEmpty() ||
                order != SortOrder.UPDATED)

        val url = buildString {
            append("https://")
            append(domain)

            if (advanced) {
                append("/manga/?order=")

                append(
                    when (order) {
                        SortOrder.ALPHABETICAL -> "title"
                        SortOrder.ALPHABETICAL_DESC -> "titlereverse"
                        SortOrder.ADDED -> "latest"
                        SortOrder.POPULARITY -> "popular"
                        else -> "update"
                    }
                )

                append("&page=")
                append(page)

                filter.tags.forEach {
                    append("&genre%5B%5D=")
                    append(it.key.urlEncoded())
                }

                filter.states.singleOrNull()?.let {
                    stateKeys[it]?.let { value ->
                        append("&status=")
                        append(value)
                    }
                }

                filter.types.singleOrNull()?.let {
                    typeKeys[it]?.let { value ->
                        append("&type=")
                        append(value)
                    }
                }
            } else {
                append('/')

                if (page > 1) {
                    append("page/")
                    append(page)
                    append('/')
                }

                if (!query.isNullOrEmpty()) {
                    append("?s=")
                    append(query.urlEncoded())
                }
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
		val modernStatus = root.select(".imptdt")
            .firstOrNull {
                it.ownText().trim().equals("Status", true)
            }?.selectFirst("i")?.text()?.trim()

        val genreLinks = root.select(".mgen a[rel=tag]")

        val modernTags = if (genreLinks.isNotEmpty()) {
            val available = try {
                fetchAvailableTags()
            } catch (e: java.io.IOException) {
                emptySet()
            }

            genreLinks.mapNotNull { link ->
                val title = link.text().trim()

                available.singleOrNull {
                    it.title.equals(title, ignoreCase = true)
                }
            }.toSet()
        } else {
            emptySet()
        }

return manga.copy(
			altTitles = manga.altTitles + setOfNotNull(
				root.select("ul.pmovie__list li:contains(Nom Alternatif:)").text()
					.replace("Nom Alternatif:", "").nullIfEmpty(),
			),
			state = when (modernStatus?.lowercase(Locale.ROOT)) {
                "ongoing", "en cours" -> MangaState.ONGOING
                "completed", "finished", "fini" -> MangaState.FINISHED
                "hiatus", "en pause" -> MangaState.PAUSED
                else -> when (
                    root.select("ul.pmovie__list li:contains(Status:)").text()
                ) {
                    "Status: OnGoing", "Status: En cours" -> MangaState.ONGOING
                    "Status: Fini" -> MangaState.FINISHED
                    else -> manga.state
                }
            },
tags = modernTags.ifEmpty { manga.tags },
authors = manga.authors + setOfNotNull(author?.trim()?.takeIf { it.isNotBlank() }),
			description = extractModernDescription(root)
                ?: root.selectFirst("div.pmovie__text")?.html()
                ?: manga.description,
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
		// Older pages expose a `chapter1` array; the current MangaReader theme uses `ts_reader.run(...)`.
		val legacy = doc.selectFirst("script:containsData(chapter1)")
		val pages = if (legacy != null) {
			lireScanPages(legacy.data())
		} else {
			lireScanReaderPages(doc.selectFirstOrThrow("script:containsData(ts_reader.run)").data())
		}
		return pages.map { img ->
			MangaPage(
				id = generateUid(img),
				url = img,
				preview = null,
				source = source,
			)
		}
	}

	private fun extractModernDescription(
        root: org.jsoup.nodes.Document
    ): String? {
        val description = root.selectFirst(
            ".entry-content[itemprop=description]"
        )?.clone() ?: return null

        val faq = description.children().firstOrNull {
            it.tagName() in setOf("h2", "h3", "h4") &&
                it.text().trim().startsWith("FAQ", ignoreCase = true)
        }

        if (faq != null) {
            var current: org.jsoup.nodes.Element? = faq

            while (current != null) {
                val next = current.nextElementSibling()
                current.remove()
                current = next
            }
        }

        return description.html().trim()
            .takeIf { it.isNotBlank() }
    }

private val genreMutex = Mutex()
    private var cachedGenres: Set<MangaTag>? = null

    private suspend fun fetchAvailableTags(): Set<MangaTag> =
        genreMutex.withLock {
            cachedGenres ?: loadAvailableTags().also {
                cachedGenres = it
            }
        }

    private suspend fun loadAvailableTags(): Set<MangaTag> {
        val doc = webClient.httpGet(
            "https://$domain/manga/"
        ).parseHtml()

        val tags = doc.select(
            "form.filters input[name='genre[]']"
        ).mapNotNull { input ->
            val key = input.attr("value").trim()

            val title = input.parent()
                ?.selectFirst("label")
                ?.text()?.trim().orEmpty()

            if (key.isBlank() || title.isBlank()) {
                return@mapNotNull null
            }

            MangaTag(
                key = key,
                title = title,
                source = source,
            )
        }.toSet()

        if (tags.isEmpty()) {
            throw java.io.IOException(
                "LireScan: genre metadata unavailable"
            )
        }

        return tags
    }
}
