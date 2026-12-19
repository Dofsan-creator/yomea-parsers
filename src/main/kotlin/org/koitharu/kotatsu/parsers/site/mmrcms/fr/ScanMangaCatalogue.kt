package org.koitharu.kotatsu.parsers.site.mmrcms.fr

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Normalizer
import java.util.Locale

internal class ScanMangaCatalogue {

    companion object {

        private val accents = Regex("\\p{M}+")

        private fun normalizeTitle(value: String): String =
            Normalizer.normalize(
                value,
                Normalizer.Form.NFD
            ).replace(accents, "")
                .lowercase(Locale.ROOT)
                .trim()

        private val alphabeticalComparator =
            compareBy<Entry> { it.normalizedTitle }
                .thenBy { it.id }
    }

    data class Entry(
        val id: String,
        val title: String,
        val url: String,
        val genre: String,
        val status: String,
    ) {
        val normalizedTitle: String = normalizeTitle(title)
    }

    fun parse(html: String): List<Entry> =
        parseDocument(
            Jsoup.parse(
                html,
                "https://www.scan-manga.com"
            )
        )

    fun parseDocument(doc: Document): List<Entry> {

        val entries = ArrayList<Entry>()
        val seen = HashSet<String>()

        for (row in doc.select("div.texte_lettre")) {

            val link = row.selectFirst(
                "a.texte_manga[href]"
            ) ?: continue

            val name = link.selectFirst(
                ".hover_text_manga[rel]"
            ) ?: continue

            val id = name.attr("rel")
            val title = name.ownText().trim()
            val url = link.absUrl("href")

            if (
                id.toLongOrNull() == null ||
                title.isBlank() ||
                !url.startsWith(
                    "https://www.scan-manga.com/"
                )
            ) {
                continue
            }

            if (!seen.add(id)) {
                continue
            }

            entries.add(
                Entry(
                    id = id,
                    title = title,
                    url = url,
                    genre = row.select(
                        ".texte_genre"
                    ).text(),
                    status = row.select(
                        ".texte_statut"
                    ).text(),
                )
            )
        }

        return entries
    }

    fun normalize(value: String): String =
        normalizeTitle(value)

    private class SortedCatalogue(
        private val entries: List<Entry>
    ) : AbstractList<Entry>() {

        override val size: Int
            get() = entries.size

        override fun get(index: Int): Entry =
            entries[index]
    }

    fun filterEntries(
        entries: List<Entry>,
        query: String = "",
        include: Set<String> = emptySet(),
        exclude: Set<String> = emptySet(),
        status: String? = null,
        descending: Boolean = false,
    ): List<Entry> {

        val normalizedQuery = normalize(query)

        val ordered = if (entries is SortedCatalogue) {
            entries
        } else {
            entries.sortedWith(alphabeticalComparator)
        }

        val result = ordered.filter { entry ->

            entry.normalizedTitle.contains(normalizedQuery) &&
                (include.isEmpty() || entry.genre in include) &&
                entry.genre !in exclude &&
                (status == null || entry.status == status)
        }

        return if (descending) {
            result.reversed()
        } else {
            result
        }
    }

    private val mutex = Mutex()

    private var cached: List<Entry>? = null

    private var cachedAt = 0L

    suspend fun catalogue(
        loader: suspend () -> Document
    ): List<Entry> {

        return mutex.withLock {

            val now = System.nanoTime()
            val previous = cached

            if (
                previous != null &&
                now - cachedAt < 900_000_000_000L
            ) {
                return@withLock previous
            }

            val document = loader()
            val entries = parseDocument(document)

            if (entries.isEmpty()) {
                val uri = runCatching {
                    java.net.URI(document.location())
                }.getOrNull()

                val host = uri?.host ?: "unknown"
                val path = uri?.path ?: "unknown"
                val rows = document.select("div.texte_lettre").size
                val links = document.select("a.texte_manga[href]").size
                val names = document.select(".hover_text_manga[rel]").size

                throw IllegalStateException(
                    "ScanManga catalogue is empty: " +
                        "host=$host path=$path " +
                        "rows=$rows links=$links names=$names"
                )
            }


            val sorted = SortedCatalogue(
                entries.sortedWith(
                    alphabeticalComparator
                )
            )

            cached = sorted
            cachedAt = System.nanoTime()

            sorted
        }
    }
}