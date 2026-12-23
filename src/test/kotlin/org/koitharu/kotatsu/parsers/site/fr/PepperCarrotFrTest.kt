package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.SourceConfigMock
import org.koitharu.kotatsu.parsers.bitmap.Bitmap
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.newLinkResolver
import javax.imageio.ImageIO

class PepperCarrotFrTest {
	private val index = """[
		{"name":"ep02_Title","translated_languages":["en","fr"],"total_pages":1},
		{"name":"ep03_NotTranslated","translated_languages":["en"],"total_pages":2},
		{"name":"ep01_First","translated_languages":["fr"],"total_pages":1}
	]"""

	private fun fixtureContext(missing: Boolean = false): Context {
		val prefix = "/0_sources/ep02_Title/low-res/fr_Pepper-and-Carrot_by-David-Revoy_E02P"
		val client = OkHttpClient.Builder().addInterceptor { chain ->
			val request = chain.request()
			val body = when (request.url.encodedPath) {
				"/0_sources/episodes.json" -> index
				"/fr/webcomics/peppercarrot.html" -> """<figcaption><a href="/fr/webcomic/ep02_Title.html">Épisode 2 : L'été</a> Publié le 2020-02-01.</figcaption>"""
				"/fr/webcomic/ep02_Title.html" -> """<img src="/ad.jpg"><img src="${prefix}01.gif">""" +
					if (missing) "" else """<img src="https://www.peppercarrot.com/${prefix.trimStart('/')}00.jpg">"""
				else -> error("Unexpected request " + request.url)
			}
			Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
				.body(body.toResponseBody("text/plain; charset=utf-8".toMediaType())).build()
		}.build()
		return Context(client)
	}

	private fun fixture(missing: Boolean = false) = PepperCarrotFr(fixtureContext(missing))

	@Test
	fun sharedArchivesRestoreTheSameSeriesAndCredits() = runBlocking<Unit> {
		val ctx = fixtureContext()
		val parser = PepperCarrotFr(ctx)
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		val details = parser.getDetails(book)
		for (link in listOf(book.publicUrl + "#episodes", "https://www.peppercarrot.com/fr/webcomics/index.html")) {
			val resolved = requireNotNull(ctx.newLinkResolver(link).getManga())
			assertEquals(book.id, resolved.id)
			assertEquals(book.url, resolved.url)
			assertEquals(book.publicUrl, resolved.publicUrl)
			assertEquals(book.title, resolved.title)
			assertEquals(book.description, resolved.description)
			assertEquals(details.chapters, resolved.chapters)
		}
	}

	@Test
	fun frenchEditionOrderCreditsAndSearch() = runBlocking<Unit> {
		val parser = fixture()
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "Pepper et Carrot")).single()
		assertTrue(parser.getList(1, SortOrder.UPDATED, MangaListFilter()).isEmpty())
		assertTrue(parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "absent")).isEmpty())
		assertEquals("/fr/webcomics/index.html", book.url)
		assertEquals("https://www.peppercarrot.com/fr/webcomics/peppercarrot.html", book.publicUrl)
		val chapters = requireNotNull(parser.getDetails(book).chapters)
		assertEquals(listOf(1f, 2f), chapters.map { it.number })
		assertEquals("L'été", chapters.last().title)
		assertTrue(chapters.last().uploadDate > 0)
		val pages = parser.getPages(chapters.last())
		assertEquals(listOf("00.jpg", "01.gif"), pages.map { it.url.takeLast(6) })
		assertEquals(2, pages.map { it.id }.distinct().size)
		assertTrue(book.description.orEmpty().contains("CC BY 4.0"))
	}

	@Test
	fun catalogueRespectsContentTypeAndAuthorWithoutNetwork() = runBlocking<Unit> {
		val client = OkHttpClient.Builder().addInterceptor {
			error("Catalogue filtering must not contact the server")
		}.build()
		val parser = PepperCarrotFr(Context(client))
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		assertTrue(parser.filterCapabilities.isAuthorSearchSupported)
		assertEquals(book.id, parser.getList(0, SortOrder.UPDATED,
			MangaListFilter(author = "DAVID REVOY", types = setOf(ContentType.COMICS))).single().id)
		assertTrue(parser.getList(0, SortOrder.UPDATED,
			MangaListFilter(author = "autre auteur")).isEmpty())
		assertTrue(parser.getList(0, SortOrder.UPDATED,
			MangaListFilter(types = setOf(ContentType.BOOK))).isEmpty())
	}

	@Test
	fun catalogueRespectsLanguageStateAndKnownRatingWithoutNetwork() = runBlocking<Unit> {
		val client = OkHttpClient.Builder().addInterceptor {
			error("Local catalogue filtering must not contact the server")
		}.build()
		val parser = PepperCarrotFr(Context(client))
		val base = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		val matching = MangaListFilter(
			locale = java.util.Locale.forLanguageTag("fr-CI"),
			states = setOf(MangaState.ONGOING),
			contentRating = setOf(ContentRating.SAFE),
			query = "Pepper et Carrot",
		)
		assertEquals(base.id, parser.getList(0, SortOrder.UPDATED, matching).single().id)
		assertEquals(base.id, parser.getList(0, SortOrder.UPDATED,
			matching.copy(locale = java.util.Locale.ROOT)).single().id)
		assertTrue(parser.getList(0, SortOrder.UPDATED,
			matching.copy(locale = java.util.Locale.ENGLISH)).isEmpty())
		assertTrue(parser.getList(0, SortOrder.UPDATED,
			matching.copy(states = setOf(MangaState.FINISHED))).isEmpty())
		assertTrue(parser.getList(0, SortOrder.UPDATED,
			matching.copy(contentRating = setOf(ContentRating.SUGGESTIVE))).isEmpty())
		val options = parser.getFilterOptions()
		assertEquals(setOf(MangaState.ONGOING), options.availableStates)
		assertEquals(setOf(ContentRating.SAFE), options.availableContentRating)
		assertEquals(setOf(ContentType.COMICS), options.availableContentTypes)
		val tags = options.availableTags
		assertTrue(parser.filterCapabilities.isMultipleTagsSupported)
		assertTrue(parser.filterCapabilities.isTagsExclusionSupported)
		assertTrue(parser.filterCapabilities.isSearchWithFiltersSupported)
		assertEquals(base.id, parser.getList(0, SortOrder.UPDATED, matching.copy(tags = tags)).single().id)
		assertTrue(parser.getList(0, SortOrder.UPDATED,
			matching.copy(tagsExclude = tags.take(1).toSet())).isEmpty())
	}

	@Test
	fun incompleteEpisodeCannotBeSaved() {
		val parser = fixture(missing = true)
		assertThrows(org.koitharu.kotatsu.parsers.exception.ParseException::class.java) {
			runBlocking {
				val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
				parser.getPages(requireNotNull(parser.getDetails(book).chapters).last())
			}
		}
	}

	@Test
	@EnabledIfEnvironmentVariable(named = "YOMEA_LIVE_PEPPER", matches = "1")
	fun officialFrenchPages() = runBlocking<Unit> {
		val client = OkHttpClient.Builder()
			.connectTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
			.readTimeout(45, java.util.concurrent.TimeUnit.SECONDS)
			.followRedirects(false)
			.followSslRedirects(false)
			.addInterceptor { chain ->
				val url = chain.request().url
				check(url.isHttps && url.host == "www.peppercarrot.com" && url.port == 443) {
					"Unreviewed destination; stop the live test"
				}
				chain.proceed(chain.request())
			}
			.build()
		val parser = PepperCarrotFr(Context(client))
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		assertEquals(book.id, parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "David Revoy")).single().id)
		val chapters = requireNotNull(parser.getDetails(book).chapters)
		assertTrue(chapters.size >= 39, "French chapter count: " + chapters.size)
		assertTrue(chapters.first().title.orEmpty().contains("Potion"), "First French chapter title: " + chapters.first().title)
		fun readImage(url: String): Long {
			val request = Request.Builder().url(url).header("User-Agent", "Yomea/0.1.1 (French reader test)").build()
			check(request.url.host == "www.peppercarrot.com")
			return client.newCall(request).execute().use {
				check(it.isSuccessful) { "HTTP ${it.code} at $url" }
				val bytes = it.body!!.bytes()
				checkNotNull(ImageIO.read(bytes.inputStream())) { url }
				bytes.size.toLong()
			}
		}
		println("French chapters: ${chapters.size}, cover: ${readImage(requireNotNull(book.coverUrl))} bytes")
		for (chapter in chapters.take(2)) {
			val pages = parser.getPages(chapter)
			assertTrue(pages.size > 1)
			var size = 0L
			for (page in pages) size += readImage(parser.getPageUrl(page))
			println("${chapter.title}: ${pages.size} pages, $size bytes")
		}
	}

	internal class Context @JvmOverloads constructor(
		override val httpClient: OkHttpClient,
		private val onRenderedPage: (String) -> Unit = {},
	) : MangaLoaderContext() {
		override val parsers get() = org.koitharu.kotatsu.parsers.core.ParsersBundleImpl
		override val cookieJar = CookieJar.NO_COOKIES
		override fun getConfig(source: MangaSource) = SourceConfigMock()
		override fun getDefaultUserAgent() = "Yomea/0.1.1"
		@Deprecated("Test")
		override suspend fun evaluateJs(script: String): String? = null
		override suspend fun evaluateJs(baseUrl: String, script: String, timeout: Long): String? {
			onRenderedPage(baseUrl)
			return null
		}
		override fun redrawImageResponse(response: Response, redraw: (Bitmap) -> Bitmap) = response
		override fun createBitmap(width: Int, height: Int): Bitmap = error("Unexpected bitmap")
	}
}
