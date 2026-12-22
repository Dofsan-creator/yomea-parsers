package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeout
import okhttp3.CookieJar
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.InMemoryCookieJar
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.SourceConfigMock
import org.koitharu.kotatsu.parsers.bitmap.Bitmap
import org.koitharu.kotatsu.parsers.core.ParsersBundleImpl
import org.koitharu.kotatsu.parsers.model.*
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Opt-in live walk of the remaining French sources: catalogue (2 pages), search, details, chapters and dates,
 * pages of the newest chapter and the first/last page images. One summary line per source; details in
 * build/reports/yomea-deep-audit. Run with YOMEA_LIVE_DEEP_AUDIT=1 (optionally YOMEA_DEEP_IDS=A,B).
 * Sources are walked several at once, each one a step at a time. With YOMEA_DEEP_ALL_PAGES=1 every page of the
 * chapter is fetched, a few at a time, as a download does.
 */
class FrenchDeepAuditTest {

	private val ua = "Mozilla/5.0 (Linux; Android 13; TECNO CH6i Build/TP1A.220624.014; wv) AppleWebKit/537.36 " +
		"(KHTML, like Gecko) Version/4.0 Chrome/159.0.8154.107 Mobile Safari/537.36"

	private inner class LiveContext(override val httpClient: OkHttpClient, jar: CookieJar) : MangaLoaderContext() {
		override val parsers get() = ParsersBundleImpl
		override val cookieJar = jar
		override fun getConfig(source: MangaSource) = SourceConfigMock()
		override fun getDefaultUserAgent() = ua

		@Deprecated("Test")
		override suspend fun evaluateJs(script: String): String? = null
		override suspend fun evaluateJs(baseUrl: String, script: String, timeout: Long): String? = null
		override fun redrawImageResponse(response: Response, redraw: (Bitmap) -> Bitmap) = response
		override fun createBitmap(width: Int, height: Int): Bitmap = error("Unexpected bitmap")
	}

	private val defaultIds = listOf(
		"SUSHISCANFR", "TOOMICSFR", "MANGAPLUSPARSER_FR", "PEPPER_CARROT_FR", "WIKISOURCE_FR", "WEBTOONS_FR",
		"LIRESCAN", "NINEMANGA_FR", "POSEIDONSCANS", "REVOLUTIONSCANTRAD", "LELMANGA", "LELSCANVF", "MANGABALL_FR",
		"MANGAFIRE_FR", "MANGAKAWAII", "MANGAMOINS", "MANGASORIGINES", "MANGA_SCANTRAD", "ONISAGA_FR",
		"PANTHEONSCAN", "RIMUSCANS", "SCANTRADUNION", "SCANVF", "SUSHISCAN", "XCOMIC_FR", "MANGAHUB",
		"SCANHENTAIMENU", "TOONFR", "SCANMANGA",
	)

	private fun imageKind(bytes: ByteArray): String = when {
		bytes.size < 12 -> "TOO_SHORT"
		bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "jpeg"
		bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() -> "png"
		String(bytes, 0, 4) == "RIFF" && String(bytes, 8, 4) == "WEBP" -> "webp"
		String(bytes, 4, 8).startsWith("ftypavi") -> "avif"
		String(bytes, 0, 3) == "GIF" -> "gif"
		else -> "NOT_IMAGE"
	}

	@Test
	fun walkRemainingFrenchSources() = runBlocking<Unit> {
		assumeTrue(System.getenv("YOMEA_LIVE_DEEP_AUDIT") == "1")
		val ids = System.getenv("YOMEA_DEEP_IDS")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
			?: defaultIds
		val folder = File("build/reports/yomea-deep-audit").apply { mkdirs() }
		val allPages = System.getenv("YOMEA_DEEP_ALL_PAGES") == "1"
		val summaries = java.util.TreeMap<String, String>()
		val details = StringBuilder()
		val slots = Semaphore(PARALLEL_SOURCES)

		for (id in ids) launch(Dispatchers.IO) { slots.withPermit {
			val own = StringBuilder()
			val summary = StringBuilder()
			fun log(s: String) {
				own.appendLine(s)
			}
			log("\n===== $id =====")
			val source = ParsersBundleImpl.sources.firstOrNull { it.name == id }
			if (source == null) {
				synchronized(details) { summaries[id] = "$id | NOT_IN_BUNDLE\n" }
				return@withPermit
			}
			val steps = linkedMapOf<String, String>()
			val client = OkHttpClient.Builder()
				.connectTimeout(15, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS)
				.callTimeout(40, TimeUnit.SECONDS).cookieJar(InMemoryCookieJar())
				.build()
			lateinit var parser: org.koitharu.kotatsu.parsers.MangaParser
			// As the application does: the agent of the phone and the home page as the referer, where none is named
			val asApp = client.newBuilder().addInterceptor { chain ->
				val request = chain.request()
				val named = request.newBuilder()
				if (request.header("User-Agent") == null) named.header("User-Agent", ua)
				if (request.header("Referer") == null) named.header("Referer", "https://${parser.domain}/")
				chain.proceed(named.build())
			}.build()
			parser = ParsersBundleImpl.newParser(source, LiveContext(asApp, client.cookieJar))
			var step = "catalogue"
			try {
				withTimeout(480_000) {
					steps["broken"] = source.isBroken.toString()
					val sort = parser.availableSortOrders.first()
					val first = parser.getList(0, sort, MangaListFilter())
					steps["catalogue"] = "${first.size} (covers ${first.count { !it.coverUrl.isNullOrBlank() }})"
					check(first.isNotEmpty()) { "empty catalogue" }
					step = "page2"
					val second = runCatching { parser.getList(first.size, sort, MangaListFilter()) }
					steps["page2"] = second.fold(
						{ "${it.size} new ${it.count { m -> first.none { f -> f.id == m.id } }}" },
						{ "ERR ${it.javaClass.simpleName}: ${it.message?.take(80)}" },
					)
					if (parser.filterCapabilities.isSearchSupported) {
						step = "search"
						val target = first[minOf(2, first.lastIndex)]
						val word = Regex("""[\p{L}\d]{4,}""").findAll(target.title).map { it.value }
							.maxByOrNull { it.length } ?: target.title
						val found = runCatching { parser.getList(0, SortOrder.RELEVANCE.takeIf { it in parser.availableSortOrders } ?: sort, MangaListFilter(query = word)) }
						steps["search"] = found.fold(
							{ "'$word' ${it.size} hit=${it.any { m -> m.id == target.id }}" },
							{ "ERR ${it.javaClass.simpleName}: ${it.message?.take(80)}" },
						)
					}
					step = "details"
					val manga = first.first()
					val full = parser.getDetails(manga)
					val chapters = full.chapters.orEmpty()
					val years = chapters.filter { it.uploadDate > 0 }.map {
						Calendar.getInstance().apply { timeInMillis = it.uploadDate }.get(Calendar.YEAR)
					}
					steps["details"] = "'${full.title.take(40)}' desc=${full.description?.length ?: 0} " +
						"chapters=${chapters.size} dated=${years.size} years=${years.minOrNull()}..${years.maxOrNull()} " +
						"ids_unique=${chapters.distinctBy { it.id }.size == chapters.size}"
					check(chapters.isNotEmpty()) { "no chapters" }
					step = "pages"
					val chapter = chapters.maxBy { it.number }
					val pages = parser.getPages(chapter)
					steps["pages"] = "'${chapter.title?.take(30)}' n=${pages.size}"
					check(pages.isNotEmpty()) { "no pages" }
					step = "images"
					val images = (parser as? Interceptor)?.let { client.newBuilder().addInterceptor(it).build() } ?: client
					val probes = (if (allPages) pages else listOf(pages.first(), pages.last()).distinct()).chunked(PARALLEL_PAGES).flatMap { part -> part.map { page -> async(Dispatchers.IO) {
						val url = parser.getPageUrl(page)
						val req = Request.Builder().url(url).headers(parser.getRequestHeaders())
							.header("Referer", "https://${parser.domain}/").build()
						images.newCall(req).execute().use { r ->
							val bytes = r.body.bytes()
							"${r.code} ${imageKind(bytes)} ${bytes.size / 1024}KB"
						}
					} }.awaitAll() }
					val good = probes.count { it.startsWith("200") && "NOT_IMAGE" !in it && "TOO_SHORT" !in it }
					steps["fetched"] = "$good/${pages.size}"
					steps["images"] = if (allPages && good == probes.size) probes.first() else probes.distinct().take(6).joinToString(" / ")
				}
				val ok = steps["images"]?.split(" / ")?.all { it.startsWith("200") && !it.contains("NOT_IMAGE") } == true
				steps.forEach { (k, v) -> log("$k: $v") }
				summary.appendLine("$id | ${if (ok) "OK" else "CHECK"} | " + steps.entries.joinToString(" ; ") { "${it.key}=${it.value}" })
			} catch (e: Throwable) {
				steps.forEach { (k, v) -> log("$k: $v") }
				log("FAILED at $step: ${e.javaClass.name}: ${e.message?.take(200)}")
				summary.appendLine("$id | FAIL@$step ${e.javaClass.simpleName}: ${e.message?.take(100)} | " +
					steps.entries.joinToString(" ; ") { "${it.key}=${it.value}" })
			}
			synchronized(details) {
				summaries[id] = summary.toString()
				details.append(own)
				File(folder, "summary.txt").writeText(summaries.values.joinToString(""))
				File(folder, "details.txt").writeText(details.toString())
			}
		} }
	}

	private companion object {
		const val PARALLEL_SOURCES = 8
		const val PARALLEL_PAGES = 3
	}
}
