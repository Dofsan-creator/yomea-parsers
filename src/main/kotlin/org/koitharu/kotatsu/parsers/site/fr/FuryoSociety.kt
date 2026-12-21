package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.coroutineScope
import org.jsoup.nodes.Document
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.SinglePageMangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.network.UserAgents
import org.koitharu.kotatsu.parsers.util.*
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.*

@MangaSourceParser("FURYOSOCIETY", "FuryoSociety", "fr")
internal class FuryoSociety(context: MangaLoaderContext) :
	SinglePageMangaParser(context, MangaParserSource.FURYOSOCIETY) {

	// Ordered on purpose: Yomea opens a source on the first listed order.
	override val availableSortOrders: Set<SortOrder> = linkedSetOf(SortOrder.ALPHABETICAL, SortOrder.UPDATED)

	// The home page ("Mis à jour") only shows the last few updates; open on the whole catalogue.
	override val defaultSortOrder: SortOrder = SortOrder.ALPHABETICAL

	override val configKeyDomain = ConfigKey.Domain("furyosociety.com")

	override val userAgentKey = ConfigKey.UserAgent(UserAgents.CHROME_DESKTOP)

	override val filterCapabilities = MangaListFilterCapabilities(isSearchSupported = true)

	override suspend fun getFilterOptions() = MangaListFilterOptions()

	override fun onCreateConfig(keys: MutableCollection<ConfigKey<*>>) {
		super.onCreateConfig(keys)
		keys.add(userAgentKey)
	}

	override suspend fun getFavicons(): Favicons {
		return Favicons(
			listOf(
				Favicon("https://$domain/fs_favicon/favicon-32x32.png", 32, null),
			),
			domain,
		)
	}

	override suspend fun getList(order: SortOrder, filter: MangaListFilter): List<Manga> {
		val query = filter.query.orEmpty().trim()
		// The home page only lists recent updates. Search the alphabetical catalogue locally.
		val catalogue = order == SortOrder.ALPHABETICAL || query.isNotEmpty()
		val url = if (catalogue) "https://$domain/mangas" else "https://$domain"

		val doc = webClient.httpGet(url).parseHtml()
		return parseList(doc, query)
	}

	// The catalogue repeats every series across its tabs and in desktop and mobile layouts: keep the
	// "Tous" tab when present and one entry per series.
	internal fun parseList(doc: Document, query: String): List<Manga> {
		val cards = (doc.selectFirst("#fs-tous") ?: doc)
			.select("div.fs-card-container div.grid-item-container")
		return cards.ifEmpty {
			doc.select("div.container-tight.latest table tr")
		}.mapNotNull { div ->
			val link = div.selectFirst(".fs-comic-title a[href]") ?: div.selectFirst("a[href]") ?: return@mapNotNull null
			val title = link.attr("title").ifBlank { (div.selectFirst("div.media-body") ?: link).text() }.trim()
			if (title.isEmpty() || !title.contains(query, ignoreCase = true)) return@mapNotNull null
			val href = link.attrAsRelativeUrl("href")
			Manga(
				id = generateUid(href),
				url = href,
				publicUrl = href.toAbsoluteUrl(div.host ?: domain),
				coverUrl = div.selectFirst("img")?.src()?.takeIf { it.isNotBlank() },
				title = title,
				altTitles = emptySet(),
				rating = RATING_UNKNOWN,
				tags = emptySet(),
				authors = emptySet(),
				state = null,
				source = source,
				contentRating = null,
			)
		}.distinctBy { it.url }
	}

	override suspend fun getDetails(manga: Manga): Manga = coroutineScope {
		val fullUrl = manga.url.toAbsoluteUrl(domain)
		val doc = webClient.httpGet(fullUrl).parseHtml()
		val chaptersDeferred = getChapters(doc)
		manga.copy(
			description = doc.selectFirst("div.fs-comic-description")?.html().orEmpty(),
			chapters = chaptersDeferred,
			contentRating = if (doc.selectFirst(".adult-text") != null) {
				ContentRating.ADULT
			} else {
				ContentRating.SAFE
			},
		)
	}

	private fun getChapters(doc: Document): List<MangaChapter> {
		return doc.body().select("div.list.fs-chapter-list div.element").mapChapters(reversed = true) { i, div ->
			val a = div.selectFirstOrThrow("div.title a")
			val href = a.attrAsRelativeUrl("href")
			val dateFormat = SimpleDateFormat("dd/MM/yyyy", sourceLocale)
			val dateText = div.selectFirst("div.meta_r")?.text()?.replace("Hier", "1 jour")
			MangaChapter(
				id = generateUid(href),
				title = div.selectFirst("div.title")?.text() + " : " + div.selectFirst("div.name")?.text(),
				number = i + 1f,
				volume = 0,
				url = href,
				uploadDate = parseChapterDate(
					dateFormat,
					dateText,
				),
				source = source,
				scanlator = null,
				branch = null,
			)
		}
	}

	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val fullUrl = chapter.url.toAbsoluteUrl(domain)
		val doc = webClient.httpGet(fullUrl).parseHtml()
		return doc.select("div.main-img img").map { url ->
			val img = url.requireSrc().toRelativeUrl(domain)
			MangaPage(
				id = generateUid(img),
				url = img,
				preview = null,
				source = source,
			)
		}
	}

	// The site shows "Il y a 61 ans" for chapters without a real date: report those as unknown.
	internal fun parseChapterDate(dateFormat: DateFormat, date: String?): Long =
		parseChapterDateRaw(dateFormat, date).takeIf { it >= MIN_PLAUSIBLE_DATE } ?: 0L

	private fun parseChapterDateRaw(dateFormat: DateFormat, date: String?): Long {
		val d = date?.lowercase() ?: return 0
		return when {

			WordSet("il y a").startsWith(d) -> {
				parseRelativeDate(d)
			}

			WordSet(
				" an", " mois", " jour", " jours", " heure", " heures", " minute", " minutes", " seconde", " secondes",
			).endsWith(d) -> {
				parseRelativeDate(d)
			}

			else -> dateFormat.parseSafe(date)
		}
	}

	private fun parseRelativeDate(date: String): Long {
		val number = Regex("""(\d+)""").find(date)?.value?.toIntOrNull() ?: return 0
		val cal = Calendar.getInstance()
		return when {
			WordSet("seconde", "secondes").anyWordIn(date) -> cal.apply { add(Calendar.SECOND, -number) }.timeInMillis
			WordSet("minute", "minutes").anyWordIn(date) -> cal.apply { add(Calendar.MINUTE, -number) }.timeInMillis
			WordSet("heure", "heures").anyWordIn(date) -> cal.apply { add(Calendar.HOUR, -number) }.timeInMillis
			WordSet("jour", "jours").anyWordIn(date) -> cal.apply { add(Calendar.DAY_OF_MONTH, -number) }.timeInMillis
			WordSet("mois").anyWordIn(date) -> cal.apply { add(Calendar.MONTH, -number) }.timeInMillis
			WordSet("an", "ans").anyWordIn(date) -> cal.apply { add(Calendar.YEAR, -number) }.timeInMillis
			else -> 0
		}
	}
}

// 1 January 1990 UTC: the site went online long after that.
private const val MIN_PLAUSIBLE_DATE = 631152000000L
