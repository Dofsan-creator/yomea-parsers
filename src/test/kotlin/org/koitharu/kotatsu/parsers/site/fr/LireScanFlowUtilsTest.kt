package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.test.runTest
import okhttp3.CookieJar
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.SourceConfigMock
import org.koitharu.kotatsu.parsers.bitmap.Bitmap
import org.koitharu.kotatsu.parsers.model.MangaListFilter
import org.koitharu.kotatsu.parsers.model.MangaSource
import org.koitharu.kotatsu.parsers.model.SortOrder

internal class LireScanFlowUtilsTest {
	@Test
	fun catalogueSearchDetailsAndPages() = runTest {
		val context = TestContext { path ->
			when (path) {
				"/" -> """<div class="bs"><div class="bsx">
					<a href="/manga/work/" title="Orbite"><img src="/cover.jpg"></a>
					</div></div>"""
				"/manga/work/" -> """<ul class="pmovie__list"><li>Genre: Aventure</li><li>Status: En cours</li>
					<li><div class="chapter"><a href="/chapter">Orbite 1</a><p>01-12-2026</p></div></li></ul>"""
				"/chapter" -> """<script>const manga = {chapter1: ["https://images.example/1.png", "https://images.example/2.png"]};</script>"""
				else -> error("Unexpected path $path")
			}
		}
		val parser = LireScan(context)
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		assertEquals("Orbite", book.title)
		val found = parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "Orbite")).single()
		assertEquals(book.id, found.id)
		val chapter = requireNotNull(parser.getDetails(found).chapters).single()
		assertEquals("Orbite 1", chapter.title)
		val pages = parser.getPages(chapter)
		assertEquals(2, pages.size)
		assertEquals("https://images.example/1.png", parser.getPageUrl(pages.first()))
		assertTrue(pages.first().id != pages.last().id)
	}

	@Test
    fun modernMetadataKeepsStableIds() = runTest {
        val context = TestContext { path ->
            when (path) {
                "/" -> """
                    <div class="bsx">
                        <a href="/manga/work/" title="Orbite">
                            <img src="/cover.jpg">
                        </a>
                    </div>
                """

                "/manga/" -> """
                    <form class="filters">
                        <li>
                            <input name="genre[]" value="3">
                            <label>Action</label>
                        </li>
                        <li>
                            <input name="genre[]" value="43">
                            <label>Romance</label>
                        </li>
                    </form>
                """

                "/manga/work/" -> """
                    <div class="imptdt">Status<i>Completed</i></div>
                    <div class="mgen">
                        <a rel="tag" href="/genres/action/">Action</a>
                        <a rel="tag" href="/genres/romance/">Romance</a>
                    </div>

                    <div class="entry-content" itemprop="description">
                        <p>Une histoire &eacute;tonnante.</p>
                        <h2>FAQ - Orbite</h2>
                        <p>Question inutile.</p>
                    </div>

                    <span itemprop="author">Lire-Manga</span>

                    <ul id="chapterlist">
                        <li data-num="2">
                            <div class="eph-num">
                                <a href="/chapter-2/">
                                    <span class="chapternum">Chapitre 2</span>
                                </a>
                            </div>
                        </li>
                        <li data-num="1.5">
                            <div class="eph-num">
                                <a href="/chapter-15/">
                                    <span class="chapternum">Chapitre 1.5</span>
                                </a>
                            </div>
                        </li>
                    </ul>
                """

                else -> error("Unexpected path $path")
            }
        }

        val parser = LireScan(context)

        val manga = parser.getList(
            0, SortOrder.UPDATED, MangaListFilter()
        ).single()

        val options = parser.getFilterOptions()
        val details = parser.getDetails(manga)

        assertEquals(manga.id, details.id)

        assertEquals(
            setOf("3", "43"),
            details.tags.map { it.key }.toSet()
        )

        assertTrue(details.tags.all {
            it in options.availableTags
        })

        assertEquals(
            org.koitharu.kotatsu.parsers.model.MangaState.FINISHED,
            details.state
        )

        val description = requireNotNull(details.description)

        assertTrue(
            org.jsoup.Jsoup.parse(description).text()
                .contains("Une histoire \u00e9tonnante.")
        )

        assertTrue(!description.contains("FAQ"))
        assertTrue(!description.contains("Question inutile"))
        assertTrue(details.authors.none { it == "Lire-Manga" })

        val chapters = requireNotNull(details.chapters)

        assertEquals(
            listOf(1.5f, 2f),
            chapters.map { it.number }
        )

        assertEquals(2, chapters.map { it.id }.distinct().size)
    }

    @Test
    fun rejectsUnsupportedMultipleFilters() = runTest {
        val parser = LireScan(
            TestContext { error("Unexpected HTTP request") }
        )

        val statusFilter = MangaListFilter(
            states = setOf(
                org.koitharu.kotatsu.parsers.model.MangaState.ONGOING,
                org.koitharu.kotatsu.parsers.model.MangaState.FINISHED
            )
        )

        val typeFilter = MangaListFilter(
            types = setOf(
                org.koitharu.kotatsu.parsers.model.ContentType.MANGA,
                org.koitharu.kotatsu.parsers.model.ContentType.MANHWA
            )
        )

        for (filter in listOf(statusFilter, typeFilter)) {
            val result = runCatching {
                parser.getList(0, SortOrder.UPDATED, filter)
            }

            assertTrue(
                result.exceptionOrNull() is IllegalArgumentException
            )
        }
    }

private class TestContext(
		private val responder: (path: String) -> String,
	) : MangaLoaderContext() {
		override val parsers: org.koitharu.kotatsu.parsers.ParsersBundle
			get() = org.koitharu.kotatsu.parsers.core.ParsersBundleImpl

		override val cookieJar: CookieJar = CookieJar.NO_COOKIES
		override val httpClient: OkHttpClient = OkHttpClient.Builder()
			.addInterceptor { chain ->
				val req = chain.request()
				Response.Builder()
					.request(req)
					.protocol(Protocol.HTTP_1_1)
					.code(200)
					.message("OK")
					.body(responder(req.url.encodedPath).toResponseBody("text/html; charset=utf-8".toMediaType()))
					.build()
			}
			.build()

		override fun getConfig(source: MangaSource) = SourceConfigMock()
		override fun getDefaultUserAgent(): String = "TestAgent/1.0"
		@Deprecated("Test")
		override suspend fun evaluateJs(script: String): String? = null
		override suspend fun evaluateJs(baseUrl: String, script: String, timeout: Long): String? = null
		override fun redrawImageResponse(response: Response, redraw: (Bitmap) -> Bitmap): Response = response
		override fun createBitmap(width: Int, height: Int): Bitmap = throw UnsupportedOperationException()
	}
}
