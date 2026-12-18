package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import okhttp3.Headers
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.PagedMangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.*
import java.util.*

@MangaSourceParser("MANGAKAWAII", "MangaKawaii Fr", "fr")
internal class MangaKawaii(context: MangaLoaderContext) :
	PagedMangaParser(context, MangaParserSource.MANGAKAWAII, 50) {

	override val configKeyDomain = ConfigKey.Domain("www.mangakawaii.fr")

	override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
		super.onCreateConfig(keys)
		keys.add(userAgentKey)
	}

	override val filterCapabilities: MangaListFilterCapabilities
        get() = MangaListFilterCapabilities(
            isSearchSupported = true,
            isMultipleTagsSupported = true,
            isTagsExclusionSupported = true,
            isSearchWithFiltersSupported = true,
            isYearSupported = true,
            isAuthorSearchSupported = true,
        )

override val availableSortOrders: Set<SortOrder> =
		EnumSet.of(
            SortOrder.UPDATED,
            SortOrder.ALPHABETICAL,
            SortOrder.POPULARITY,
            SortOrder.RATING,
            SortOrder.ADDED
        )

	private val stateKeys = mapOf(
        MangaState.ONGOING to "en-cours",
        MangaState.FINISHED to "termine",
        MangaState.PAUSED to "en-pause",
        MangaState.ABANDONED to "abandonne",
    )

    private val typeKeys = mapOf(
        ContentType.MANGA to "manga",
        ContentType.MANHWA to "manhwa",
        ContentType.MANHUA to "manhua",
        ContentType.COMICS to "comic",
        ContentType.ONE_SHOT to "one-shot",
        ContentType.DOUJINSHI to "doujinshi",
    )

    override suspend fun getFilterOptions() = MangaListFilterOptions(
        availableTags = fetchAvailableTags(),
        availableStates = stateKeys.keys,
        availableContentTypes = typeKeys.keys,
    )

override fun getRequestHeaders(): Headers = Headers.Builder()
		.add("Accept-Language", "fr")
		.build()

	override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
        val simpleSearch = !filter.query.isNullOrEmpty() &&
            !filter.hasNonSearchOptions()

        if (simpleSearch && page > 1) {
            return emptyList()
        }

        val url = buildString {
            append("https://")
            append(domain)

            if (simpleSearch) {
                append("/recherche?q=")
                append(filter.query.urlEncoded())
                append("&page=")
                append(page)
            } else {
                append("/mangas?sort=")

                when (order) {
                    SortOrder.ALPHABETICAL -> append("name&dir=asc")
                    SortOrder.POPULARITY -> append("views&dir=desc")
                    SortOrder.RATING -> append("score&dir=desc")
                    SortOrder.ADDED -> append("created_at&dir=desc")
                    else -> append("last_updated&dir=desc")
                }

                append("&page=")
                append(page)

                fun parameter(name: String, value: String) {
                    append("&")
                    append(name.urlEncoded())
                    append("=")
                    append(value.urlEncoded())
                }

                filter.query?.takeIf { it.isNotBlank() }?.let {
                    parameter("q", it)
                }

                filter.tags.forEach {
                    parameter("genres[]", it.key)
                }

                filter.tagsExclude.forEach {
                    parameter("exclude[]", it.key)
                }

                filter.states.forEach {
                    stateKeys[it]?.let { value ->
                        parameter("status[]", value)
                    }
                }

                filter.types.forEach {
                    typeKeys[it]?.let { value ->
                        parameter("types[]", value)
                    }
                }

                if (filter.year > 0) {
                    parameter("year", filter.year.toString())
                }

                filter.author?.takeIf { it.isNotBlank() }?.let {
                    parameter("author", it)
                }
            }
        }

val doc = webClient.httpGet(url).parseHtml()
		return doc.select("a.mk-card[href*=/manga/]").mapNotNull { div ->
                        val a = div
                        val href = a.attrAsRelativeUrl("href")
                        val image = div.selectFirst("img[alt]:not([alt=''])")
                                ?: return@mapNotNull null
                        val title = image.attr("alt").trim()
                        if (title.isBlank()) return@mapNotNull null
			Manga(
				id = generateUid(href),
				url = href,
				publicUrl = href.toAbsoluteUrl(div.host ?: domain),
				coverUrl = image.src(),
				title = title,
				altTitles = emptySet(),
				rating = RATING_UNKNOWN,
				tags = emptySet(),
				authors = emptySet(),
				state = null,
				source = source,
				contentRating = if (isNsfwSource) ContentRating.ADULT else null,
			)
		}.distinctBy { it.id }
	}


	override suspend fun getDetails(manga: Manga): Manga = coroutineScope {
		val doc = webClient.httpGet(manga.url.toAbsoluteUrl(domain)).parseHtml()
		val firstChapter = doc.selectFirst("tr[class*='volume-'] a")?.attr("href")
		val chaptersDeferred = async {
    val chapters = doc.select(".ch-row[data-number]").mapNotNull { row ->
        val a = row.selectFirst("a.ch-num[href]")
            ?: return@mapNotNull null

        val number = row.attr("data-number")
            .replace(',', '.')
            .toFloatOrNull()
            ?: return@mapNotNull null

        val url = a.attrAsRelativeUrl("href")

        MangaChapter(
            id = generateUid(url),
            title = row.selectFirst(".ch-title")
                ?.text()?.takeIf { it.isNotBlank() }
                ?: a.text(),
            number = number,
            volume = 0,
            url = url,
            scanlator = null,
            uploadDate = 0L,
            branch = null,
            source = source,
        )
    }.distinctBy { it.id }.sortedBy { it.number }

    chapters.ifEmpty { loadChapters(firstChapter) }
}
		val author = doc.select("a[href*=author]").textOrNull()
		manga.copy(
			description = doc.selectFirst("dd.text-justify.text-break")?.html(),
			altTitles = doc.select("span[itemprop*=alternativeHeadline]").mapNotNullToSet { it.textOrNull() },
			authors = setOfNotNull(author),
			state = when (doc.selectFirst("span.badge.bg-success.text-uppercase")?.text()) {
				"En Cours" -> MangaState.ONGOING
				"Terminé" -> MangaState.FINISHED
				else -> null
			},
			tags = doc.select("a[href*=category]").mapToSet { a ->
				MangaTag(
					key = a.attr("href").removeSuffix('/').substringAfterLast('/'),
					title = a.text().toTitleCase(),
					source = source,
				)
			},
			chapters = chaptersDeferred.await(),
		)
	}

	private suspend fun loadChapters(chapterUrl: String?): List<MangaChapter> {
		if (chapterUrl.isNullOrEmpty()) {
			return emptyList()
		}

		val doc = webClient.httpGet(chapterUrl.toAbsoluteUrl(domain)).parseHtml()
		return doc.select("#dropdownMenuOffset+ul li")
			.mapChapters(reversed = true) { i, li ->
				val a = li.selectFirstOrThrow("a")
				val url = a.attrAsRelativeUrl("href")
				MangaChapter(
					id = generateUid(url),
					title = a.text(),
					number = i + 1f,
					volume = 0,
					url = url,
					scanlator = null,
					uploadDate = 0,
					branch = null,
					source = source,
				)
			}
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val fullUrl = chapter.url.toAbsoluteUrl(domain)
		val doc = webClient.httpGet(fullUrl).parseHtml()
		val chapterSlug = Regex("""var chapter_slug = "([^"]*)";""").find(doc.toString())?.groupValues?.get(1)
		val mangaSlug = Regex("""var oeuvre_slug = "([^"]*)";""").find(doc.toString())?.groupValues?.get(1)
		val cdn = Regex("""var chapter_server = "([^"]*)";""").find(doc.toString())?.groupValues?.get(1)
		if (chapterSlug.isNullOrBlank() ||
            mangaSlug.isNullOrBlank() ||
            cdn.isNullOrBlank()
        ) {
            throw java.io.IOException(
                "MangaKawaii: reader metadata unavailable"
            )
        }

        val cdnDomain = cdn + domain.removePrefix("www")
		return Regex(""""page_image":"([^"]*)"""").findAll(doc.toString()).asIterable().map {
			val url =
				"https://" + cdnDomain + "/uploads/manga/" + mangaSlug + "/chapters_fr/" + chapterSlug + "/" + it.groupValues[1]
			MangaPage(
				id = generateUid(url),
				url = url,
				preview = null,
				source = source,
			)
		}
	}

	private suspend fun fetchAvailableTags(): Set<MangaTag> {
        val doc = webClient.httpGet(
            "https://$domain/mangas"
        ).parseHtml()

        for (script in doc.select("script:not([src])")) {
            val data = script.data().trim()

            if (!data.startsWith("{")) continue

            val json = runCatching {
                org.json.JSONObject(data)
            }.getOrNull() ?: continue

            val genres = json.optJSONArray("genres") ?: continue
            val tags = linkedSetOf<MangaTag>()

            for (i in 0 until genres.length()) {
                val item = genres.optJSONObject(i) ?: continue
                val key = item.optString("slug")
                val title = item.optString("name")

                if (key.isNotBlank() && title.isNotBlank()) {
                    tags.add(
                        MangaTag(
                            key = key,
                            title = title,
                            source = source,
                        )
                    )
                }
            }

            if (tags.isNotEmpty()) return tags
        }

        throw java.io.IOException(
            "MangaKawaii: genre metadata unavailable"
        )
    }
}
