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
        "m.scan-manga.com",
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
        val href = entry.url.toRelativeUrl("www.scan-manga.com")

        return Manga(
            id = generateUid(href),
            title = entry.title,
            altTitles = emptySet(),
            url = href,
            publicUrl = entry.url.replace("https://www.scan-manga.com/", "https://m.scan-manga.com/"),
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
        val mobileUrl = manga.publicUrl.replace("https://www.scan-manga.com/", "https://m.scan-manga.com/")
        val initial = webClient.httpGet(mobileUrl).parseHtml()
        val doc = if (
            initial.selectFirst(
                ".contenu_fiche_technique, #carouselTOPContainer"
            ) != null &&
            ScanMangaChapters().parse(initial).isNotEmpty()
        ) {
            initial
        } else {
            loadDynamicDetails(initial)
        }

        check(
            doc.selectFirst(".contenu_fiche_technique, #carouselTOPContainer") != null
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

    private suspend fun loadDynamicDetails(
        document: org.jsoup.nodes.Document
    ): org.jsoup.nodes.Document {
        val uri = java.net.URI(document.location())

        val validPath = Regex(
            "^/[0-9]+(?:-[0-9]+)?/[^/]+\\.html$"
        )

        if (
            uri.scheme != "https" ||
            uri.host !in setOf(
                "www.scan-manga.com",
                "m.scan-manga.com"
            ) ||
            uri.userInfo != null ||
            (uri.port != -1 && uri.port != 443) ||
            !validPath.matches(uri.path.orEmpty())
        ) {
            return document
        }

        val title = document.title().lowercase(Locale.ROOT)

        if (
            !title.contains("scan-manga") ||
            title.contains("attention required") ||
            title.contains("just a moment") ||
            title.contains("access denied") ||
            document.text().contains(
                "sorry, you have been blocked",
                ignoreCase = true
            ) ||
            document.selectFirst(
                "#challenge-form, [data-translate=blocked_why_headline]"
            ) != null
        ) {
            return document
        }

        val expectedPath = org.json.JSONObject.quote(uri.path)

        val script = """
            (() => {
                const title = document.title.toLowerCase();
                const body = document.body
                    ? document.body.innerText.toLowerCase()
                    : "";

                if (
                    title.includes("attention required") ||
                    title.includes("just a moment") ||
                    title.includes("access denied") ||
                    body.includes("sorry, you have been blocked") ||
                    document.querySelector(
                        "#challenge-form, [data-translate=blocked_why_headline]"
                    )
                ) {
                    return "SCANMANGA_ACCESS_RESTRICTED";
                }

                if (
                    location.protocol !== "https:" ||
                    !["www.scan-manga.com", "m.scan-manga.com"]
                        .includes(location.hostname) ||
                    location.pathname !== $expectedPath
                ) {
                    return "SCANMANGA_INVALID_LOCATION";
                }

                const details = document.querySelector(
                    ".contenu_fiche_technique, #carouselTOPContainer"
                );

                if (!details) return null;

                return document.documentElement.outerHTML;
            })();
        """.trimIndent()

        val raw = readerContext.evaluateJs(
            document.location(),
            script,
            25000L
        )?.trim() ?: return document

        if (raw in setOf("", "null", "undefined", "{}")) {
            return document
        }

        val html = if (
            raw.startsWith("\"") && raw.endsWith("\"")
        ) {
            org.json.JSONArray("[$raw]").getString(0)
        } else {
            raw
        }

        check(html != "SCANMANGA_ACCESS_RESTRICTED") {
            "ScanManga: access restricted by website"
        }

        check(html != "SCANMANGA_INVALID_LOCATION") {
            "ScanManga: invalid details location"
        }

        return org.jsoup.Jsoup.parse(
            html,
            document.location()
        )
    }

    private suspend fun loadDynamicCatalogue(
        document: org.jsoup.nodes.Document
    ): org.jsoup.nodes.Document {

        val uri = java.net.URI(document.location())

        if (
            uri.scheme != "https" ||
            uri.host !in setOf(
                "www.scan-manga.com",
                "m.scan-manga.com"
            ) ||
            uri.userInfo != null ||
            (uri.port != -1 && uri.port != 443) ||
            uri.path != "/scanlation/liste_series.html"
        ) {
            return document
        }

        val title = document.title().lowercase(Locale.ROOT)

        if (
            title.contains("attention required") ||
            title.contains("just a moment") ||
            title.contains("access denied") ||
            document.text().contains(
                "sorry, you have been blocked",
                ignoreCase = true
            ) ||
            document.selectFirst(
                "#challenge-form, [data-translate=blocked_why_headline]"
            ) != null
        ) {
            return document
        }

        // Only render a recognized, normally accessible catalogue.
        if (!title.contains("scantrad") ||
            !title.contains("scan-manga")) {
            return document
        }

        val script = """
            (() => {
                const title = document.title.toLowerCase();
                const body = document.body
                    ? document.body.innerText.toLowerCase()
                    : "";

                if (
                    title.includes("attention required") ||
                    title.includes("just a moment") ||
                    title.includes("access denied") ||
                    body.includes("sorry, you have been blocked") ||
                    document.querySelector("#challenge-form")
                ) {
                    return "SCANMANGA_ACCESS_RESTRICTED";
                }

                if (
                    location.protocol !== "https:" ||
                    !["www.scan-manga.com", "m.scan-manga.com"]
                        .includes(location.hostname) ||
                    location.pathname !== "/scanlation/liste_series.html"
                ) {
                    return "SCANMANGA_INVALID_LOCATION";
                }

                const links = document.querySelectorAll(
                    ".listing a[href], div.texte_lettre a.texte_manga[href]"
                );

                const valid = Array.from(links).filter(a =>
                    a.protocol === "https:" &&
                    ["www.scan-manga.com", "m.scan-manga.com"]
                        .includes(a.hostname) &&
                    (!a.port || a.port === "443") &&
                    /^\/[0-9]+(?:-[0-9]+)?\/[^/]+\.html$/.test(a.pathname)
                );

                if (document.readyState !== "complete" ||
                    valid.length === 0) {
                    delete window.__yomeaScanMangaCatalogue;
                    return null;
                }

                const now = Date.now();
                const signature = valid.length + ":" +
                    valid[0].pathname + ":" +
                    valid[valid.length - 1].pathname;

                const previous = window.__yomeaScanMangaCatalogue;

                if (!previous || previous.signature !== signature) {
                    window.__yomeaScanMangaCatalogue = {
                        signature: signature,
                        since: now
                    };
                    return null;
                }

                if (now - previous.since < 4000) return null;

                delete window.__yomeaScanMangaCatalogue;

                return document.documentElement.outerHTML;
            })();
        """.trimIndent()

        val url = document.location()

        val raw = readerContext.evaluateJs(
            url,
            script,
            25000L
        )?.trim() ?: return document

        if (raw in setOf("", "null", "undefined", "{}")) {
            return document
        }

        val html = if (
            raw.startsWith("\"") && raw.endsWith("\"")
        ) {
            org.json.JSONArray("[$raw]").getString(0)
        } else {
            raw
        }

        check(html != "SCANMANGA_ACCESS_RESTRICTED") {
            "ScanManga: access restricted by website"
        }

        check(html != "SCANMANGA_INVALID_LOCATION") {
            "ScanManga: invalid WebView location"
        }

        val rendered = org.jsoup.Jsoup.parse(html, url)

        check(engine.parseDocument(rendered).isNotEmpty()) {
            "ScanManga: rendered catalogue is empty"
        }

        return rendered
    }

    override suspend fun getListPage(
        page: Int,
        order: SortOrder,
        filter: MangaListFilter,
    ): List<Manga> {
        require(page >= 1)

        val entries = engine.catalogue {
            val document = webClient.httpGet(
                "https://$domain/scanlation/liste_series.html"
            ).parseHtml()

            if (engine.parseDocument(document).isNotEmpty()) {
                document
            } else {
                loadDynamicCatalogue(document)
            }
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
            uri.host in setOf("www.scan-manga.com", "m.scan-manga.com") &&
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