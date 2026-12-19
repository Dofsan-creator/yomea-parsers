package org.koitharu.kotatsu.parsers.site.fr

import org.jsoup.Jsoup
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanMangaCatalogue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

internal class ScanMangaCatalogueTest {

    private val engine = ScanMangaCatalogue()

    private fun row(
        id: Int,
        title: String,
        status: String = "En cours",
    ): String = """
        <div class="texte_lettre">
          <div class="texte_manga">
            <a class="texte_manga"
               href="/$id/Test.html">
              <span class="hover_text_manga"
                    rel="$id">
                $title
                <span class="info_update">
                  Mise a jour
                </span>
              </span>
            </a>
          </div>
          <div class="texte_genre">
            <span>Shonen</span>
          </div>
          <div class="texte_statut">
            <span>$status</span>
          </div>
        </div>
    """.trimIndent()

    @Test
    fun extractsCatalogue() {
        val entry = engine.parse(row(100, "Test Manga"))
            .single()

        assertEquals("100", entry.id)
        assertEquals("Test Manga", entry.title)
        assertEquals("Shonen", entry.genre)
        assertEquals("En cours", entry.status)
    }

    @Test
    fun removesDuplicates() {
        val html = row(100, "Alpha") +
            row(100, "Alpha")

        assertEquals(1, engine.parse(html).size)
    }

    @Test
    fun supportsLocalSearch() {
        val entries = engine.parse(
            row(100, "Alpha") +
            row(101, "Beta")
        )

        val result = entries.filter {
            it.title.contains("beta", true)
        }

        assertEquals("101", result.single().id)
    }

    @Test
    fun supportsLocalPagination() {
        val entries = engine.parse(
            (1..75).joinToString("") {
                row(it, "Manga $it")
            }
        )

        assertEquals(75, entries.size)
        assertEquals(30, entries.take(30).size)
        assertEquals(30, entries.drop(30).take(30).size)
        assertEquals(15, entries.drop(60).take(30).size)
        assertTrue(entries.drop(90).isEmpty())
    }

    @Test
    fun supportsStatusFilter() {
        val entries = engine.parse(
            row(100, "Alpha") +
            row(101, "Beta", "Termine")
        )

        assertEquals(
            "100",
            entries.filter {
                it.status == "En cours"
            }.single().id
        )
    }

    @Test
    fun rejectsInvalidEntries() {
        assertTrue(
            engine.parse("<div class='texte_lettre'></div>")
                .isEmpty()
        )
    }

    @Test
    fun extractsRealCatalogue() {
        val fixture = ScanMangaFixtures.catalogue

        assertTrue(
            fixture.isFile,
            "Catalogue HTML introuvable"
        )

        val document = Jsoup.parse(
            fixture,
            null,
            "https://www.scan-manga.com"
        )

        println("ENCODAGE: ${document.charset()}")

        val html = document

        val entries = engine.parseDocument(html)

        println("CATALOGUE TOTAL: ${entries.size}")

        println(
            "IDENTIFIANTS UNIQUES: " +
            entries.map { it.id }.distinct().size
        )

        println(
            "GENRES: " +
            entries.map { it.genre }.distinct()
        )

        println(
            "STATUTS: " +
            entries.map { it.status }.distinct()
        )

        entries.take(10).forEach {
            println("${it.id} | ${it.title}")
        }

        assertTrue(entries.size >= 30)

        assertEquals(
            entries.size,
            entries.map { it.id }.distinct().size
        )

        assertTrue(entries.all {
            it.title.isNotBlank()
        })
    }

    @Test
    fun validatesRealPagination() {
        val fixture = ScanMangaFixtures.catalogue

        assertTrue(fixture.isFile)

        val document = Jsoup.parse(
            fixture,
            null,
            "https://www.scan-manga.com"
        )

        val entries = engine.parseDocument(document)

        assertTrue(entries.size >= 30)

        val pages = entries.chunked(30)

        assertEquals(entries.size, pages.flatten().size)

        assertEquals(
            entries.size,
            pages.flatten().map { it.id }.distinct().size
        )

        assertTrue(pages.dropLast(1).all {
            it.size == 30
        })

        println("TOTAL: ${entries.size}")
        println("PAGES: ${pages.size}")
        println("DERNIERE PAGE: ${pages.last().size}")

        val search = entries.filter {
            it.title.contains("Colorist", true)
        }

        println("RECHERCHE COLORIST: ${search.size}")

        search.take(5).forEach {
            println("${it.id} | ${it.title}")
        }

        assertTrue(search.any { it.id == "16296" })

        val statuses = entries.groupingBy {
            it.status
        }.eachCount()

        println("STATUTS: $statuses")

        assertFalse(entries.any {
            it.status.contains('\u00C3')
        })
    }

    @Test
    fun validatesAdvancedFilters() {
        val document = Jsoup.parse(
            ScanMangaFixtures.catalogue,
            null,
            "https://www.scan-manga.com"
        )

        val entries = engine.parseDocument(document)

        val finished = "Termin\u00E9"

        assertEquals(
            4720,
            entries.count { it.status == finished }
        )

        val ongoing = engine.filterEntries(
            entries,
            status = "En cours"
        )

        assertEquals(2160, ongoing.size)

        val shonen = engine.filterEntries(
            entries,
            include = setOf("Shonen"),
            status = "En cours"
        )

        assertTrue(shonen.isNotEmpty())

        assertTrue(shonen.all {
            it.genre == "Shonen" &&
                it.status == "En cours"
        })

        val excluded = engine.filterEntries(
            entries,
            exclude = setOf("Shonen")
        )

        assertTrue(excluded.isNotEmpty())
        assertTrue(excluded.none {
            it.genre == "Shonen"
        })

        val ascending = engine.filterEntries(entries)
        val descending = engine.filterEntries(
            entries,
            descending = true
        )

        assertEquals(
            ascending.reversed(),
            descending
        )

        assertEquals(
            "16296",
            engine.filterEntries(
                entries,
                query = "COLORIST"
            ).single().id
        )

        assertEquals(
            engine.normalize("Ecole"),
            engine.normalize("\u00C9cole")
        )

        println("ENCODAGE STATUT: OK")
        println("EN COURS: ${ongoing.size}")
        println("SHONEN EN COURS: ${shonen.size}")
        println("HORS SHONEN: ${excluded.size}")
        println("TRI ALPHABETIQUE: OK")
        println("RECHERCHE NORMALISEE: OK")
    }

    @Test
    fun reusesCachedCatalogue() =
        kotlinx.coroutines.runBlocking<Unit> {
            val cache = ScanMangaCatalogue()
            var requests = 0

            val first = cache.catalogue {
                requests++
                Jsoup.parse(
                    row(100, "Alpha"),
                    "https://www.scan-manga.com"
                )
            }

            val second = cache.catalogue {
                requests++
                error("Cache was not reused")
            }

            assertEquals(1, requests)
            assertEquals(first, second)
        }

    @Test
    fun rejectsEmptyCatalogueWithoutCaching() =
        kotlinx.coroutines.runBlocking<Unit> {
            val cache = ScanMangaCatalogue()

            val failure = runCatching {
                cache.catalogue {
                    Jsoup.parse("<html></html>")
                }
            }

            assertTrue(failure.isFailure)

            val recovered = cache.catalogue {
                Jsoup.parse(
                    row(100, "Alpha"),
                    "https://www.scan-manga.com"
                )
            }

            assertEquals(1, recovered.size)
        }
}