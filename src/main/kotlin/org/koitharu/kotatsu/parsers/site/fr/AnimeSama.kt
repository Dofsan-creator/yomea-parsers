package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.PagedMangaParser
import org.koitharu.kotatsu.parsers.model.ContentRating
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.MangaListFilterCapabilities
import org.koitharu.kotatsu.parsers.model.MangaListFilterOptions
import org.koitharu.kotatsu.parsers.model.MangaPage
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.model.MangaTag
import org.koitharu.kotatsu.parsers.model.RATING_UNKNOWN
import org.koitharu.kotatsu.parsers.model.SortOrder
import org.koitharu.kotatsu.parsers.util.generateUid
import org.koitharu.kotatsu.parsers.util.parseHtml
import org.koitharu.kotatsu.parsers.util.parseJson

import org.koitharu.kotatsu.parsers.util.toRelativeUrl
import org.koitharu.kotatsu.parsers.util.urlDecode
import org.koitharu.kotatsu.parsers.util.urlEncoded
import org.koitharu.kotatsu.parsers.model.MangaState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.EnumSet

@MangaSourceParser("ANIMESAMA", "AnimeSama", "fr")
internal class AnimeSama(context: MangaLoaderContext) :
	PagedMangaParser(context, source = MangaParserSource.ANIMESAMA, 48) {

	override val configKeyDomain = ConfigKey.Domain("anime-sama.tv")
	private val baseUrl = "https://$domain"
	private val cdnUrl = "$baseUrl/s2/scans/"

	override fun getRequestHeaders() = Headers.Builder()
		.add("Referer", baseUrl)
		.build()

	override val availableSortOrders: Set<SortOrder> = EnumSet.of(
        SortOrder.ADDED,
        SortOrder.ALPHABETICAL,
        SortOrder.RELEVANCE,
        SortOrder.NEWEST,
        SortOrder.NEWEST_ASC,
        SortOrder.RATING,
    )

    override val filterCapabilities = MangaListFilterCapabilities(
        isSearchSupported = true,
        isSearchWithFiltersSupported = true,
        isMultipleTagsSupported = true,
        isTagsExclusionSupported = true,
    )

    private val stateKeys = mapOf(
        MangaState.ONGOING to "En cours",
        MangaState.FINISHED to "Termin\u00e9",
    )

    private val listMutex = Mutex()

    private val lastPages =
        LinkedHashMap<String, Int>()

    override suspend fun getFilterOptions(): MangaListFilterOptions {
        val doc = webClient.httpGet("$baseUrl/catalogue/").parseHtml()

        val genres = doc.select("input[name=\"genre[]\"]")
            .mapNotNull { input ->
                val value = input.attr("value").trim()
                if (value.isBlank()) {
                    return@mapNotNull null
                }

                MangaTag(
                    key = value,
                    title = value,
                    source = source,
                )
            }
            .toSet()

        return MangaListFilterOptions(
            availableTags = genres,
            availableStates = stateKeys.keys,
        )
    }

    override suspend fun getListPage(
        page: Int,
        order: SortOrder,
        filter: MangaListFilter,
    ): List<Manga> = listMutex.withLock {
        val key = buildListUrl(1, order, filter).toString()

        if (page == 1) {
            lastPages.remove(key)
        }

        val lastPage = lastPages[key]

        if (lastPage != null && page > lastPage) {
            return@withLock emptyList()
        }

        val url = buildListUrl(page, order, filter)
        val doc = webClient.httpGet(url).parseHtml()
        val result = parseCataloguePage(doc)
            .distinctBy { it.id }

        val hasNext = doc.select("a[href*=page=]")
            .any { link ->
                val target = link.absUrl("href")

                runCatching {
                    target.toHttpUrl()
                        .queryParameter("page")
                        ?.toIntOrNull() == page + 1
                }.getOrDefault(false)
            }

        if (!hasNext || result.isEmpty()) {
            lastPages[key] = page
        }

        while (lastPages.size > 32) {
            lastPages.remove(lastPages.keys.first())
        }

        result
    }

    private fun buildListUrl(
        page: Int,
        order: SortOrder,
        filter: MangaListFilter,
    ): HttpUrl {
        val simpleSearch = !filter.query.isNullOrBlank() &&
            !filter.hasNonSearchOptions()

        if (simpleSearch) {
            return "$baseUrl/catalogue/".toHttpUrl()
                .newBuilder()
                .addQueryParameter("type[]", "Scans")
                .addQueryParameter("search", filter.query)
                .apply {
                    if (page > 1) {
                        addQueryParameter("page", page.toString())
                    }
                }
                .build()
        }

        val sort = when (order) {
            SortOrder.ALPHABETICAL -> "titre"
            SortOrder.RELEVANCE -> "pertinence"
            SortOrder.NEWEST -> "recent"
            SortOrder.NEWEST_ASC -> "ancien"
            SortOrder.RATING -> "note"
            else -> "ajout"
        }

        return "$baseUrl/catalogue/".toHttpUrl().newBuilder()
            .addQueryParameter("type[]", "Scans")
            .addQueryParameter("type[]", "Webtoon")
            .addQueryParameter("tri", sort)
            .apply {
                filter.query?.takeIf { it.isNotBlank() }?.let {
                    addQueryParameter("search", it)
                }

                filter.tags.sortedBy { it.key }.forEach {
                    addQueryParameter("genre[]", it.key)
                }

                filter.tagsExclude.sortedBy { it.key }.forEach {
                    addQueryParameter("genre_ex[]", it.key)
                }

                filter.states.sortedBy { it.name }.forEach {
                    stateKeys[it]?.let { value ->
                        addQueryParameter("current[]", value)
                    }
                }

                addQueryParameter("page", page.toString())
            }
            .build()
    }

private fun parseCataloguePage(doc: Document): List<Manga> {
		return doc.select("a.as-carte-lien:has(.as-badge-scan), a.as-carte-lien:has(.as-badge-webtoon)").mapNotNull { element ->
			val a = element
			val title = element.selectFirst("h3.as-carte-titre")?.text() ?: return@mapNotNull null
			val cover = element.selectFirst(".as-carte-image img")?.attr("src") ?: return@mapNotNull null
			val href = a.attr("href").removeSuffix("/")

			createManga(
				href = href,
				title = title,
				cover = cover
			)
		}
	}

	private fun parseHomePageScans(doc: Document): List<Manga> {
		val mangaList = mutableListOf<Manga>()
		val seenUrls = mutableSetOf<String>()

		doc.select("#containerAjoutsScans > div").forEach { element ->
			parseHomePageManga(element)?.let { manga ->
				if (seenUrls.add(manga.url)) {
					mangaList.add(manga)
				}
			}
		}

		val selectors = listOf("#containerSorties", "#containerClassiques", "#containerPepites")
		doc.select(selectors.joinToString(", ") { "$it > div" }).forEach { element ->
			parseHorizontalManga(element)?.let { manga ->
				if (manga.url.contains("/scan") && seenUrls.add(manga.url)) {
					mangaList.add(manga)
				}
			}
		}

		return mangaList
	}

	private fun parseHorizontalManga(element: Element): Manga? {
		val a = element.selectFirst("a") ?: return null
		val title = element.selectFirst("h1")?.text() ?: return null
		val cover = element.selectFirst("img")?.attr("src") ?: return null

		val href = a.attr("href")
		val types = element.select("p").getOrNull(2)?.text().orEmpty()
		if (!types.contains("Scans")) return null

		return createManga(href, title, cover)
	}

	private fun parseHomePageManga(element: Element): Manga? {
		val a = element.selectFirst("a") ?: return null
		val title = element.selectFirst("h1")?.text() ?: return null
		val cover = element.selectFirst("img")?.attr("src") ?: return null
		val href = a.attr("href").removeSuffix("/scan/vf/")

		return createManga(href, title, cover)
	}

	private fun createManga(href: String, title: String, cover: String) = Manga(
		id = generateUid(href),
		title = normalizeTitle(title),
		altTitles = emptySet(),
		url = href.toRelativeUrl(domain),
		publicUrl = href,
		rating = RATING_UNKNOWN,
		contentRating = ContentRating.SAFE,
		coverUrl = cover,
		largeCoverUrl = null,
		tags = emptySet(),
		state = null,
		authors = emptySet(),
		description = null,
		chapters = null,
		source = source,
	)

	override suspend fun getDetails(manga: Manga): Manga {
		val doc = webClient.httpGet(manga.publicUrl.toHttpUrl()).parseHtml()

		val description = doc.selectFirst("meta[name=description]")
    ?.attr("content")?.takeIf { it.isNotBlank() }
    ?: doc.selectFirst("#sousBlocMiddle > div h2:contains(Synopsis)+p")?.text()
		val genreText = doc.select("#sousBlocMiddle > div h2:contains(Genres)+a").text()
		val title = doc.selectFirst("#titreOeuvre")?.text() ?: manga.title
		val cover = doc.selectFirst("meta[itemprop=image]")
    ?.attr("content")?.takeIf { it.isNotBlank() }
    ?: doc.selectFirst("#coverOeuvre")?.attr("src")

val alternativeTitles = doc.selectFirst("#titreAlter")
    ?.text()
    .orEmpty()
    .split(",")
    .map { it.trim() }
    .filter { it.isNotBlank() && it != title }
    .toSet()

		val genres = genreText.split("-", ",")
			.mapNotNull { genre ->
				genre.trim().takeIf { it.isNotEmpty() }?.let {
					MangaTag(key = it, title = it, source = source)
				}
			}
			.toSet()

		val chapters = parseChapters(manga.url, doc)
		return manga.copy(
			title = normalizeTitle(title),
			description = description ?: manga.description,
altTitles = manga.altTitles + alternativeTitles,
			tags = genres,
			chapters = chapters,
			coverUrl = cover ?: manga.coverUrl,
		)
	}

    private data class ScanEdition(
        val name: String,
        val path: String,
    )

    private fun extractEditions(doc: Document): List<ScanEdition> {
        val pattern = Regex(
            """panneauScan\s*\(\s*"([^"]+)"\s*,\s*"(scan(?:_[a-zA-Z0-9_-]+)?/vf/?)"\s*\)"""
        )

        return doc.select("script")
            .flatMap { script ->
                pattern.findAll(script.data()).map { match ->
                    ScanEdition(
                        name = match.groupValues[1],
                        path = match.groupValues[2].trimEnd('/'),
                    )
                }.toList()
            }
            .filterNot { it.name.equals("nom", ignoreCase = true) }
            .distinctBy { it.path }
    }

    private suspend fun parseChapters(
        mangaUrl: String,
        doc: Document,
    ): List<MangaChapter> {
        val editions = extractEditions(doc).ifEmpty {
            listOf(ScanEdition("Scans", "scan/vf"))
        }

        val chapters = mutableListOf<MangaChapter>()

        for (edition in editions) {
            val readerUrl =
                "$baseUrl${mangaUrl.trimEnd('/')}/${edition.path}/"

            val reader = webClient.httpGet(readerUrl).parseHtml()

            val readerTitle = reader.selectFirst("#titreOeuvre")
                ?.html()
                ?.takeIf { it.isNotBlank() }
                ?: continue

            chapters.addAll(
                parseChaptersFromJsonApi(
                    mangaUrl,
                    readerTitle,
                    edition.name.takeIf { editions.size > 1 },
                )
            )
        }

        return chapters.distinctBy { it.id }
    }

    private suspend fun parseChaptersFromJsonApi(
        mangaUrl: String,
        mangaTitle: String,
        edition: String?,
    ): List<MangaChapter> {
        val chapterInfoUrl =
            "$baseUrl/s2/scans/get_nb_chap_et_img.php"
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("oeuvre", mangaTitle)
                .build()

        val chapterInfo =
            webClient.httpGet(chapterInfoUrl).parseJson()

        if (chapterInfo.has("error")) {
            return emptyList()
        }

        return chapterInfo.keys().asSequence()
            .mapNotNull { it.toIntOrNull() }
            .filter { chapterInfo.optInt(it.toString()) > 0 }
            .sorted()
            .map { chapterNumber ->
                val dataUrl =
                    "$mangaUrl#${mangaTitle.urlEncoded()}#$chapterNumber"

                MangaChapter(
                    id = generateUid(dataUrl),
                    title = "Chapitre $chapterNumber",
                    number = chapterNumber.toFloat(),
                    volume = 0,
                    url = dataUrl,
                    scanlator = null,
                    uploadDate = 0,
                    branch = edition,
                    source = source,
                )
            }
            .toList()
    }

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val encodedTitle = extractEncodedTitle(chapter.url) ?: return emptyList()
		val chapterInfoUrl = "$baseUrl/s2/scans/get_nb_chap_et_img.php?oeuvre=$encodedTitle"
		val decodedTitle = encodedTitle.urlDecode()

		return try {
			val chapterInfo = webClient.httpGet(chapterInfoUrl).parseJson()
			val chapterKey = chapter.number.toInt().toString()
			val pageCount = chapterInfo.optInt(chapterKey)

			if (pageCount == 0) return emptyList()

			(1..pageCount).map { pageIndex ->
				MangaPage(
					id = generateUid("${chapter.id}_$pageIndex"),
					url = "$cdnUrl$decodedTitle/$chapterKey/$pageIndex.jpg",
					preview = null,
					source = source,
				)
			}
		} catch (_: Exception) {
			emptyList()
		}
	}

	private fun normalizeTitle(title: String) = title.replace("’", "'")

	private fun extractEncodedTitle(url: String): String? {
		return if ('#' in url) {
			url.split('#').getOrNull(1)
		} else {
			"$baseUrl$url".toHttpUrl().queryParameter("title")
		}
	}
}
