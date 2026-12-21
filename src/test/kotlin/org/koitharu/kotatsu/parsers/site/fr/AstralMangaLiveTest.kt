package org.koitharu.kotatsu.parsers.site.fr

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.madara.fr.AstralManga

class AstralMangaLiveTest {

    @Test
    fun catalogueAndDetails() {
        assumeTrue(System.getenv("YOMEA_LIVE_ASTRAL") == "1")

        runBlocking {
            val client = OkHttpClient.Builder().build()
            val parser = AstralManga(PepperCarrotFrTest.Context(client))
            val order = SortOrder.ALPHABETICAL
            val filter = MangaListFilter()

            val first = parser.getList(0, order, filter)
            val second = parser.getList(first.size, order, filter)
            val third = parser.getList(first.size + second.size, order, filter)

            check(first.isNotEmpty())
            check(second.isNotEmpty())
            check(third.isNotEmpty())

            val all = first + second + third

            println("ASTRAL PAGE1=${first.size}")
            println("ASTRAL PAGE2=${second.size}")
            println("ASTRAL PAGE3=${third.size}")
            println("ASTRAL UNIQUE=${all.distinctBy { it.id }.size}")

            check(all.distinctBy { it.id }.size == all.size)

            val options = parser.getFilterOptions()

            println("ASTRAL GENRES=${options.availableTags.size}")
            println("ASTRAL STATES=${options.availableStates}")
            println("ASTRAL TYPES=${options.availableContentTypes}")

            check(options.availableTags.isNotEmpty())

            for (sort in parser.availableSortOrders) {
                val result = parser.getList(0, sort, filter)
                println("ASTRAL SORT=$sort COUNT=${result.size}")
                check(result.isNotEmpty())
            }

            val action = options.availableTags.first {
                it.title.equals("Action", ignoreCase = true)
            }

            val included = parser.getList(
                0, order,
                MangaListFilter(tags = setOf(action))
            )

            val excluded = parser.getList(
                0, order,
                MangaListFilter(tagsExclude = setOf(action))
            )

            println("ASTRAL ACTION=${included.size}")
            println("ASTRAL EXCLUDED_ACTION=${excluded.size}")

            check(included.isNotEmpty())
            check(excluded.isNotEmpty())
            check(included.all { manga ->
                manga.tags.any {
                    it.title.equals("Action", ignoreCase = true)
                }
            })
            check(excluded.none { manga ->
                manga.tags.any {
                    it.title.equals("Action", ignoreCase = true)
                }
            })

            val search = parser.getList(
                0, order,
                MangaListFilter(query = "dragon")
            )

            println("ASTRAL SEARCH_DRAGON=${search.size}")
            check(search.isNotEmpty())

            for (query in listOf("Fading Vows", "Boukansha", "SSSuicide", "Dice")) {

                val results = parser.getList(
                    0, order,
                    MangaListFilter(query = query)
                )

                println("ASTRAL SEARCH=$query COUNT=${results.size}")

                val manga = results.firstOrNull {
                    it.title.contains(query, ignoreCase = true)
                } ?: error("Sample not found: $query")

                val details = parser.getDetails(manga)
                val chapters = details.chapters.orEmpty()

                println("ASTRAL TITLE=${details.title}")
                println("ASTRAL ID_STABLE=${manga.id == details.id}")
                println("ASTRAL COVER=${details.coverUrl}")
                println("ASTRAL AUTHORS=${details.authors}")
                println("ASTRAL STATE=${details.state}")
                println("ASTRAL CHAPTERS=${chapters.size}")
                println("ASTRAL DATED=${chapters.count { it.uploadDate > 0 }}")
                println("ASTRAL FIRST=${chapters.firstOrNull()?.number}")
                println("ASTRAL LAST=${chapters.lastOrNull()?.number}")

                check(manga.id == details.id)
                check(chapters.isNotEmpty())
                check(chapters.distinctBy { it.id }.size == chapters.size)
                check(chapters.none { it.title.orEmpty().endsWith(" - null") }) {
                    "Chapter title contains null: $query"
                }
                check(chapters.zipWithNext().all {
                    it.first.number <= it.second.number
                })
            }

            println("ASTRAL LIVE TEST COMPLETED")
        }
    }
}