package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.koitharu.kotatsu.parsers.MangaLoaderContextMock
import org.koitharu.kotatsu.parsers.core.ParsersBundleImpl
import org.koitharu.kotatsu.parsers.exception.ParseException
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.all.WebtoonsParser
import org.koitharu.kotatsu.parsers.site.hotcomics.fr.TooMicsFr
import org.koitharu.kotatsu.parsers.site.madara.fr.MangasOrigines
import org.koitharu.kotatsu.parsers.util.generateUid
import org.koitharu.kotatsu.parsers.util.newLinkResolver
import java.util.concurrent.TimeUnit

class FrenchSourcesTest {

    @Test
    fun mangaKawaiiSearchStopsWithoutExtraRequest() =
        kotlinx.coroutines.runBlocking {

            var requests = 0

            val parser = MangaKawaii(context {
                requests++
                """
                <a class="mk-card" href="/manga/test">
                    <img src="/cover.jpg" alt="Test">
                </a>
                """.trimIndent()
            })

            val order = parser.availableSortOrders.first()
            val filter = MangaListFilter(query = "test")

            val first = parser.getList(0, order, filter)
            val second = parser.getList(first.size, order, filter)

            check(first.size == 1)
            check(second.isEmpty())
            check(requests == 1) {
                "Unexpected additional search request"
            }
        }

    @Test
    fun lireScanSearchStopsAndResets() =
        kotlinx.coroutines.runBlocking {

            var requests = 0

            val parser = LireScan(context {
                requests++
                """
                <div class="bsx">
                    <a href="/manga/test-$requests/" title="Test $requests">
                        <img src="/cover.jpg" alt="Test">
                    </a>
                </div>
                """.trimIndent()
            })

            val order = parser.availableSortOrders.first()
            val firstFilter = MangaListFilter(query = "alpha")

            val first = parser.getList(0, order, firstFilter)

            check(first.size == 1)

            val end = parser.getList(
                first.size, order, firstFilter
            )

            check(end.isEmpty())
            check(requests == 1)

            val secondFilter = MangaListFilter(query = "beta")
            val second = parser.getList(0, order, secondFilter)

            check(second.size == 1)
            check(requests == 2)
            check(first.single().id != second.single().id)
        }


    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_SEARCH_PAGINATION",
        matches = "1"
    )
    fun frenchLiveSearchPagination() = kotlinx.coroutines.runBlocking {

        val client = okhttp3.OkHttpClient.Builder()
            .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(40, java.util.concurrent.TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                println("HTTP ${response.code} ${chain.request().url}")
                response
            }
            .build()

        val ctx = PepperCarrotFrTest.Context(client)

        val sources = listOf(
            MangaParserSource.MANGAKAWAII,
            MangaParserSource.LIRESCAN,
            MangaParserSource.POSEIDONSCANS
        )

        val failures = mutableListOf<String>()

        for (source in sources) {
            try {
                val parser = ctx.newParserInstance(source)
                val order = parser.availableSortOrders.first()

                val filter = MangaListFilter(
                    query = if (source == MangaParserSource.LIRESCAN) {
                        "manga"
                    } else {
                        "solo"
                    }
                )

                val first = parser.getList(0, order, filter)

                check(first.isNotEmpty()) {
                    "Recherche vide"
                }

                kotlinx.coroutines.delay(1500)

                val second = parser.getList(
                    first.size, order, filter
                )

                val firstIds = first.map { it.id }.toSet()
                val duplicates = second.count {
                    it.id in firstIds
                }

                println(
                    "$source : recherche ${filter.query}, " +
                    "page1=${first.size}, " +
                    "page2=${second.size}, " +
                    "doublons=$duplicates"
                )

                check(duplicates == 0) {
                    "Doublons dans la recherche : $duplicates"
                }

                when (source) {
                    MangaParserSource.MANGAKAWAII -> {
                        check(second.isEmpty()) {
                            "MangaKawaii: repeated search page"
                        }
                    }

                    MangaParserSource.LIRESCAN,
                    MangaParserSource.POSEIDONSCANS -> {
                        check(second.isNotEmpty()) {
                            "$source: missing second search page"
                        }
                    }

                    else -> Unit
                }

            } catch (e: Exception) {
                failures.add("$source : ${e.message}")
            }

            kotlinx.coroutines.delay(1500)
        }

        check(failures.isEmpty()) {
            failures.joinToString("\n")
        }
    }


    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(
        named = "YOMEA_LIVE_PAGINATION",
        matches = "1"
    )
    fun frenchLivePagination() = kotlinx.coroutines.runBlocking {
        val client = okhttp3.OkHttpClient.Builder()
            .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(40, java.util.concurrent.TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val response = chain.proceed(chain.request())
                println("HTTP ${response.code} ${chain.request().url}")
                response
            }
            .build()

        val ctx = PepperCarrotFrTest.Context(client)

        val sources = listOf(
            MangaParserSource.MANGAKAWAII,
            MangaParserSource.LIRESCAN,
            MangaParserSource.POSEIDONSCANS
        )

        val failures = mutableListOf<String>()

        for (source in sources) {
            try {
                val parser = ctx.newParserInstance(source)
                val order = parser.availableSortOrders.first()
                val filter = MangaListFilter()

                val first = parser.getList(0, order, filter)

                check(first.isNotEmpty()) {
                    "Premiere page vide"
                }

                kotlinx.coroutines.delay(1500)

                val second = parser.getList(
                    first.size, order, filter
                )

                val ids = first.map { it.id }.toSet()
                val duplicates = second.count { it.id in ids }

                println(
                    "$source : page1=${first.size}, " +
                    "page2=${second.size}, doublons=$duplicates"
                )

                check(second.isNotEmpty()) {
                    "Deuxieme page vide"
                }

                check(duplicates == 0) {
                    "Doublons entre les pages : $duplicates"
                }

            } catch (e: Exception) {
                failures.add("$source : ${e.message}")
                println("ECHEC $source : ${e.message}")
            }

            kotlinx.coroutines.delay(1500)
        }

        check(failures.isEmpty()) {
            failures.joinToString("\n")
        }
    }


    @Test
    fun poseidonChapterNumberFormatting() {
        val parser = PoseidonScans(context { "" })

        assertEquals("0", parser.formatChapterNumber(0f))
        assertEquals("1", parser.formatChapterNumber(1f))
        assertEquals("12", parser.formatChapterNumber(12f))
        assertEquals("12.5", parser.formatChapterNumber(12.5f))
        assertEquals("12.8", parser.formatChapterNumber(12.8f))
        assertEquals("13", parser.formatChapterNumber(13f))

        val numbers = listOf(12f, 12.5f, 12.8f, 13f)

        val urls = numbers.map {
            "/serie/test/chapter/${parser.formatChapterNumber(it)}"
        }

        assertEquals(4, urls.distinct().size)
        assertEquals(4, urls.map { parser.generateUid(it) }.distinct().size)

        assertEquals("/serie/test/chapter/12", urls.first())
    }


    @Test
    fun mangaKawaiiRejectsIncompleteReader() = runBlocking<Unit> {
        val parser = MangaKawaii(context {
            """<html><body>Reader unavailable</body></html>"""
        })

        val chapter = MangaChapter(
            1, null, 1f, 0, "/manga/test/1",
            null, 0, null, parser.source
        )

        // Since the pages are read from the page the site renders, an incomplete reader is a page with no pages
        assertThrows(org.koitharu.kotatsu.parsers.exception.ParseException::class.java) {
            runBlocking { parser.getPages(chapter) }
        }
    }

    @Test
    fun mangaKawaiiCatalogueRemovesDuplicates() = runBlocking<Unit> {
        val parser = MangaKawaii(context {
            """
            <a class="mk-card" href="/manga/test">
                <img src="/cover.jpg" alt="Test">
            </a>
            <a class="mk-card" href="/manga/test">
                <img src="/cover.jpg" alt="Test">
            </a>
            <a class="mk-card" href="/manga/other">
                <img src="/other.jpg" alt="Other">
            </a>
            """
        })

        val books = parser.getList(
            0, SortOrder.ALPHABETICAL, MangaListFilter()
        )

        assertEquals(2, books.size)
        assertEquals(2, books.map { it.id }.distinct().size)
        assertEquals(
            parser.generateUid("/manga/test"),
            books.first().id
        )
    }


    @Test
    fun lireScanPaginationKeepsStableIds() = runBlocking<Unit> {
        val routes = mutableListOf<String>()

        val parser = LireScan(context { path ->
            routes += path

            val numbers = when (path) {
                "/" -> 1..37
                "/page/2/" -> 38..57
                "/page/3/" -> 58..60
                "/page/4/" -> IntRange.EMPTY
                else -> error("Unexpected route $path")
            }

            numbers.joinToString("") { number ->
                """
                <div class="bsx">
                    <a href="/manga/test-$number/"
                       title="Test $number">
                        <img src="/cover-$number.jpg">
                    </a>
                </div>
                """
            }
        })

        val filter = MangaListFilter()

        val first = parser.getList(
            0, SortOrder.UPDATED, filter
        )

        val second = parser.getList(
            first.size, SortOrder.UPDATED, filter
        )

        val third = parser.getList(
            first.size + second.size,
            SortOrder.UPDATED, filter
        )

        val all = first + second + third

        assertEquals(37, first.size)
        assertEquals(20, second.size)
        assertEquals(3, third.size)
        assertEquals(60, all.size)
        assertEquals(60, all.map { it.id }.distinct().size)

        assertTrue(
            parser.getList(
                all.size, SortOrder.UPDATED, filter
            ).isEmpty()
        )

        assertEquals(
            listOf("/", "/page/2/", "/page/3/", "/page/4/"),
            routes
        )

        assertEquals(
            parser.generateUid("/manga/test-1/"),
            first.first().id
        )
    }


    @Test
    fun mangaDexRemainsMultilingual() = runBlocking<Unit> {

        val source = requireNotNull(
            ParsersBundleImpl.findSource("MANGADEX")
        )

        assertEquals("", source.locale)
        assertFalse(source.isBroken)
        assertTrue(source in ParsersBundleImpl.sources)

        val locales = listOf(
            null,
            java.util.Locale.FRENCH,
            java.util.Locale.ENGLISH,
            java.util.Locale.JAPANESE
        )

        for (locale in locales) {

            val calls =
                java.util.concurrent.atomic.AtomicInteger(0)

            val ctx = PepperCarrotFrTest.Context(
                OkHttpClient.Builder()
                    .addInterceptor { chain ->

                        val request = chain.request()
                        val url = request.url

                        assertEquals(
                            "api.mangadex.org",
                            url.host
                        )

                        assertEquals(
                            locale?.let {
                                listOf(it.language)
                            }.orEmpty(),
                            url.queryParameterValues(
                                "availableTranslatedLanguage[]"
                            )
                        )

                        calls.incrementAndGet()

                        Response.Builder()
                            .request(request)
                            .protocol(Protocol.HTTP_1_1)
                            .code(200)
                            .message("OK")
                            .body(
                                """{"result":"ok","data":[]}"""
                                    .toResponseBody(
                                        "application/json"
                                            .toMediaType()
                                    )
                            )
                            .build()
                    }.build()
            )

            val parser = ParsersBundleImpl.newParser(
                source, ctx
            )

            assertTrue(
                parser.getList(
                    0,
                    SortOrder.UPDATED,
                    MangaListFilter(
                        locale = locale,
                        contentRating = setOf(ContentRating.SAFE)
                    )
                ).isEmpty()
            )

            assertEquals(1, calls.get())
        }
    }

    @Test
    fun toomicsFrenchJsonSearchKeepsIdsAndFiltersResults() = runBlocking<Unit> {
        val ctx = context { path ->
            assertEquals("/fr/webtoon/get_search_data_v2", path)
            """{"searchResult":{"hits":{"hits":[
                {"_source":{
                    "toon_idx":5162,
                    "title":"Mon Petit Boloss",
                    "adult_yn":"N",
                    "icons":{"age18_yn":"N","end_yn":"Y"},
                    "author":{"writer":"AREM"},
                    "image":{"general_thumbnail":"https://example.org/cover.jpg"}
                }},
                {"_source":{
                    "toon_idx":5162,
                    "title":"Mon Petit Boloss",
                    "adult_yn":"N",
                    "icons":{"age18_yn":"N"}
                }},
                {"_source":{
                    "toon_idx":42,
                    "title":"Autre serie",
                    "adult_yn":"N",
                    "icons":{"age18_yn":"N"}
                }},
                {"_source":{
                    "toon_idx":99,
                    "title":"Restricted",
                    "adult_yn":"Y",
                    "icons":{"age18_yn":"Y"}
                }}
            ]}}}"""
        }

        val parser = TooMicsFr(ctx)

        val results = parser.getList(
            0, SortOrder.NEWEST,
            MangaListFilter(query = "test")
        )

        assertEquals(2, results.size)
        assertEquals(2, results.map { it.id }.distinct().size)

        val book = results.first()

        assertEquals("Mon Petit Boloss", book.title)
        assertEquals("/webtoon/episode/toon/5162", book.url)
        assertEquals(parser.generateUid(book.url), book.id)
        assertEquals(
            "https://toomics.com/fr/webtoon/episode/toon/5162",
            book.publicUrl
        )
        assertEquals(setOf("AREM"), book.authors)
        assertEquals(MangaState.FINISHED, book.state)
        assertEquals("https://example.org/cover.jpg", book.coverUrl)
        assertFalse(results.any { it.title == "Restricted" })
    }


	private val domains = mapOf(
		"MANGAKAWAII" to "www.mangakawaii.fr",
		"LIRESCAN" to "www.lire-manga.com",
		"ANIMESAMA" to "anime-sama.tv",
		"POSEIDONSCANS" to "poseidon-scans.net",
		"SCANMANGA" to "m.scan-manga.com",
		"HENTAISCANTRADVF" to "hentai-scantrad.org",
		"REVOLUTIONSCANTRAD" to "www.manganimeden.net",
		"JAPSCANSFR" to "www.japscan.foo",
		"MANGA_SCANTRAD" to "manga-scantrad.com",
		"MANGASORIGINES" to "mangaskai.com",
		"RIMUSCANS" to "rimucomics.com",
		"LELSCANVF" to "www.lelscanfr.com",
		"EPSILONSCAN" to "epsilonscan.to",
		"EPSILONSOFT" to "epsilonsoft.to",
	)

	@Test
	fun preservedRegistryNames() {
		for ((id, domain) in domains) {
			val source = requireNotNull(ParsersBundleImpl.findSource(id))
			assertEquals(domain, ParsersBundleImpl.newParser(source, MangaLoaderContextMock).domain)
			when (id) {
                "EPSILONSCAN" -> {
                    assertTrue(source.isBroken)
                    assertFalse(source in ParsersBundleImpl.sources)
                }
                "EPSILONSOFT" -> {
                    assertFalse(source.isBroken)
                    assertTrue(source in ParsersBundleImpl.sources)
                    assertEquals("fr", source.locale)
                }
            }
		}
	}

	private fun context(allowComics: Boolean = false, html: (String) -> String) = PepperCarrotFrTest.Context(
		OkHttpClient.Builder().addInterceptor { chain ->
			val request = chain.request()
			check(allowComics || !request.url.encodedPath.startsWith("/api/"))
			Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
				.body(html(request.url.encodedPath).toResponseBody("text/html; charset=utf-8".toMediaType())).build()
		}.build(),
	)

	@Test
	fun mangaKawaiiModernChapterMetadata() = runBlocking<Unit> {
    val parser = MangaKawaii(context { path ->
        when (path) {
            "/mangas" -> """
                <a class="mk-card" href="/manga/test">
                    <img src="/cover.jpg" alt="Test">
                </a>
            """
            "/manga/test" -> """
                <div class="ch-row" data-number="2">
                    <a class="ch-num" href="/manga/test/2">Ch. 2</a>
                    <p class="ch-title">Deux</p>
                </div>
                <div class="ch-row" data-number="1.5">
                    <a class="ch-num" href="/manga/test/1.5">Ch. 1.5</a>
                    <p class="ch-title">Bonus</p>
                </div>
                <div class="ch-row" data-number="1">
                    <a class="ch-num" href="/manga/test/1">Ch. 1</a>
                    <p class="ch-title">Un</p>
                </div>
                <div class="ch-row" data-number="1">
                    <a class="ch-num" href="/manga/test/1">Ch. 1</a>
                </div>
            """
            else -> error("Unexpected route $path")
        }
    })

    val book = parser.getList(
        0, SortOrder.ALPHABETICAL, MangaListFilter()
    ).single()

    val chapters = requireNotNull(parser.getDetails(book).chapters)

    assertEquals(listOf(1f, 1.5f, 2f), chapters.map { it.number })
    assertEquals(listOf("Un", "Bonus", "Deux"), chapters.map { it.title })
    assertEquals(3, chapters.map { it.id }.distinct().size)
    assertEquals(parser.generateUid("/manga/test/1"), chapters.first().id)
}

@Test
fun mangaKawaiiPreservesAlternativeTitles() = runBlocking<Unit> {
		val parser = MangaKawaii(context { path ->
			if (path == "/mangas") """<a class="mk-card" href="/manga/test"><img src="/cover.jpg" alt="Test"></a>"""
			else """<span itemprop="alternativeHeadline">Premier</span><span itemprop="alternativeHeadline">Second</span>"""
		})
		val book = parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter()).single()
		assertEquals(setOf("Premier", "Second"), parser.getDetails(book).altTitles)
	}

	@Test
	fun scanVfEmptyQueryLoadsLatestReleases() = runBlocking<Unit> {
		val parser = org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanVf(context { path ->
			assertEquals("/latest-release", path)
			"""<div class="manga-item"><h3><a href="/manga/test">Exemple</a></h3></div>"""
		})
		for (query in listOf(null, "", "  ")) {
			val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = query)).single()
			assertEquals(parser.generateUid("/manga/test"), book.id)
		}
	}

	@Test
	fun lelMangaRequiresPagesInsideTheReader() = runBlocking<Unit> {
		var images = """<img src="/a.jpg"><img src="/b.jpg">"""
		val parser = org.koitharu.kotatsu.parsers.site.mangareader.fr.LelManga(context {
			"""<img src="/banner.jpg"><div class="maincontent"><div id="readerarea">$images</div></div>"""
		})
		val chapter = MangaChapter(1, null, 1f, 0, "/test/1", null, 0, null, parser.source)
		assertEquals(listOf("/a.jpg", "/b.jpg"), parser.getPages(chapter).map { it.url })
		images = ""
		assertThrows(ParseException::class.java) { runBlocking { parser.getPages(chapter) } }
	}

    @Test
    fun mangAnimEDenKeepsCatalogueIdsAndNormalizesSavedUrls() =
        runBlocking<Unit> {

            val series = "/catalogue/series/13/"
            val chapterUrl = "/chapter/1/"

            val detailsHtml = """
                <h1 class="detail-title">Test</h1>
                <div id="chapters">
                    <a class="chapter-item" href="$chapterUrl">
                        <span class="chapter-date">
                            12 Dec 2026
                        </span>
                    </a>
                </div>
            """.trimIndent()

            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->

                    val request = chain.request()

                    assertEquals(
                        "www.manganimeden.net",
                        request.url.host
                    )

                    val html = when (
                        request.url.encodedPath
                    ) {

                        "/catalogue/" -> """
                            <a class="manga-card" href="$series">
                                <h3 class="manga-title">Test</h3>
                                <img class="manga-image"
                                     src="/cover.jpg">
                            </a>
                        """.trimIndent()

                        series -> detailsHtml

                        // Legacy URL compatibility, conditional
                        // on the server resolving that URL.
                        "/series/test" -> detailsHtml

                        else -> error(
                            "Unexpected route ${request.url.encodedPath}"
                        )
                    }

                    Response.Builder()
                        .request(request)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(
                            html.toResponseBody(
                                "text/html; charset=utf-8"
                                    .toMediaType()
                            )
                        )
                        .build()
                }.build()

            val parser =
                org.koitharu.kotatsu.parsers.site.mangareader.fr.RevolutionScantrad(
                    PepperCarrotFrTest.Context(client)
                )

            val book = parser.getList(
                0,
                SortOrder.ALPHABETICAL,
                MangaListFilter()
            ).single()

            assertEquals(series, book.url)
            assertEquals(
                parser.generateUid("/" + series),
                book.id
            )

            assertEquals(
                MangaParserSource.REVOLUTIONSCANTRAD,
                book.source
            )

            val legacyId =
                parser.generateUid("//series/test")

            val savedBooks = listOf(
                book,
                book.copy(url = "/" + series),
                book.copy(
                    id = legacyId,
                    url = "/series/test"
                ),
                book.copy(
                    id = legacyId,
                    url = "//series/test"
                )
            )

            for (saved in savedBooks) {

                val details = parser.getDetails(saved)

                assertEquals(saved.id, details.id)
                assertEquals(saved.url, details.url)

                val chapter =
                    requireNotNull(details.chapters).single()

                assertEquals(chapterUrl, chapter.url)
                assertEquals(1f, chapter.number)

                assertEquals(
                    parser.generateUid(chapterUrl),
                    chapter.id
                )

                assertTrue(chapter.uploadDate > 0)
            }
        }

	@Test
	fun webtoonsFrenchScheduleDistinguishesFridayFromFinished() = runBlocking<Unit> {
		var schedule = "TOUS LES VENDREDIS"
		val ctx = context(allowComics = true) { path ->
			when (path) {
				"/fr/ranking/popular", "/fr/search" -> """<ul class="webtoon_list"><li>
					<a href="/fr/drama/exemple/list?title_no=42"><span class="title">Exemple</span></a>
				</li></ul>"""
				"/fr/drama/exemple/list" -> """<h1 class="subj">Exemple</h1><p class="day_info">$schedule</p>"""
				"/api/v1/webtoon/42/episodes" -> """{"result":{"episodeList":[
					{"episodeNo":1,"viewerLink":"/fr/drama/exemple/1/viewer","exposureDateMillis":1000}
				]}}"""
				else -> error("Unexpected route $path")
			}
		}
		val parser = WebtoonsParser.French(ctx)
		val book = parser.getList(0, SortOrder.POPULARITY, MangaListFilter()).single()
		val search = parser.getList(0, SortOrder.POPULARITY, MangaListFilter(query = "Exemple")).single()
		assertEquals(book.id, search.id)
		val details = parser.getDetails(book)
		assertEquals(book.id, details.id)
		assertEquals(MangaState.ONGOING, details.state)
		assertEquals(1f, requireNotNull(details.chapters).single().number)
		schedule = "Terminé"
		assertEquals(MangaState.FINISHED, parser.getDetails(book).state)
		schedule = "FIN DE SAISON"
		assertNull(parser.getDetails(book).state)
		assertFalse(parser.source.isBroken)
		assertTrue(MangaParserSource.LINEWEBTOONS_FR.isBroken)
	}

	@Test
	fun toomicsFrenchRoutesKeepHistoricalIds() = runBlocking<Unit> {
		val ctx = context { path ->
			when (path) {
				// The phone layout renders the catalogue from this JSON (genre groups, duplicates across groups).
				"/fr/webtoon/get_ranking_genre" -> """{"code":"200","data":[
					[{"toon_idx":"42","display_title":"Exemple","img_path":"https://example.org/c.jpg","genre":"Romance","icon_nineteen":"","bIsFinish":true}],
					[{"toon_idx":"42","display_title":"Exemple","genre":"Romance","icon_nineteen":""},
					 {"toon_idx":"43","display_title":"Adulte","genre":"Drame","icon_nineteen":"Y"}]]}"""
				// Desktop markup still works through the base parser when no mobile episode links are present.
				"/fr/webtoon/episode/toon/42" -> """<ul><li class="normal_ep">
					<a href="/fr/webtoon/episode/1"><span class="coin-type1"></span></a>
				</li><li class="normal_ep"><a href="/fr/webtoon/episode/2">Autre</a></li></ul>"""
				"/fr/webtoon/get_search_data_v2" -> """{"searchResult":{"hits":{"hits":[]}}}"""
                "/fr/webtoon/episode/1" -> """<div id="load_image_1"><img src="/images/test.jpg"></div>"""
				else -> error("Unexpected route $path")
			}
		}
		val parser = TooMicsFr(ctx)
		assertEquals("toomics.com", parser.domain)
		assertTrue(parser.filterCapabilities.isSearchSupported)
		val book = parser.getList(0, SortOrder.NEWEST, MangaListFilter()).single()
		assertEquals("/webtoon/episode/toon/42", book.url)
		assertEquals(parser.generateUid(book.url), book.id)
		assertEquals("https://toomics.com/fr/webtoon/episode/toon/42", book.publicUrl)
		assertEquals(MangaState.FINISHED, book.state)
		assertEquals(book.publicUrl, parser.getDetails(book.copy(url = "/fr" + book.url)).publicUrl)
		assertEquals(book.publicUrl, parser.getDetails(book.copy(url = book.publicUrl)).publicUrl)
		assertTrue(parser.getList(0, SortOrder.NEWEST, MangaListFilter(query = "absent")).isEmpty())
		val details = parser.getDetails(book)
		assertEquals(book.url, details.url)
		assertEquals(book.id, details.id)
		val chapter = requireNotNull(details.chapters).single()
		assertEquals("/webtoon/episode/1", chapter.url)
		assertEquals(parser.generateUid(chapter.url), chapter.id)
		assertEquals("https://toomics.com/images/test.jpg", parser.getPageUrl(parser.getPages(chapter).single()))
		assertFalse(parser.source.isBroken)
		assertEquals(parser.source, ctx.newLinkResolver("https://toomics.com/fr/webtoon/series/42").getSource())
		for (path in listOf("/es/webtoon/series/42", "/")) {
			assertNotEquals(parser.source, ctx.newLinkResolver("https://toomics.com$path").getSource())
		}
	}

	@Test
	fun toomicsMobileEpisodesListOnlyFreelyReadable() = runBlocking<Unit> {
		val parser = TooMicsFr(context { path ->
			when (path) {
				"/fr/webtoon/episode/toon/4866" -> """<html><head>
					<meta property="og:title" content="Toomics - Arrête, Alice !">
					<meta property="og:image" content="https://example.org/og.jpg">
					<meta name="description" content="Alice est agaçante !"></head><body>
					<a href="javascript:;" onclick="Webtoon.chkec(this);location.href='/fr/webtoon/detail/code/96592/ep/2/toon/4866'" class="js-episode-link">
					  <div class="cell-caption"><strong class="title"> Deux </strong><small> Épisode 2 </small><time>26 Sept. 2019</time></div></a>
					<a href="javascript:;" onclick="Webtoon.chkec(this);location.href='/fr/webtoon/detail/code/96591/ep/1/toon/4866'" class="js-episode-link">
					  <div class="cell-caption"><strong class="title"> Un </strong><small> Épisode 1 </small><time>5 Sept. 2019</time></div></a>
					<a href="javascript:;" onclick="Webtoon.chkec(this);Base.popupForStat('modal-login', 'login', '/fr/webtoon/detail/code/96594/ep/4/toon/4866', 'N', 'B', '')" class="js-episode-link">
					  <div class="cell-caption"><strong class="title"> Quatre </strong><small> Épisode 4 </small></div></a>
					</body></html>"""
				else -> error("Unexpected route $path")
			}
		})
		val manga = Manga(
			id = parser.generateUid("/webtoon/episode/toon/4866"), title = "x", altTitles = emptySet(),
			url = "/webtoon/episode/toon/4866", publicUrl = "", rating = RATING_UNKNOWN, contentRating = null,
			coverUrl = null, tags = emptySet(), state = null, authors = emptySet(), source = parser.source,
		)
		val details = parser.getDetails(manga)
		assertEquals("Arrête, Alice !", details.title)
		assertEquals("/webtoon/episode/toon/4866", details.url)
		val chapters = requireNotNull(details.chapters)
		assertEquals(listOf(1f, 2f), chapters.map { it.number })
		assertEquals("/webtoon/detail/code/96591/ep/1/toon/4866", chapters.first().url)
		assertEquals(parser.generateUid(chapters.first().url), chapters.first().id)
		assertEquals("Un", chapters.first().title)
		assertTrue(chapters.all { it.uploadDate > 0 })
	}

	@Test
	fun furyoSearchUsesAlphabeticalCatalogueAndKeepsIds() = runBlocking<Unit> {
		val routes = mutableListOf<String>()
		val parser = FuryoSociety(context { path ->
			routes += path
			when (path) {
				"/mangas" -> """<div class="fs-card-container">
					<div class="grid-item-container"><a href="/a">A</a><div class="media-body">Été bleu</div></div>
					<div class="grid-item-container"><a href="/b">Hiver</a></div>
				</div>"""
				"/" -> """<div class="container-tight latest"><table><tr><th>Titre</th></tr>
					<tr><td><a href="/b">Hiver</a></td></tr></table></div>"""
				else -> error("Unexpected route $path")
			}
		})
		val all = parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter())
		assertEquals(listOf("Été bleu", "Hiver"), all.map { it.title })
		assertTrue(parser.filterCapabilities.isSearchSupported)
		val result = parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = " ÉTÉ "))
		assertEquals(all.first().id, result.single().id)
		assertTrue(parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "absent")).isEmpty())
		assertEquals(all.last().id, parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single().id)
		assertEquals(listOf("/mangas", "/mangas", "/mangas", "/"), routes)
		assertFalse(parser.source.isBroken)
	}

	@Test
	fun mangaMoinsApiKeepsHistoricalIds() = runBlocking<Unit> {
		// MangaMoins moved to a JSON API; ids must stay generateUid(prefix) and the old chapter URL form.
		val parser = MangaMoins(context(allowComics = true) { path ->
			when (path) {
				"/api/v1/mangas" -> """{"status":"success","total":3,"page":1,"limit":10,"data":[
					{"title":"One Piece","chapitre":"1202","slug":"OP1202","cover":"https://c/op.png","mangaSlug":"one_piece"},
					{"title":"Les Carnets de l&#039;Apothicaire","chapitre":"76.2","slug":"LCDL76.2","cover":"https://c/l.png","mangaSlug":"les_carnets_de_l_apothicaire"},
					{"title":"One Piece","chapitre":"1201","slug":"OP1201","cover":"https://c/op.png","mangaSlug":"one_piece"}]}"""
				"/api/v1/manga" -> """{"info":{"title":"One Piece","author":"Eiichiro Oda","status":"En cours","cover":"https://c/op.png","description":"Pirates"},
					"chapters":[{"slug":"OP1202","num":1202,"title":"Je veux vivre","time":1797533288},{"slug":"OP1201","num":1201,"title":"Shuri","time":1796327588}]}"""
				"/api/v1/scan" -> """{"slug":"OP1202","pageNumbers":3,"pagesBaseUrl":"https:\/\/mangamoinsScans.mangamoins.com\/abc\/","manga":"one_piece"}"""
				else -> error("Unexpected route $path")
			}
		})
		val all = parser.getList(0, SortOrder.UPDATED, MangaListFilter())
		assertEquals(listOf(parser.generateUid("OP"), parser.generateUid("LCDL")), all.map { it.id })
		assertEquals("Les Carnets de l'Apothicaire", all[1].title)
		val details = parser.getDetails(all.first())
		val chapters = details.chapters.orEmpty()
		assertEquals(listOf(1201f, 1202f), chapters.map { it.number })
		assertEquals(parser.generateUid("https://mangamoins.com/?scan=OP1202"), chapters.last().id)
		assertEquals(setOf("Eiichiro Oda"), details.authors)
		assertTrue(chapters.all { it.uploadDate > 0 })
		val pages = parser.getPages(chapters.last())
		assertEquals((1..3).map { "https://mangamoinsScans.mangamoins.com/abc/0$it.webp" }, pages.map { it.url })
		// A favourite saved with the old prefix url still resolves to its series.
		val legacy = all.first().copy(url = "OP")
		assertEquals("/manga/one_piece", parser.getDetails(legacy).url)
		assertTrue(parser.filterCapabilities.isSearchSupported)
		assertFalse(parser.source.isBroken)
	}

	@Test
	fun mangaDexFrenchMetadataAndAttributionContract() = runBlocking<Unit> {
		// Synthetic metadata only: no request is sent to a provider and no real chapters are fetched.
		val mangaId = "00000000-0000-4000-8000-000000000001"
		val chapterId = "00000000-0000-4000-8000-000000000002"
		val externalId = "00000000-0000-4000-8000-000000000003"
		val manga = """{"id":"$mangaId","type":"manga","attributes":{"title":{"fr":"Oeuvre de test"},"tags":[],"status":"completed","contentRating":"safe"},"relationships":[]}"""
		val feed = """{"result":"ok","total":2,"data":[
			{"id":"$chapterId","attributes":{"chapter":"1","volume":"1","translatedLanguage":"fr","title":"Chapitre de test","publishAt":"2026-01-01T00:00:00+00:00","externalUrl":null},
			"relationships":[{"type":"scanlation_group","attributes":{"name":"Equipe de test"}}]},
			{"id":"$externalId","attributes":{"externalUrl":"https://example.invalid/"},"relationships":[]}
		]}"""
		val requests = java.util.concurrent.atomic.AtomicInteger(0)
		val ctx = PepperCarrotFrTest.Context(OkHttpClient.Builder().addInterceptor { chain ->
			val request = chain.request()
			val url = request.url
			check(url.isHttps && url.host == "api.mangadex.org" && url.port == 443)
			requests.incrementAndGet()
			val body = when (url.encodedPath) {
				"/manga" -> {
					assertEquals(listOf("fr"), url.queryParameterValues("availableTranslatedLanguage[]"))
					assertTrue(url.queryParameterValues("originalLanguage[]").isEmpty())
					assertEquals(listOf("safe"), url.queryParameterValues("contentRating[]"))
					"""{"result":"ok","data":[$manga]}"""
				}
				"/manga/$mangaId" -> """{"result":"ok","data":$manga}"""
				"/manga/$mangaId/feed" -> feed
				else -> error("Unexpected request in synthetic metadata test")
			}
			Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
				.body(body.toResponseBody("application/json".toMediaType())).build()
		}.build())
		val source = requireNotNull(ParsersBundleImpl.findSource("MANGADEX"))
		val parser = ParsersBundleImpl.newParser(source, ctx)
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter(
			locale = java.util.Locale.FRENCH, contentRating = setOf(ContentRating.SAFE),
		)).single()
		assertEquals("Oeuvre de test", book.title)
		assertEquals(source, book.source)
		assertEquals(ContentRating.SAFE, book.contentRating)
		val details = parser.getDetails(book)
		assertEquals(book.id, details.id)
		val chapter = requireNotNull(details.chapters).single()
		assertEquals(chapterId, chapter.url)
		assertEquals("Equipe de test", chapter.scanlator)
		assertEquals(3, requests.get())
	}

	@Test
	fun originesBackupsStillFindTheirSeriesAndChapters() = runBlocking<Unit> {
		val parser = MangasOrigines(context { path ->
			when (path) {
				"/catalogue/" -> """<div><a class=cv><img src="/i/c.webp"></a><a class=ti href="/manga/test/">Test</a></div>"""
				"/manga/test/" -> """<h1>Test</h1><span class="compte">3 chapitres</span>
					<a href="/manga/test/chapitre-2/"></a><a href="/manga/test/chapitre-1/"></a>
					<a href="/manga/test/chapitre-1/"></a><a href="/manga/test/chapitre-3/" class="locked"></a>"""
				"/manga/test/chapitre-1/" -> """<img src="/i/cover.jpg"><img alt="Planche 1" src="/i/a.jpg">
					<img alt="Planche 2" src="data:image/gif;base64,abc" data-u="https://mangaskai.com/i/b.webp">"""
				else -> error(path)
			}
		})
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "test")).single()
		assertEquals(parser.generateUid("/oeuvre/test/"), book.id)
		assertEquals("https://mangaskai.com/i/c.webp", book.coverUrl)
		val details = parser.getDetails(book.copy(url = "/oeuvre/test/"))
		assertTrue(details.description.orEmpty().contains("2 des 3"))
		val chapters = requireNotNull(details.chapters)
		assertEquals(listOf(1f, 2f), chapters.map { it.number })
		assertEquals(parser.generateUid("/oeuvre/test/chapitre-1/"), chapters.first().id)
		val old = chapters.first().copy(url = "/oeuvre/test/chapitre-1/?style=list")
		assertEquals(listOf("a.jpg", "b.webp"), parser.getPages(old).map { it.url.substringAfterLast('/') })
	}

	@Test
	fun missingOrReservedPageCannotCompleteAChapter() {
		for (img in listOf("""<img alt="Planche 2" src="/i/b.jpg">""", """<img alt="Planche 1" src="/api/b.jpg">""")) {
			val parser = MangasOrigines(context { img })
			val chapter = MangaChapter(1, null, 1f, 0, "/manga/test/chapitre-1/", null, 0, null, parser.source)
			assertThrows(ParseException::class.java) { runBlocking { parser.getPages(chapter) } }
		}
	}

	@Test
	fun mangaScantradReadsPublishedImageAttributeWithoutChangingTheQuery() = runBlocking<Unit> {
		val ctx = context {
			"""<div class="main-col-inner"><div class="reading-content">
				<div class="page-break no-gaps"><img src="data:," data-mst-reader-src="https://stockage.manga-scantrad.com/a.jpg?x=1&amp;y=2"></div>
				<div class="page-break"><img src="/b.png"></div></div></div>"""
		}
		val parser = ParsersBundleImpl.newParser(requireNotNull(ParsersBundleImpl.findSource("MANGA_SCANTRAD")), ctx)
		val chapter = MangaChapter(1, null, 1f, 0, "/manga/test/1/", null, 0, null, parser.source)
		val pages = parser.getPages(chapter)
		assertEquals(listOf("https://stockage.manga-scantrad.com/a.jpg?x=1&y=2",
			"https://manga-scantrad.com/b.png"), pages.map { it.url })
		assertEquals(parser.generateUid("/a.jpg"), pages.first().id)
	}

	@Test
	fun pizzaReaderKeepsTheFirstAndLastPageAndSkipsUnavailableChapters() = runBlocking<Unit> {
		val ctx = context(allowComics = true) { path ->
			when (path) {
				"/api/comics" -> """{"comics":[{"url":"/comics/test","title":"Test","author":null,
					"adult":0,"rating":8.5,"alt_titles":["One","Two"],"status":null,"description":null}]}"""
				"/api/comics/test" -> """{"comic":{"genres":[],"chapters":[{"url":"/read/test/2","licensed":1},
					{"url":"/read/test/1","full_title":"One"},{"url":"/read/test/0","hidden":1}]}}"""
				"/api/read/test/1" -> """{"chapter":{"pages":["https://example.org/a.jpg","https://example.org/b.jpg"]}}"""
				else -> error(path)
			}
		}
		for (id in listOf("FMTEAM", "HNISCANTRAD")) {
			val parser = ParsersBundleImpl.newParser(requireNotNull(ParsersBundleImpl.findSource(id)), ctx)
			val book = parser.getList(0, SortOrder.ALPHABETICAL, MangaListFilter()).single()
			assertEquals(parser.generateUid("/api/comics/test"), book.id)
			assertEquals(setOf("One","Two"), book.altTitles)
			assertNull(book.description)
			val chapter = requireNotNull(parser.getDetails(book).chapters).single()
			assertEquals(listOf("a.jpg","b.jpg"), parser.getPages(chapter).map { it.url.substringAfterLast('/') })
		}
	}

	@Test
	fun scantradUnionDistinguishesAbandonedSeries() = runBlocking<Unit> {
		var status = "Abandonné"
		val parser = ScantradUnion(context { path ->
			if (path == "/manga/test/") """<div id="main"><span class="label label-primary">A</span>
				<span class="label label-primary">B</span><span class="label label-primary">$status</span></div>"""
			else """<div id="dernierschapitres"><div class="colonne"><a class="index-top4-a" href="/manga/test/"></a>
				<div class="carteinfos"><a href="/manga/test/">Test</a></div></div></div>"""
		})
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single()
		for ((label, expected) in mapOf("Abandonné" to MangaState.ABANDONED, "Abondonné" to MangaState.ABANDONED,
			"Terminé" to MangaState.FINISHED, "One Shot" to MangaState.FINISHED)) {
			status = label
			assertEquals(expected, parser.getDetails(book).state, label)
		}
	}

	@Test
	fun scantradUnionSearchDoesNotIncludeChapterText() = runBlocking<Unit> {
		val parser = ScantradUnion(context {
			"""<div id="dernierschapitres"><div class="colonne">
				<a class="index-top4-a" href="/manga/test/"></a>
				<div class="carteinfos"><a href="/manga/test/">Test</a><a href="/read/test/43">Ch. 43</a></div>
			</div></div>"""
		})
		assertEquals("Test", parser.getList(0, SortOrder.UPDATED, MangaListFilter()).single().title)
	}

	@Test
	fun lelScanUsesCardTitleWithoutChangingTheId() = runBlocking<Unit> {
		val href = "https://www.lelscanfr.com/manga/test"
		val parser = org.koitharu.kotatsu.parsers.site.fuzzydoodle.fr.LelScanVf(context {
			"""<div id="card-real"><a href="$href"><h3>Test</h3><h3>Test</h3></a></div>"""
		})
		val book = parser.getList(0, SortOrder.NEWEST, MangaListFilter()).single()
		assertEquals("Test", book.title)
		assertEquals(parser.generateUid(href), book.id)
	}

	@Test
	fun rimuUsesPublicLinksAndOmitsLockedChapters() = runBlocking<Unit> {
		val parser = RimuScans(context { path ->
			when (path) {
				"/" -> """<a href="/manga/test">Test</a><a href="/manga/test">Test</a>"""
				"/manga/test" -> """<script type="application/ld+json">{"@type":"ItemList","itemListElement":[
					{"url":"/read/test/1"},{"url":"/read/test/2.0"},{"url":"/read/test/3"}]}</script>
					<script>self.__next_f.push([1,"{\"chapters\":[{\"number\":2,\"type\":\"PREMIUM\"},{\"number\":2,\"status\":\"PUBLISHED\"},{\"number\":3,\"status\":\"PUBLISHED\"},{\"number\":3,\"status\":\"DRAFT\"}]}"])</script>"""
				"/read/test/1" -> """<img src="/uploads/mangas/test/chapters/1/01.webp">
					<script>self.__next_f.push([1,"{\"images\":[{\"order\":2,\"url\":\"/uploads/mangas/test/chapters/1/02.webp\"},{\"order\":1,\"url\":\"/uploads/mangas/test/chapters/1/01.webp\"}]}"])</script>"""
				else -> error(path)
			}
		})
		val book = parser.getList(0, SortOrder.UPDATED, MangaListFilter(query = "TEST")).single()
		val chapter = requireNotNull(parser.getDetails(book).chapters).single()
		assertEquals(1f, chapter.number)
		val pages = parser.getPages(chapter)
		assertEquals(2, pages.size)
		assertTrue(pages.first().url.contains("01.webp"))
		assertTrue(pages.last().url.contains("02.webp"))
		val partial = RimuScans(context { """<img src="/uploads/mangas/test/chapters/1/01.webp">""" })
		assertThrows(ParseException::class.java) { runBlocking { partial.getPages(chapter) } }
	}

	@Test
	fun frenchAuditRegistry() {
		val ids = requireNotNull(javaClass.getResourceAsStream("/audit-fr.txt")).bufferedReader().use { it.readLines() }
		assertEquals(108, ids.distinct().size)
		for (id in ids) {
			val source = requireNotNull(ParsersBundleImpl.findSource(id)) { id }
			assertEquals(id, source.name)
			assertTrue(ParsersBundleImpl.newParser(source, MangaLoaderContextMock).domain.isNotBlank(), id)
		}
	}

	@Test
	@EnabledIfEnvironmentVariable(named = "YOMEA_LIVE_METADATA", matches = "1")
	fun publicCataloguesOnly() = runBlocking<Unit> {
		val context = PepperCarrotFrTest.Context(OkHttpClient.Builder()
			.connectTimeout(20, TimeUnit.SECONDS).readTimeout(35, TimeUnit.SECONDS)
			.followRedirects(true).followSslRedirects(false).addNetworkInterceptor { chain ->
				val url = chain.request().url
				check(url.isHttps && url.host in domains.values && !url.encodedPath.startsWith("/api/"))
				val response = chain.proceed(chain.request())
                                println("HTTP ${response.code} ${response.request.url}")
                                println("Content-Type: ${response.header("Content-Type")}")
                                println("Bytes: ${response.peekBody(2097152L).bytes().size}")
                                response
			}.build())
		val errors = mutableListOf<String>()
		for (name in domains.keys.take(4)) {
			val parser = ParsersBundleImpl.newParser(requireNotNull(ParsersBundleImpl.findSource(name)), context)
			try {
				val order = parser.availableSortOrders.first()
				val catalog = parser.getList(0, order, MangaListFilter())
				println("$name raw catalogue size: ${catalog.size}")
                                val book = catalog.firstOrNull { it.title.isNotBlank() }
                                    ?: error("Catalogue vide ou sans titre valide")
				println("$name catalogue ${catalog.size}")
				val results = parser.getList(0, order, MangaListFilter(query = book.title))
				println("$name search ${results.size}, same id ${results.any { it.id == book.id }}")
				check(results.any { it.id == book.id }) { "RECHERCHE: titre=${book.title}, id=${book.id}, resultats=${results.size}, titres=${results.take(5).map { it.title }}" }
				val chapters = requireNotNull(parser.getDetails(book).chapters) { "CHAPITRES: valeur null pour ${book.title}" }
				println("$name chapters ${chapters.size}")
				check(chapters.isNotEmpty()) { "CHAPITRES: liste vide pour ${book.title}, URL=${book.publicUrl}" }
			} catch (e: Exception) {
				errors += "$name ${e.javaClass.simpleName} ${e.message?.take(150)}"
			}
		}
		assertTrue(errors.isEmpty(), errors.joinToString("\n"))
	}

    @Test
    fun toomicsFrenchPaginationSkipsFilteredPages() = runBlocking<Unit> {
        val requests = mutableListOf<Int>()

        val ctx = PepperCarrotFrTest.Context(
            okhttp3.OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request()
                    check(request.url.encodedPath ==
                        "/fr/webtoon/get_search_data_v2")

                    val page = requireNotNull(
                        request.url.queryParameter("page")
                    ).toInt()

                    requests.add(page)

                    val ids = when (page) {
                        1 -> 1..20
                        2 -> 21..40
                        3 -> 41..45
                        else -> IntRange.EMPTY
                    }

                    val hits = org.json.JSONArray()

                    for (id in ids) {
                        val item = org.json.JSONObject()
                            .put("toon_idx", id)
                            .put("title", "Serie $id")
                            .put("adult_yn", if (page == 1) "Y" else "N")
                            .put("icons", org.json.JSONObject()
                                .put("age18_yn", if (page == 1) "Y" else "N"))

                        hits.put(org.json.JSONObject()
                            .put("_source", item))
                    }

                    val json = org.json.JSONObject()
                        .put("searchResult", org.json.JSONObject()
                            .put("hits", org.json.JSONObject()
                                .put("hits", hits)))

                    okhttp3.Response.Builder()
                        .request(request)
                        .protocol(okhttp3.Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(okhttp3.ResponseBody.create(
                            null, json.toString()
                        ))
                        .build()
                }
                .build()
        )

        val parser = TooMicsFr(ctx)
        val filter = MangaListFilter(query = "Serie")

        val first = parser.getList(0, SortOrder.NEWEST, filter)
        val second = parser.getList(20, SortOrder.NEWEST, filter)

        assertEquals(20, first.size)
        assertEquals(5, second.size)
        assertEquals("Serie 21", first.first().title)
        assertEquals("Serie 45", second.last().title)
        assertEquals(25, (first + second).map { it.id }.distinct().size)
        assertEquals(listOf(1, 2, 3), requests)
    }
}
