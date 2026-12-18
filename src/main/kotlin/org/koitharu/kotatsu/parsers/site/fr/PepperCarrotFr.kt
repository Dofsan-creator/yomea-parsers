package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.HttpUrl
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.SinglePageMangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.*
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** https://www.peppercarrot.com/go/documentation/130_API.html */
@MangaSourceParser("PEPPER_CARROT_FR", "Pepper&Carrot", "fr", ContentType.COMICS)
internal class PepperCarrotFr(context: MangaLoaderContext) :
	SinglePageMangaParser(context, MangaParserSource.PEPPER_CARROT_FR) {

	override val configKeyDomain = ConfigKey.Domain("www.peppercarrot.com")
	override val availableSortOrders = setOf(SortOrder.UPDATED)
	override val filterCapabilities = MangaListFilterCapabilities(
		isSearchSupported = true, isAuthorSearchSupported = true,
		isMultipleTagsSupported = true, isTagsExclusionSupported = true,
		isSearchWithFiltersSupported = true,
	)

	private val genres = setOf(
		MangaTag(key = "fantasy", title = "Fantasy", source = source),
		MangaTag(key = "adventure", title = "Aventure", source = source),
	)

	override suspend fun getFilterOptions() = MangaListFilterOptions(
		availableTags = genres,
		availableStates = setOf(MangaState.ONGOING),
		availableContentRating = setOf(ContentRating.SAFE),
		availableContentTypes = setOf(ContentType.COMICS),
	)

	override suspend fun getList(order: SortOrder, filter: MangaListFilter): List<Manga> {
		// A single series. Do not contact the server on every global search.
		if (filter.types.isNotEmpty() && ContentType.COMICS !in filter.types) return emptyList()
		if (filter.locale?.language?.let { it.isNotEmpty() && it != sourceLocale.language } == true) return emptyList()
		if (filter.states.isNotEmpty() && MangaState.ONGOING !in filter.states) return emptyList()
		if (filter.contentRating.isNotEmpty() && ContentRating.SAFE !in filter.contentRating) return emptyList()
		val author = filter.author.orEmpty().filter { it.isLetterOrDigit() }.lowercase(Locale.ROOT)
		if (author !in "davidrevoy") return emptyList()
		val query = filter.query.orEmpty().filter { it.isLetterOrDigit() }.lowercase(Locale.ROOT)
		if (query !in "peppercarrot" && query !in "pepperandcarrot" && query !in "pepperetcarrot" &&
			query !in "davidrevoy") return emptyList()
		if (!genres.containsAll(filter.tags) || filter.tagsExclude.any { it in genres }) return emptyList()
		return listOf(
			Manga(
				id = generateUid(ARCHIVE), title = "Pepper&Carrot", altTitles = setOf("Pepper et Carrot"),
				url = ARCHIVE, publicUrl = CURRENT_ARCHIVE.toAbsoluteUrl(domain),
				coverUrl = "/0_sources/ep01_Potion-of-Flight/low-res/fr_Pepper-and-Carrot_by-David-Revoy_E01.jpg"
					.toAbsoluteUrl(domain),
				rating = RATING_UNKNOWN, contentRating = ContentRating.SAFE,
				tags = genres, state = MangaState.ONGOING, authors = setOf("David Revoy"), source = source,
				description = "Pepper apprend la sorcellerie avec son chat Carrot dans le monde d’Hereva. " +
					"Édition française originale de David Revoy. Images et crédits conservés, sans modification. " +
					"CC BY 4.0 · https://creativecommons.org/licenses/by/4.0/ · https://$domain/fr/",
			),
		)
	}

	override suspend fun resolveLink(resolver: LinkResolver, link: HttpUrl): Manga? {
		if (link.encodedPath != ARCHIVE && link.encodedPath != CURRENT_ARCHIVE) return null
		return getDetails(getList(SortOrder.UPDATED, MangaListFilter()).single())
	}

	override suspend fun getDetails(manga: Manga): Manga {
		val index = webClient.httpGet(INDEX.toAbsoluteUrl(domain)).parseJsonArray()
		// The official JSON supplies counts and languages. The French listing adds names and dates.
		val captions = runCatchingCancellable {
			webClient.httpGet(CURRENT_ARCHIVE.toAbsoluteUrl(domain)).parseHtml()
				.select("a[href*=/fr/webcomic/]")
				.filter { it.text().contains(':') && it.text().substringBefore(':').contains("Épisode", ignoreCase = true) }.associateBy {
					it.attr("href").substringAfterLast('/').removeSuffix(".html")
				}
		}.getOrDefault(emptyMap())
		val date = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply { timeZone = TimeZone.getTimeZone("UTC") }
		val chapters = ArrayList<MangaChapter>()
		val seen = HashSet<Int>()
		for (i in 0 until index.length()) {
			val item = index.getJSONObject(i)
			val languages = item.getJSONArray("translated_languages")
			if ((0 until languages.length()).none { languages.optString(it) == "fr" }) continue
			val name = item.getString("name")
			val number = EPISODE.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull()
				?: throw IOException("Invalid episode name")
			val lastPage = item.getInt("total_pages")
			if (!seen.add(number) || lastPage !in 1..999) throw IOException("Invalid episode $number")
			val caption = captions[name]
			val published = caption?.parent()?.text()?.let { DATE.find(it)?.value }
			chapters += MangaChapter(
				id = generateUid("episode/$number"),
				title = caption?.text()?.substringAfter(':')?.trim()?.ifEmpty { null } ?: "Épisode $number",
				number = number.toFloat(), volume = 0, url = "/fr/webcomic/$name.html#pages=$lastPage",
				scanlator = null, uploadDate = date.parseSafe(published), branch = null, source = source,
			)
		}
		if (chapters.isEmpty()) throw IOException("No French episodes in the index")
		return manga.copy(chapters = chapters.sortedBy { it.number })
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val path = chapter.url.substringBefore('#')
		val name = path.substringAfterLast('/').removeSuffix(".html")
		val episode = EPISODE.matchEntire(name)?.groupValues?.get(1) ?: throw IOException("Invalid chapter")
		val lastPage = chapter.url.substringAfter("#pages=", "").toIntOrNull()
			?.takeIf { it in 1..999 } ?: throw IOException("Missing page count")
		// Follow the publisher's JPEG/GIF choices and keep the header and credits.
		val document = webClient.httpGet("/fr/webcomic/$name.html".toAbsoluteUrl(domain)).parseHtml()
		val prefix = "/0_sources/$name/low-res/fr_Pepper-and-Carrot_by-David-Revoy_E" + episode + "P"
		val images = document.select("img[src]").mapNotNull { it.attrAsRelativeUrlOrNull("src") }.toSet()
		return (0..lastPage).map { page ->
			val base = prefix + page.toString().padStart(2, '0')
			val url = listOf("$base.jpg", "$base.gif").firstOrNull { it in images }
				?: document.parseFailed("Missing French page $page of episode $episode")
			MangaPage(generateUid("episode/" + episode.toInt() + "/page/$page"), url, null, source)
		}
	}

	private companion object {
		// Keep the legacy ID and saved URL stable even when the public listing moves.
		const val ARCHIVE = "/fr/webcomics/index.html"
		const val CURRENT_ARCHIVE = "/fr/webcomics/peppercarrot.html"
		const val INDEX = "/0_sources/episodes.json"
		val EPISODE = Regex("""ep(\d{2,4})_[A-Za-z0-9-]+""")
		val DATE = Regex("""\d{4}-\d{2}-\d{2}""")
	}
}
