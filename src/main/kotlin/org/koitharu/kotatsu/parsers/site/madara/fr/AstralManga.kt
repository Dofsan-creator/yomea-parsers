package org.koitharu.kotatsu.parsers.site.madara.fr

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.nodes.Document
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.PagedMangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.*
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@MangaSourceParser("ASTRALMANGA", "Astral Manga", "fr")
internal class AstralManga(context: MangaLoaderContext) :
    PagedMangaParser(context, MangaParserSource.ASTRALMANGA, 10) {

    override val configKeyDomain =
        ConfigKey.Domain("astral-manga.fr")

    override val availableSortOrders = setOf(
        SortOrder.ALPHABETICAL,
        SortOrder.ALPHABETICAL_DESC,
        SortOrder.ADDED,
        SortOrder.RATING,
    )

    override val filterCapabilities = MangaListFilterCapabilities(
        isSearchSupported = true,
        isSearchWithFiltersSupported = true,
        isMultipleTagsSupported = true,
        isTagsExclusionSupported = true,
    )

    private val states = mapOf(
        MangaState.ONGOING to "ON_GOING",
        MangaState.FINISHED to "COMPLETED",
    )

    private val types = mapOf(
        ContentType.MANGA to "MANGA",
        ContentType.MANHWA to "MANHWA",
        ContentType.MANHUA to "MANHUA",
    )

    private fun objects(array: JSONArray?): List<JSONObject> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull {
            array.optJSONObject(it)
        }
    }

    private fun names(array: JSONArray?): Set<String> =
        objects(array).mapNotNull {
            it.optString("name").trim()
                .takeIf { name -> name.isNotBlank() }
        }.toSet()

    private fun tags(array: JSONArray?): Set<MangaTag> =
        names(array).map {
            MangaTag(key = it, title = it, source = source)
        }.toSet()

    private fun flightData(doc: Document): String =
        buildString {
            for (script in doc.select("script")) {
                val raw = script.data().trim()
                val prefix = "self.__next_f.push("
                if (!raw.startsWith(prefix)) continue

                val payload = raw.removePrefix(prefix)
                    .removeSuffix(";")
                    .removeSuffix(")")

                val array = runCatching {
                    JSONArray(payload)
                }.getOrNull() ?: continue

                if (array.optInt(0) == 1) {
                    append(array.optString(1))
                }
            }
        }

    private fun coverUrl(obj: JSONObject): String {
        val link = obj.optJSONObject("cover")
            ?.optJSONObject("image")
            ?.optString("link").orEmpty()

        return when {
            link.startsWith("s3:") ->
                "https://cdn.astral-manga.fr/" +
                    link.removePrefix("s3:")
                        .trimStart('/')
                        .replace(" ", "%20")

            link.startsWith("https://") -> link

            else -> "https://$domain/images/no_image.png"
        }
    }

    private fun parseManga(obj: JSONObject): Manga {
        val id = obj.getString("id")
        val url = "/manga/${obj.getString("urlId")}"
        val note = obj.optDouble("avgNote", -1.0)

        return Manga(
            id = generateUid(id),
            title = obj.getString("title"),
            altTitles = emptySet(),
            url = url,
            publicUrl = "https://$domain$url",
            rating = if (note in 0.0..5.0) {
                (note / 5.0).toFloat()
            } else {
                RATING_UNKNOWN
            },
            contentRating = if (obj.optBoolean("isAdult")) {
                ContentRating.ADULT
            } else if (obj.optBoolean("isAdvised")) {
                null
            } else {
                ContentRating.SAFE
            },
            coverUrl = coverUrl(obj),
            tags = tags(obj.optJSONArray("genres")),
            state = states.entries.firstOrNull {
                it.value == obj.optString("status")
            }?.key,
            authors = names(obj.optJSONArray("authors")) +
                names(obj.optJSONArray("artists")),
            description = if (obj.isNull("description")) {
                null
            } else {
                obj.optString("description")
                    .takeIf { it.isNotBlank() }
            },
            source = source,
        )
    }

    override suspend fun getFilterOptions(): MangaListFilterOptions {
        val doc = webClient.httpGet(
            "https://$domain/catalog"
        ).parseHtml()

        val data = flightData(doc)
        val pattern = Regex("\"genres\"\\s*:\\s*\\[")

        val genres = linkedSetOf<MangaTag>()

        for (match in pattern.findAll(data)) {
            val array = runCatching {
                JSONTokener(
                    data.substring(match.range.last)
                ).nextValue() as JSONArray
            }.getOrNull() ?: continue

            val entries = objects(array)

            if (entries.none { it.has("enabled") }) continue

            for (entry in entries) {
                if (!entry.optBoolean("enabled")) continue
                val name = entry.optString("name").trim()
                if (name.isNotBlank()) {
                    genres.add(
                        MangaTag(
                            key = name,
                            title = name,
                            source = source,
                        )
                    )
                }
            }
        }

        if (genres.isEmpty()) {
            throw IOException("Astral Manga: genres unavailable")
        }

        return MangaListFilterOptions(
            availableTags = genres,
            availableStates = states.keys,
            availableContentTypes = types.keys,
        )
    }

    override suspend fun getListPage(
        page: Int,
        order: SortOrder,
        filter: MangaListFilter,
    ): List<Manga> {

        require(filter.states.all { it in states })
        require(filter.types.all { it in types })

        require(
            !filter.copy(
                query = null,
                tags = emptySet(),
                tagsExclude = emptySet(),
                states = emptySet(),
                types = emptySet(),
            ).hasNonSearchOptions()
        ) {
            "Unsupported Astral Manga filter"
        }

        val sort = when (order) {
            SortOrder.ALPHABETICAL -> "title" to "asc"
            SortOrder.ALPHABETICAL_DESC -> "title" to "desc"
            SortOrder.ADDED -> "createdAt" to "desc"
            SortOrder.RATING -> "note" to "desc"
            else -> throw IllegalArgumentException(
                "Unsupported sort: $order"
            )
        }

        val url = buildString {
            append("https://$domain/api/mangas")
            append("?page=$page&pageSize=10")
            append("&sortBy=${sort.first}")
            append("&sortOrder=${sort.second}")
            append("&includeMode=and&excludeMode=or")
            append("&statusIncludeMode=or&statusExcludeMode=or")
            append("&typeIncludeMode=or&typeExcludeMode=or")

            fun param(key: String, values: Collection<String>) {
                if (values.isNotEmpty()) {
                    append("&$key=")
                    append(values.joinToString(",").urlEncoded())
                }
            }

            filter.query?.takeIf { it.isNotBlank() }?.let {
                param("query", listOf(it))
            }

            param("includedGenres", filter.tags.map { it.key })
            param("excludedGenres", filter.tagsExclude.map { it.key })
            param("includedStatuses", filter.states.map {
                states.getValue(it)
            })
            param("includedTypes", filter.types.map {
                types.getValue(it)
            })
        }

        val json = webClient.httpGet(url).parseJson()

        return objects(json.getJSONArray("mangas"))
            .map { parseManga(it) }
            .distinctBy { it.id }
    }

    private fun parseDate(value: String): Long {
        val format = SimpleDateFormat(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            Locale.ROOT,
        ).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        return runCatching {
            format.parse(value.removePrefix("\$D"))?.time ?: 0L
        }.getOrDefault(0L)
    }

    override suspend fun getDetails(manga: Manga): Manga {
        val doc = webClient.httpGet(
            manga.url.toAbsoluteUrl(domain)
        ).parseHtml()

        val data = flightData(doc)
        val urlId = manga.url.substringAfterLast('/')
        val pattern = Regex("\"manga\"\\s*:\\s*\\{")

        val details = pattern.findAll(data).mapNotNull { match ->
            runCatching {
                JSONTokener(
                    data.substring(match.range.last)
                ).nextValue() as JSONObject
            }.getOrNull()
        }.firstOrNull {
            it.optString("urlId") == urlId &&
                it.has("chapters")
        } ?: throw IOException(
            "Astral Manga: manga details unavailable"
        )

        val mangaId = details.getString("id")

        val chapters = objects(
            details.getJSONArray("chapters")
        ).mapNotNull { chapter ->

            if (chapter.optString("mangaId") != mangaId) {
                return@mapNotNull null
            }

            val number = chapter.optDouble("orderId")
                .toFloat()

            if (!number.isFinite() || number < 0f) {
                return@mapNotNull null
            }

            val id = chapter.getString("id")
            val url = "/manga/$urlId/chapter/$id"

            val label = if (number % 1f == 0f) {
                number.toInt().toString()
            } else {
                number.toString()
            }

            val name = chapter.optString("name")
                .takeIf { it.isNotBlank() }

            MangaChapter(
                id = generateUid(id),
                title = if (name == null) {
                    "Chapitre $label"
                } else {
                    "Chapitre $label - $name"
                },
                number = number,
                volume = 0,
                url = url,
                uploadDate = parseDate(
                    chapter.optString("publishDate")
                ),
                source = source,
                scanlator = null,
                branch = null,
            )
        }.distinctBy { it.id }.sortedBy { it.number }

        val detailed = parseManga(details)

        return manga.copy(
            description = detailed.description ?: manga.description,
            coverUrl = detailed.coverUrl,
            authors = manga.authors + detailed.authors,
            tags = detailed.tags.ifEmpty { manga.tags },
            state = detailed.state ?: manga.state,
            chapters = chapters,
        )
    }

    override suspend fun getPages(
        chapter: MangaChapter
    ): List<MangaPage> {
        throw IOException(
            "Astral Manga: reader not yet validated"
        )
    }
}