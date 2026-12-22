package org.koitharu.kotatsu.parsers.site.all

import org.json.JSONArray
import org.json.JSONObject
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.PagedMangaParser
import org.koitharu.kotatsu.parsers.exception.ParseException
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
import org.koitharu.kotatsu.parsers.util.urlEncoded

/**
 * MangaFire (mangafire.to) became a single-page app in December 2026: pages are rendered by the
 * site's own script, and every `/api/v2` call carries a per-request token computed by that script.
 * Yomea does not compute that token. Instead the host's WebView loads the site's page normally and
 * Yomea reads the rendered DOM through [MangaLoaderContext.evaluateJs]:
 *
 * - catalogue and search: `/browse?languages={lang}`, cards `a.manga-row`;
 * - title page: `/title/{hid}-{slug}`, the chapter language picked in the page's own menu,
 *   then the chapter pages walked one at a time (at most one page every 600 ms);
 * - reading: page images are served as shuffled tiles that the site reassembles on screen, so Yomea
 *   does not rebuild them and opens the chapter on the site instead ([MangaLoaderContext.requestBrowserAction]).
 *
 * A Cloudflare challenge is never answered automatically: it is handed to the user through
 * [MangaLoaderContext.requestCloudflareVerification]. Title URLs keep the historical
 * `/title/{hid}-{slug}` form, so existing favourites and history keep their IDs.
 */
internal abstract class MangaFireParser(
	context: MangaLoaderContext,
	source: MangaParserSource,
	private val siteLang: String,
) : PagedMangaParser(context, source, 30) {

	override val configKeyDomain = ConfigKey.Domain("mangafire.to")

	override val availableSortOrders: Set<SortOrder> = linkedSetOf(SortOrder.UPDATED, SortOrder.NEWEST)

	override val filterCapabilities = MangaListFilterCapabilities(isSearchSupported = true)

	override suspend fun getFilterOptions(): MangaListFilterOptions = MangaListFilterOptions()

	override suspend fun getListPage(page: Int, order: SortOrder, filter: MangaListFilter): List<Manga> {
		val url = listUrl(page, order, filter.query)
		return parseList(render(url, LIST_SCRIPT, LIST_TIMEOUT_MS))
	}

	internal fun listUrl(page: Int, order: SortOrder, query: String?): String = buildString {
		append("https://").append(domain).append("/browse?languages=").append(siteLang.urlEncoded())
		val keyword = query?.trim()?.takeIf { it.isNotEmpty() }
		if (keyword != null) {
			append("&keyword=").append(keyword.take(250).urlEncoded())
		} else {
			append("&sort=").append(if (order == SortOrder.NEWEST) "added_at:desc" else "chapter_updated_at:desc")
		}
		if (page > 1) append("&page=").append(page)
	}

	internal fun parseList(json: JSONObject): List<Manga> {
		val items = json.optJSONArray("items") ?: return emptyList()
		return (0 until items.length()).mapNotNull { i ->
			val o = items.optJSONObject(i) ?: return@mapNotNull null
			val url = titlePath(o.optString("u")) ?: return@mapNotNull null
			val title = o.optString("t").trim().takeIf { it.isNotEmpty() } ?: return@mapNotNull null
			Manga(
				id = generateUid(url),
				url = url,
				publicUrl = "https://$domain$url",
				title = title,
				coverUrl = fullCover(o.optString("c")),
				source = source,
				altTitles = emptySet(),
				largeCoverUrl = null,
				authors = emptySet(),
				contentRating = null,
				rating = RATING_UNKNOWN,
				state = null,
				tags = emptySet(),
			)
		}.distinctBy { it.id }
	}

	override suspend fun getDetails(manga: Manga): Manga {
		val url = "https://$domain${titlePath(manga.url) ?: manga.url}"
		val script = DETAILS_SCRIPT
			.replace("YOMEA_LANG_LABEL", LANGUAGE_LABELS[siteLang] ?: "English")
			.replace("YOMEA_FLAG", FLAG_CODES[siteLang].orEmpty())
		return parseDetails(manga, render(url, script, DETAILS_TIMEOUT_MS))
	}

	internal fun parseDetails(manga: Manga, json: JSONObject, now: Long = System.currentTimeMillis()): Manga {
		if (json.optBoolean("missing")) throw ParseException("MangaFire: title not found", manga.publicUrl)
		val chapters = json.optJSONArray("chapters") ?: JSONArray()
		val list = (0 until chapters.length()).mapNotNull { i ->
			val o = chapters.optJSONObject(i) ?: return@mapNotNull null
			val path = o.optString("u").takeIf { CHAPTER_PATH.matches(it) } ?: return@mapNotNull null
			val label = o.optString("l").trim()
			val name = o.optString("n").trim()
			MangaChapter(
				id = generateUid(path),
				title = listOf(label, name).filter { it.isNotEmpty() }.joinToString(" - ").ifEmpty { null },
				number = NUMBER.find(label)?.value?.toFloatOrNull() ?: 0f,
				volume = VOLUME.find(name)?.groupValues?.get(1)?.toIntOrNull() ?: 0,
				url = path,
				scanlator = null,
				uploadDate = relativeDate(o.optString("d"), now),
				branch = null,
				source = source,
			)
		}.distinctBy { it.id }.reversed()
		val cover = json.optString("cover").takeIf { it.startsWith("https://") }
		val title = json.optString("title").trim().ifEmpty { manga.title }
		return manga.copy(
			title = title,
			altTitles = json.optString("alt").split(" / ").map { it.trim() }
				.filter { it.isNotEmpty() && !it.equals(title, ignoreCase = true) }.toSet(),
			coverUrl = cover ?: manga.coverUrl,
			largeCoverUrl = cover,
			description = json.optString("desc").trim().ifEmpty { null },
			tags = json.optJSONArray("tags").strings().mapTo(LinkedHashSet()) { MangaTag(it, it, source) },
			authors = json.optJSONArray("authors").strings().toSet(),
			chapters = list,
		)
	}

	/** Pages are shuffled tiles reassembled by the site: read the chapter on the site itself. */
	override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
		val path = chapter.url.takeIf { CHAPTER_PATH.matches(it) }
			?: throw ParseException("MangaFire: invalid chapter URL", chapter.url)
		context.requestBrowserAction(this, "https://$domain$path")
	}

	private suspend fun render(url: String, script: String, timeoutMs: Long): JSONObject {
		val raw = context.evaluateJs(url, script, timeoutMs)?.let(::decodeJsString)
			?: throw ParseException("MangaFire: the page was not rendered in time", url)
		if (raw == CLOUDFLARE) context.requestCloudflareVerification(this, url)
		return runCatching { JSONObject(raw) }.getOrElse {
			throw ParseException("MangaFire: unexpected page content", url, it)
		}
	}

	private fun titlePath(href: String): String? {
		val path = href.removePrefix("https://$domain").substringBefore('?').trimEnd('/')
		return path.takeIf { TITLE_PATH.matches(it) }
	}

	private fun fullCover(src: String): String? =
		src.takeIf { it.startsWith("https://") }?.replace(THUMB_SUFFIX, ".")

	private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else
		(0 until length()).mapNotNull { optString(it).trim().takeIf { s -> s.isNotEmpty() } }.distinct()

	internal companion object {

		private const val CLOUDFLARE = "YOMEA_CF"
		private const val LIST_TIMEOUT_MS = 30_000L
		private const val DETAILS_TIMEOUT_MS = 150_000L

		private val TITLE_PATH = Regex("/title/[0-9a-z]+-[0-9a-z-]+")
		private val CHAPTER_PATH = Regex("/title/[0-9a-z]+-[0-9a-z-]+/chapter/[0-9a-z]+")
		private val THUMB_SUFFIX = Regex("@\\d+\\.")
		private val NUMBER = Regex("\\d+(?:\\.\\d+)?")
		private val VOLUME = Regex("(?i)\\bvol\\.?\\s*(\\d+)")
		private val RELATIVE = Regex("(?i)(\\d+|an?)\\s+(second|minute|min|hour|day|week|month|year)s?\\s+ago")

		private val LANGUAGE_LABELS = mapOf(
			"en" to "English", "es" to "Spanish", "es-la" to "Spanish (LATAM)", "fr" to "French",
			"ja" to "Japanese", "pt" to "Portuguese", "pt-br" to "Portuguese (Br)",
		)

		/** Flag shown next to each chapter, used to keep only the picked language. */
		private val FLAG_CODES = mapOf("en" to "gb", "es" to "es", "fr" to "fr", "ja" to "jp", "pt" to "pt", "pt-br" to "br")

		/** `evaluateJavascript` returns the script's string result as a JSON string literal. */
		internal fun decodeJsString(raw: String): String? {
			val value = if (raw.length >= 2 && raw.first() == '"') JSONArray("[$raw]").getString(0) else raw
			return value.takeUnless { it.isEmpty() || it == "null" }
		}

		internal fun relativeDate(text: String, now: Long): Long {
			val m = RELATIVE.find(text) ?: return 0L
			val n = m.groupValues[1].toLongOrNull() ?: 1L
			val unit = when (m.groupValues[2].lowercase()) {
				"second" -> 1_000L
				"minute", "min" -> 60_000L
				"hour" -> 3_600_000L
				"day" -> 86_400_000L
				"week" -> 604_800_000L
				"month" -> 2_592_000_000L
				else -> 31_536_000_000L
			}
			return now - n * unit
		}

		internal val LIST_SCRIPT = """
(function () {
	var title = document.title || '';
	if (document.querySelector('iframe[src*="challenges.cloudflare.com"], .cf-turnstile, #challenge-error-title, form[action*="__cf_chl"]') ||
		/just a moment|un instant|checking your browser|attention required/i.test(title)) return 'YOMEA_CF';
	var main = document.querySelector('main') || document.body;
	if (!main) return null;
	var text = main.innerText || '';
	if (/Page not found/.test(text)) return JSON.stringify({ items: [] });
	var list = document.querySelector('.manga-list');
	if (/(^|\n)0 titles/.test(text) && !(list && list.querySelector('a.manga-row'))) return JSON.stringify({ items: [] });
	if (!list || list.getAttribute('aria-busy') === 'true') return null;
	var out = [];
	var seen = {};
	var rows = list.querySelectorAll('a.manga-row[href^="/title/"]');
	for (var i = 0; i < rows.length; i++) {
		var a = rows[i];
		var href = a.getAttribute('href');
		if (seen[href]) continue;
		seen[href] = true;
		var t = a.querySelector('.manga-row__title');
		var img = a.querySelector('img');
		out.push({ u: href, t: t ? t.textContent.trim() : '', c: img ? (img.getAttribute('src') || '') : '' });
	}
	if (out.length === 0) return null;
	return JSON.stringify({ items: out });
})()
"""

		internal val DETAILS_SCRIPT = """
(function () {
	var LANG_LABEL = 'YOMEA_LANG_LABEL';
	var FLAG = 'YOMEA_FLAG';
	var title = document.title || '';
	if (document.querySelector('iframe[src*="challenges.cloudflare.com"], .cf-turnstile, #challenge-error-title, form[action*="__cf_chl"]') ||
		/just a moment|un instant|checking your browser|attention required/i.test(title)) return 'YOMEA_CF';
	var h1 = document.querySelector('h1.hero__title');
	if (!h1) {
		var body = document.body ? document.body.innerText : '';
		if (/Page not found/.test(body)) return JSON.stringify({ missing: true });
		return null;
	}
	var s = window.__yomeaMf || (window.__yomeaMf = { stage: 0, ticks: 0, page: 1, first: null, ch: [], seen: {} });
	s.ticks++;
	function buttons() { return Array.prototype.slice.call(document.querySelectorAll('button, [role=option], [role=menuitem], li')); }
	function byText(t) { var b = buttons().filter(function (e) { return (e.innerText || '').trim() === t; }); return b.length ? b[b.length - 1] : null; }
	function firstHref() { var a = document.querySelector('div.chapter a[href*="/chapter/"]'); return a ? a.getAttribute('href') : ''; }
	function collect() {
		var items = document.querySelectorAll('div.chapter');
		for (var i = 0; i < items.length; i++) {
			var a = items[i].querySelector('a[href*="/chapter/"]');
			if (!a) continue;
			var href = a.getAttribute('href');
			if (s.seen[href]) continue;
			var flag = a.querySelector('img.flag');
			var src = flag ? (flag.getAttribute('src') || '') : '';
			if (FLAG && src.indexOf('/' + FLAG + '.png') < 0) continue;
			s.seen[href] = true;
			var label = a.querySelector('.chapter__label');
			var name = a.querySelector('.chapter__name');
			var time = items[i].querySelector('[class*="time"]');
			s.ch.push({ u: href, l: label ? label.textContent.trim() : '', n: name ? name.textContent.trim() : '', d: time ? time.textContent.trim() : '' });
		}
	}
	function done() {
		var cover = document.querySelector('img.hero__img');
		var syn = document.querySelector('.synopsis__text');
		var alt = document.querySelector('.hero__alt-text');
		var chips = Array.prototype.slice.call(document.querySelectorAll('a.chip')).map(function (e) { return e.textContent.trim(); });
		var people = Array.prototype.slice.call(document.querySelectorAll('a[href*="authors"], a[href*="artists"]')).map(function (e) { return e.textContent.trim(); }).filter(function (v, i, a) { return v && a.indexOf(v) === i; });
		return JSON.stringify({ title: h1.textContent.trim(), alt: alt ? alt.textContent.trim() : '', cover: cover ? cover.getAttribute('src') : '',
			desc: syn ? syn.textContent.trim() : '', tags: chips, authors: people, chapters: s.ch });
	}
	if (s.stage === 0) {
		var trigger = byText('All languages');
		if (!trigger) { if (s.ticks > 6) { collect(); return done(); } return null; }
		trigger.click(); s.stage = 1; return null;
	}
	if (s.stage === 1) {
		var opt = byText(LANG_LABEL);
		if (!opt) { if (s.ticks > 8) return done(); return null; }
		s.first = firstHref(); opt.click(); s.stage = 2; s.wait = 0; return null;
	}
	if (s.stage === 2) {
		// Paginate inside the page: one page every 600 ms at most, waiting for the list to change.
		if (!s.loop) {
			s.loop = true;
			var step = function () {
				var now = firstHref();
				var empty = document.querySelectorAll('div.chapter').length === 0;
				if (now === s.first && !empty && s.wait++ < 20) { setTimeout(step, 300); return; }
				collect();
				var current = document.querySelector('button.pagination__page[aria-current="page"]');
				var cur = current ? parseInt(current.innerText, 10) : 1;
				var next = byText(String(cur + 1));
				if (!next || s.ch.length > 3000) { s.result = done(); return; }
				s.first = firstHref(); s.wait = 0; next.click();
				setTimeout(step, 600);
			};
			setTimeout(step, 300);
		}
		return s.result || null;
	}
	return null;
})()
"""
	}

	@MangaSourceParser("MANGAFIRE_EN", "MangaFire (English)", "en")
	class English(context: MangaLoaderContext) : MangaFireParser(context, MangaParserSource.MANGAFIRE_EN, "en")

	@MangaSourceParser("MANGAFIRE_ES", "MangaFire (Spanish)", "es")
	class Spanish(context: MangaLoaderContext) : MangaFireParser(context, MangaParserSource.MANGAFIRE_ES, "es")

	@MangaSourceParser("MANGAFIRE_ESLA", "MangaFire Spanish (Latin)", "es")
	class SpanishLatim(context: MangaLoaderContext) : MangaFireParser(context, MangaParserSource.MANGAFIRE_ESLA, "es-la")

	@MangaSourceParser("MANGAFIRE_FR", "MangaFire (French)", "fr")
	class French(context: MangaLoaderContext) : MangaFireParser(context, MangaParserSource.MANGAFIRE_FR, "fr")

	@MangaSourceParser("MANGAFIRE_JA", "MangaFire (Japanese)", "ja")
	class Japanese(context: MangaLoaderContext) : MangaFireParser(context, MangaParserSource.MANGAFIRE_JA, "ja")

	@MangaSourceParser("MANGAFIRE_PT", "MangaFire (Portuguese)", "pt")
	class Portuguese(context: MangaLoaderContext) : MangaFireParser(context, MangaParserSource.MANGAFIRE_PT, "pt")

	@MangaSourceParser("MANGAFIRE_PTBR", "MangaFire Portuguese (Brazil)", "pt")
	class PortugueseBR(context: MangaLoaderContext) :
		MangaFireParser(context, MangaParserSource.MANGAFIRE_PTBR, "pt-br")
}
