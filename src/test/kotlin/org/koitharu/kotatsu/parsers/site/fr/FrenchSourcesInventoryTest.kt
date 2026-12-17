package org.koitharu.kotatsu.parsers.site.fr

import org.junit.jupiter.api.Assertions.assertEquals
import okhttp3.OkHttpClient
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.core.ParsersBundleImpl
import java.io.File
import java.util.Locale

/** Offline inventory from the generated registry, not a count of Kotlin files or live checks. */
class FrenchSourcesInventoryTest {
    @Test
    fun retiredFrenchSourcesAreHiddenAndKeepTheirHistoricalIds() {
        val bundle = ParsersBundleImpl
        val retired = requireNotNull(javaClass.getResourceAsStream("/audit-fr-retired.txt"))
            .bufferedReader().useLines { lines -> lines.map { it.trim() }.filter { it.isNotEmpty() }.toList() }
        assertEquals(64, retired.size)
        assertEquals(retired.size, retired.distinct().size)
        for (id in retired) {
            val source = requireNotNull(bundle.findSource(id)) { "Historical source lost: $id" }
            assertEquals("fr", source.locale, id)
            assertTrue(source.isBroken, "Retired source must not appear in the working catalogue: $id")
            assertTrue(bundle.sources.contains(source), "Historical source must stay in the registry: $id")
        }
    }

    /**
     * Snapshot of the reviewed French catalogue. A deliberate addition or a reviewed
     * activation/retirement must update this contract, rather than silently changing
     * what Yomea will consider a working French source.
     */
    @Test
    fun reviewedFrenchCatalogueKeepsLanguageAndAvailability() {
        val bundle = ParsersBundleImpl
        fun readIds(path: String): Set<String> {
            val ids = requireNotNull(javaClass.getResourceAsStream(path))
                .bufferedReader().useLines { lines -> lines.map { it.trim() }.filter { it.isNotEmpty() }.toList() }
            assertEquals(ids.size, ids.distinct().size, path)
            return ids.toSet()
        }
        val expectedFrench = readIds("/audit-fr.txt") + setOf("PEPPER_CARROT_FR", "WIKISOURCE_FR")
        val retired = readIds("/audit-fr-retired.txt")
        val waitingForReview = setOf(
            "ANIMESAMA", "BLUESOLO", "SCANMANGA", "JAPSCANSFR",
            "POSEIDONSCANS", "REVOLUTIONSCANTRAD", "LIRESCAN",
            "BENTOMANGA", "LEGACY_SCANS", "LINEWEBTOONS_FR",
            "ASTRALMANGA", "EPSILONSOFT", "NINEMANGA_FR", "EPSILONSCAN",
        )
        assertEquals(110, expectedFrench.size)
        assertEquals(64, retired.size)
        assertEquals(14, waitingForReview.size)
        assertTrue(retired.intersect(waitingForReview).isEmpty())
        assertTrue(expectedFrench.containsAll(retired + waitingForReview))

        val french = bundle.sources.filter { it.locale.lowercase(Locale.ROOT).split('-', '_').first() == "fr" }
        assertEquals(expectedFrench, french.map { it.name }.toSet(), "French registry changed")
        val expectedBlocked = retired + waitingForReview
        assertEquals(expectedBlocked, french.filter { it.isBroken }.map { it.name }.toSet(),
            "French source eligibility changed without an audit decision")
        val expectedWorking = expectedFrench - expectedBlocked
        assertEquals(32, expectedWorking.size)
        assertEquals(expectedWorking, french.filterNot { it.isBroken }.map { it.name }.toSet())
        // Catalogue language is registry metadata, not the locale used to parse dates.
        for (id in listOf("LELMANGA", "SCANVF", "JAPSCANSFR", "SCANMANGA")) {
            assertEquals("fr", requireNotNull(bundle.findSource(id)).locale, id)
        }
    }

    @Test
    fun exportRegistryAndFrenchAuditQueue() {
        val bundle = ParsersBundleImpl
        val historical = requireNotNull(javaClass.getResourceAsStream("/audit-fr.txt"))
            .bufferedReader().useLines { lines -> lines.map { it.trim() }.filter { it.isNotEmpty() }.toSet() }
        val all = bundle.sources.sortedBy { it.name }
        assertEquals(all.size, all.map { it.name }.distinct().size)
        assertTrue(historical.all { bundle.findSource(it) != null }, "Historical identifiers must survive")
        fun isFrench(locale: String): Boolean = locale.lowercase(Locale.ROOT).split('-', '_').first() == "fr"
        val french = all.filter { isFrench(it.locale) }
        val queue = all.filter { isFrench(it.locale) || it.name in historical }
        assertTrue(french.isNotEmpty())
        val dir = File("build/reports/yomea-sources")
        check(dir.isDirectory || dir.mkdirs())
        fun csv(value: String): String {
            val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'" + value else value
            return "\"" + safe.replace("\"", "\"\"") + "\""
        }
        fun writeInventory(file: String, sources: List<org.koitharu.kotatsu.parsers.model.ParserMangaSource>) {
            File(dir, file).bufferedWriter(Charsets.UTF_8).use { out ->
                out.appendLine("id,title,locale,content_type,registry_broken,historical_fr,live_status")
                for (source in sources) {
                    out.appendLine(listOf(source.name, source.title, source.locale, source.contentType.name,
                        source.isBroken.toString(), (source.name in historical).toString(), "NOT_TESTED")
                        .joinToString(",") { csv(it) })
                }
            }
        }
        writeInventory("registry.csv", all)
        writeInventory("french-audit.csv", queue)
        // Never contact a provider just to list its configured host.
        val offline = PepperCarrotFrTest.Context(OkHttpClient.Builder()
            .addInterceptor { error("Network forbidden during registry audit") }.build())
        File(dir, "french-domains.csv").bufferedWriter(Charsets.UTF_8).use { out ->
            out.appendLine("id,default_domain,configured_alternatives,domain_status,live_status,user_report,review_status")
            for (source in queue) {
                val parser = bundle.newParser(source, offline)
                val domains = parser.configKeyDomain.presetValues.toList()
                out.appendLine(listOf(source.name, parser.domain, domains.drop(1).joinToString(";"),
                    "NOT_VERIFIED", "NOT_TESTED",
                    when (source.name) {
                        "HENTAISCANTRADVF" -> "SITE_CHANGED_REPORTED"
                        "SUSHISCANFR" -> "UNAVAILABLE_REPORTED"
                        else -> ""
                    },
                    if (source.name in setOf("HENTAISCANTRADVF", "SUSHISCANFR")) "RIGHTS_AND_ACCESS_REVIEW_REQUIRED" else "PENDING"
                ).joinToString(",") { csv(it) })
            }
        }
        File(dir, "summary.txt").writeText(buildString {
            appendLine("revision=${bundle.revision}")
            appendLine("api=${bundle.apiVersion}")
            appendLine("total=${all.size}")
            appendLine("registry_broken=${all.count { it.isBroken }}")
            appendLine("french_locale=${french.size}")
            appendLine("french_audit_queue=${queue.size}")
            appendLine("french_registry_broken=${queue.count { it.isBroken }}")
            appendLine("historical_fr=${historical.size}")
            for ((type, sources) in queue.groupBy { it.contentType.name }.toSortedMap()) {
                appendLine("french_type_${type}=${sources.size}")
            }
            appendLine("live_verified=0")
        })
        println(File(dir, "summary.txt").readText())
    }
}
