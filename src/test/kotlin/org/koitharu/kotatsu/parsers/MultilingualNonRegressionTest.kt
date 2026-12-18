package org.koitharu.kotatsu.parsers

import org.koitharu.kotatsu.parsers.core.ParsersBundleImpl
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue

class MultilingualNonRegressionTest {

    @Test
    fun preservesNonFrenchSources() {
        val expected = MangaParserSource.entries
            .filter { it.locale != "fr" }
            .map { it.name }
            .toSet()

        val actual = ParsersBundleImpl.catalogue
            .filter { it.locale != "fr" }
            .map { it.name }
            .toSet()

        val missing = expected - actual
        val unexpected = actual - expected

        assertTrue(missing.isEmpty(), "Missing sources: $missing")
        assertTrue(unexpected.isEmpty(), "Unexpected sources: $unexpected")
        assertEquals(expected, actual)

        println("NON-FRENCH SOURCES PRESERVED: ${actual.size}")
    }

    @Test
    fun preservesSourceCountsByLanguage() {
        val expected = MangaParserSource.entries
            .filter { it.locale != "fr" }
            .groupingBy { it.locale ?: "multilingual" }
            .eachCount()

        val actual = ParsersBundleImpl.catalogue
            .filter { it.locale != "fr" }
            .groupingBy { it.locale ?: "multilingual" }
            .eachCount()

        assertEquals(expected, actual)

        actual.toSortedMap().forEach { (language, count) ->
            println("$language : $count")
        }
    }

    @Test
    fun preservesHistoricalRegistry() {
        val expected = requireNotNull(
            javaClass.getResourceAsStream("/multilingual-baseline.tsv")
        ).bufferedReader().use { reader ->
            reader.readLines().filter { it.isNotBlank() }.toSet()
        }

        val actual = ParsersBundleImpl.catalogue
            .filter { it.locale != "fr" }
            .map {
                "${it.name}\t${it.locale.orEmpty()}\t${it.isBroken}"
            }
            .toSet()

        assertEquals(1275, expected.size)

        val missing = expected - actual
        val added = actual - expected

        assertTrue(
            missing.isEmpty() && added.isEmpty(),
            "Historical differences: missing=$missing; added=$added"
        )

        assertEquals(expected, actual)

        println("HISTORICAL REGISTRY VERIFIED: ${actual.size}")
    }
}