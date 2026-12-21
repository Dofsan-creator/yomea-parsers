package org.koitharu.kotatsu.parsers.site.mangareader.fr

import org.jsoup.nodes.Document

import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mangareader.MangaReaderParser
import org.koitharu.kotatsu.parsers.util.*
import java.text.SimpleDateFormat

@MangaSourceParser("REVOLUTIONSCANTRAD", "MangAnimEDen", "fr")
internal class RevolutionScantrad(context: MangaLoaderContext) :
	MangaReaderParser(
		context,
		MangaParserSource.REVOLUTIONSCANTRAD,
		"www.manganimeden.net",
		pageSize = 100,
		searchPageSize = 10,
	) {
	override val listUrl = "/catalogue/"
	override val datePattern = "yyyy"

	override val availableSortOrders: Set<SortOrder>
        get() = setOf(
            SortOrder.ALPHABETICAL,
            SortOrder.ALPHABETICAL_DESC,
            SortOrder.RATING,
            SortOrder.RATING_ASC,
        )

    override val filterCapabilities =
        MangaListFilterCapabilities(
            isSearchSupported = true,
            isSearchWithFiltersSupported = true,
            isMultipleTagsSupported = true,
            isTagsExclusionSupported = true,
        )

    override suspend fun getFilterOptions(): MangaListFilterOptions {

        val catalogue = parseMangaList(
            webClient.httpGet(
                "https://$domain$listUrl"
            ).parseHtml()
        )

        return MangaListFilterOptions(
            availableTags = catalogue
                .flatMap { it.tags }
                .distinctBy { it.key }
                .sortedBy { it.title.lowercase() }
                .toSet(),

            availableStates = catalogue
                .mapNotNull { it.state }
                .toSet(),
        )
    }

    override suspend fun getListPage(
        page: Int,
        order: SortOrder,
        filter: MangaListFilter,
    ): List<Manga> {

        if (page > 1) {
            return emptyList()
        }

        require(
            filter.copy(
                query = null,
                tags = emptySet(),
                tagsExclude = emptySet(),
                states = emptySet(),
            ).isEmpty()
        ) {
            "Unsupported catalogue filters"
        }

        val url = buildString {
            append("https://")
            append(domain)
            append(listUrl)

            filter.query
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    append("?q=")
                    append(it.urlEncoded())
                }
        }

        val included = filter.tags.map {
            it.key.lowercase()
        }.toSet()

        val excluded = filter.tagsExclude.map {
            it.key.lowercase()
        }.toSet()

        val items = parseMangaList(
            webClient.httpGet(url).parseHtml()
        ).filter { manga ->

            val keys = manga.tags.map {
                it.key.lowercase()
            }.toSet()

            keys.containsAll(included) &&
                keys.none { it in excluded } &&
                (
                    filter.states.isEmpty() ||
                    manga.state in filter.states
                )
        }

        return when (order) {

            SortOrder.ALPHABETICAL_DESC ->
                items.sortedByDescending {
                    it.title.lowercase()
                }

            SortOrder.RATING ->
                items.sortedWith(
                    compareBy<Manga> {
                        it.rating == RATING_UNKNOWN
                    }.thenByDescending {
                        it.rating
                    }.thenBy {
                        it.title.lowercase()
                    }
                )

            SortOrder.RATING_ASC ->
                items.sortedWith(
                    compareBy<Manga> {
                        it.rating == RATING_UNKNOWN
                    }.thenBy {
                        it.rating
                    }.thenBy {
                        it.title.lowercase()
                    }
                )

            else ->
                items.sortedBy {
                    it.title.lowercase()
                }
        }
    }

// The current reader lists every page as `img.reader-page` (URL in data-src); keep the old layout too.
override val selectPage =
        "img.manga-page.reader-page, div#readerarea img.chapter-image"

    override fun parseMangaList(
        docs: Document,
    ): List<Manga> {
        return docs.select("a.manga-card[href]")
            .mapNotNull { card ->

                val path = card.attrAsRelativeUrl("href")

                val title = card.selectFirst(".manga-title")
                    ?.text()
                    ?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null

                val rating = card.selectFirst(".badge-rating")
                    ?.text()
                    ?.replace("\u2605", "")
                    ?.trim()
                    ?.replace(',', '.')
                    ?.toFloatOrNull()
                    ?.takeIf { it in 0f..5f }
                    ?.div(5f)
                    ?: RATING_UNKNOWN

                val state = when (
                    card.selectFirst(".badge-status")
                        ?.text()?.lowercase()
                ) {
                    "en cours" -> MangaState.ONGOING
                    "termin\u00e9" -> MangaState.FINISHED
                    "en pause" -> MangaState.PAUSED
                    "abandonn\u00e9" -> MangaState.ABANDONED
                    else -> null
                }

                val tags = card.selectFirst(".manga-meta")
                    ?.text()
                    .orEmpty()
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .map {
                        MangaTag(
                            title = it,
                            key = it.lowercase(),
                            source = source,
                        )
                    }
                    .toSet()

                Manga(
                    id = generateUid("/" + path),
                    url = path,
                    title = title.replace('_', ' ').trim(),
                    altTitles = emptySet(),
                    publicUrl = card.attrAsAbsoluteUrl("href"),
                    rating = rating,
                    contentRating = null,
                    coverUrl = card.selectFirst("img.manga-image")
                        ?.absUrl("src")
                        ?.takeIf { it.isNotBlank() },
                    tags = tags,
                    state = state,
                    authors = emptySet(),
                    source = source,
                )
            }
            .distinctBy { it.id }
    }

override suspend fun getDetails(manga: Manga): Manga {

        val seriesPath = if (manga.url.startsWith("//")) {
            "/" + manga.url.trimStart('/')
        } else {
            manga.url
        }

        val docs = webClient.httpGet(
            seriesPath.toAbsoluteUrl(domain)
        ).parseHtml()

        val dateFormat = SimpleDateFormat(
            "dd MMM yyyy",
            java.util.Locale.ENGLISH
        ).apply {
            isLenient = false
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }

        val chapters = docs.select(
            "#chapters a.chapter-item[href]"
        ).mapNotNull { element ->

            val url = element.attrAsRelativeUrl("href")

            val number = url.trimEnd('/')
                .substringAfterLast('/')
                .replace(',', '.')
                .toFloatOrNull()
                ?.takeIf { it.isFinite() && it >= 0f }
                ?: return@mapNotNull null

            MangaChapter(
                id = generateUid(url),
                title = if (number % 1f == 0f) {
                    "Chapitre ${number.toInt()}"
                } else {
                    "Chapitre $number"
                },
                url = url,
                number = number,
                volume = 0,
                scanlator = null,
                uploadDate = dateFormat.parseSafe(
                    element.selectFirst(".chapter-date")?.text()
                ),
                branch = null,
                source = source,
            )
        }.distinctBy { it.id }
            .sortedBy { it.number }

        val title = docs.selectFirst(".detail-title")
            ?.text()
            ?.takeIf { it.isNotBlank() }
            ?: manga.title

        val description = docs.selectFirst(
            "#info .info-content-box"
        )?.text()?.takeIf {
            it.isNotBlank() &&
            !it.equals(
                "Aucune information pour le moment",
                ignoreCase = true
            )
        }

        val tags = docs.select(
            ".detail-genres .genre-tag"
        ).mapNotNull { element ->

            val name = element.text().trim()

            if (name.isBlank()) {
                null
            } else {
                MangaTag(
                    title = name,
                    key = name.lowercase(),
                    source = source,
                )
            }
        }.toSet()

        val author = docs.selectFirst(
            ".detail-stats .stat-item"
        )?.text()?.trim()?.takeIf {
            it.isNotBlank() &&
            !it.equals(
                "Auteur inconnu",
                ignoreCase = true
            )
        }

        val state = when (
            docs.selectFirst(
                ".badge-status-pill:not(.badge-type)"
            )?.text()?.trim()?.lowercase()
        ) {
            "en cours" -> MangaState.ONGOING
            "termin\u00e9" -> MangaState.FINISHED
            "en pause" -> MangaState.PAUSED
            "abandonn\u00e9" -> MangaState.ABANDONED
            else -> manga.state
        }

        val rating = docs.selectFirst(
            "#average-rating-display"
        )?.text()
            ?.trim()
            ?.replace(',', '.')
            ?.toFloatOrNull()
            ?.takeIf { it in 0f..5f }
            ?.div(5f)
            ?: manga.rating

        val cover = docs.selectFirst(
            "img.detail-image"
        )?.absUrl("src")?.takeIf {
            it.isNotBlank()
        } ?: manga.coverUrl

        return manga.copy(
            title = title.replace('_', ' ').trim(),
            description = description ?: manga.description,
            coverUrl = cover,
            tags = tags.ifEmpty { manga.tags },
            authors = author?.let {
                manga.authors + it
            } ?: manga.authors,
            state = state,
            rating = rating,
            chapters = chapters,
        )
    }
}