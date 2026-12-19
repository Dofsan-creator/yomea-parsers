package org.koitharu.kotatsu.parsers.site.mmrcms.fr

import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.mmrcms.MmrcmsParser
import org.koitharu.kotatsu.parsers.util.*
import java.util.EnumSet
import java.util.Locale

@MangaSourceParser("SCANMANGA", "ScanManga", "fr")
internal class ScanManga(context: MangaLoaderContext) :
    MmrcmsParser(
        context,
        MangaParserSource.SCANMANGA,
        "www.scan-manga.com",
        pageSize = 30,
    ) {

    private val engine = ScanMangaCatalogue()

    private val readerContext = context

    override val imgUpdated = ".jpg"
    override val sourceLocale: Locale = Locale.FRENCH

    override val availableSortOrders: Set<SortOrder> =
        EnumSet.of(
            SortOrder.ALPHABETICAL,
            SortOrder.ALPHABETICAL_DESC,
        )

    override val filterCapabilities: MangaListFilterCapabilities
        get() = MangaListFilterCapabilities(
            isSearchSupported = true,
            isSearchWithFiltersSupported = true,
        )

    private fun demographicTags(): Set<MangaTag> =
        setOf("Shonen", "Seinen", "Shojo", "Josei")
            .map {
                MangaTag(
                    key = it,
                    title = it,
                    source = source,
                )
            }.toSet()

    override suspend fun getFilterOptions() =
        MangaListFilterOptions(
            availableTags = demographicTags(),
            availableStates = setOf(
                MangaState.ONGOING,
                MangaState.FINISHED,
                MangaState.PAUSED,
            ),
        )

    private fun publicationState(status: String): MangaState? =
        when (status) {
            "En cours" -> MangaState.ONGOING
            "Termin\u00E9", "One Shot" -> MangaState.FINISHED
            "En pause" -> MangaState.PAUSED
            else -> null
        }

    private fun toManga(entry: ScanMangaCatalogue.Entry): Manga {
        val href = entry.url.toRelativeUrl(domain)

        return Manga(
            id = generateUid(href),
            title = entry.title,
            altTitles = emptySet(),
            url = href,
            publicUrl = entry.url,
            rating = RATING_UNKNOWN,
            contentRating = null,
            coverUrl = null,
            tags = demographicTags().filter {
                it.key == entry.genre
            }.toSet(),
            state = publicationState(entry.status),
            authors = emptySet(),
            source = source,
        )
    }

    override suspend fun getDetails(manga: Manga): Manga {
        val doc = webClient.httpGet(manga.publicUrl).parseHtml()

        check(
            doc.selectFirst(".contenu_fiche_technique") != null
        ) {
            "ScanManga: invalid manga details page"
        }

        val details = ScanMangaMetadata().parse(doc)

        val chapters = ScanMangaChapters().parse(doc).map {
            MangaChapter(
                id = generateUid(it.url),
                title = it.title,
                number = it.number,
                volume = 0,
                url = it.url,
                scanlator = null,
                uploadDate = 0L,
                branch = null,
                source = source,
            )
        }

        val extraTags = details.genres.map {
            MangaTag(
                key = it,
                title = it,
                source = source,
            )
        }

        return manga.copy(
            coverUrl = details.cover ?: manga.coverUrl,
            largeCoverUrl = details.cover ?: manga.largeCoverUrl,
            description = details.description ?: manga.description,
            authors = details.authors.ifEmpty { manga.authors },
            tags = manga.tags + extraTags,
            state = details.status?.let {
                publicationState(it)
            } ?: manga.state,
            rating = details.rating ?: manga.rating,
            chapters = chapters,
        )
    }

    override suspend fun getListPage(
        page: Int,
        order: SortOrder,
        filter: MangaListFilter,
    ): List<Manga> {
        require(page >= 1)

        val entries = engine.catalogue {
            webClient.httpGet(
                "https://$domain/scanlation/liste_series.html"
            ).parseHtml()
        }

        val filtered = engine.filterEntries(
            entries = entries,
            query = filter.query.orEmpty(),
            include = filter.tags.map { it.key }.toSet(),
            exclude = filter.tagsExclude.map { it.key }.toSet(),
            descending = order == SortOrder.ALPHABETICAL_DESC,
        ).filter {
            filter.states.isEmpty() ||
                publicationState(it.status) in filter.states
        }

        val offset = (page.toLong() - 1L) * pageSize

        if (offset >= filtered.size) {
            return emptyList()
        }

        return filtered
            .drop(offset.toInt())
            .take(pageSize)
            .map(::toManga)
    }

    override suspend fun getPages(
        chapter: MangaChapter
    ): List<MangaPage> {

        require(chapter.source == source) {
            "ScanManga: invalid chapter source"
        }

        val fullUrl = chapter.url.toAbsoluteUrl(domain)
        val uri = java.net.URI(fullUrl)

        require(
            uri.scheme == "https" &&
            uri.host.equals(domain, ignoreCase = true) &&
            uri.userInfo == null &&
            (uri.port == -1 || uri.port == 443) &&
            uri.path.orEmpty().startsWith("/lecture-en-ligne/")
        ) {
            "ScanManga: invalid reader URL"
        }

        readerContext.requestBrowserAction(
            this,
            fullUrl
        )
    }
}