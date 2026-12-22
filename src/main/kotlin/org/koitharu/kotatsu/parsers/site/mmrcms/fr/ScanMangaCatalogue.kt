package org.koitharu.kotatsu.parsers.site.mmrcms.fr

import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Normalizer
import java.util.Locale

internal class ScanMangaCatalogue {

    companion object {
        private const val COVER_PREFIX = "https://static.scan-manga.com/img/manga/"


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
        val categories: Set<String> = emptySet(),
        /** The picture shown with the latest releases: a small one, until the title is opened. */
        val cover: String? = null,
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

        parseMobileCatalogue(doc, entries, seen)

        return entries
    }

    private fun parseMobileCatalogue(
        doc: Document,
        entries: MutableList<Entry>,
        seen: MutableSet<String>,
    ) {
        val pattern = Regex("^/([0-9]+)(?:-[0-9]+)?/[^/]+\\.html$")

        for (row in doc.select(".listing")) {
            val link = row.selectFirst("a[href]") ?: continue

            val rawUri = runCatching {
                java.net.URI(link.attr("href").trim())
            }.getOrNull() ?: continue

            if (rawUri.userInfo != null) continue

            if (rawUri.scheme != null &&
                rawUri.scheme != "https"
            ) continue

            if (rawUri.rawAuthority != null &&
                rawUri.host !in setOf(
                    "www.scan-manga.com",
                    "m.scan-manga.com"
                )
            ) continue

            if (rawUri.port != -1 &&
                rawUri.port != 443
            ) continue

            val uri = runCatching {
                java.net.URI(link.absUrl("href"))
            }.getOrNull() ?: continue

            if (
                uri.scheme != "https" ||
                uri.host !in setOf(
                    "www.scan-manga.com",
                    "m.scan-manga.com"
                ) ||
                uri.userInfo != null ||
                (uri.port != -1 && uri.port != 443)
            ) {
                continue
            }

            val path = uri.rawPath ?: continue
            val match = pattern.matchEntire(path) ?: continue
            val id = match.groupValues[1]

            if (id.toLongOrNull() == null) continue

            val cleanLink = link.clone()
            val isNew = cleanLink.select(".info_update").any {
                normalizeTitle(it.text()).contains("nouveau")
            }
            cleanLink.select(".info_update").remove()
            val title = cleanLink.text().trim()

            if (title.isBlank() || !seen.add(id)) {
                continue
            }

            val genre = when {
                row.hasClass("shonenlisting") -> "Shonen"
                row.hasClass("seinenlisting") -> "Seinen"
                row.hasClass("shojolisting") -> "Shojo"
                row.hasClass("joseilisting") -> "Josei"
                else -> ""
            }

            entries.add(
                Entry(
                    id = id,
                    title = title,
                    url = "https://www.scan-manga.com$path",
                    genre = genre,
                    status = "",
                    categories = if (isNew) {
                        setOf("Nouveau")
                    } else {
                        emptySet()
                    },
                )
            )
        }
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

        if (
            normalizedQuery.isEmpty() &&
            include.isEmpty() &&
            exclude.isEmpty() &&
            status == null
        ) {
            return if (descending) {
                ordered.asReversed()
            } else {
                ordered
            }
        }

        val result = ordered.filter { entry ->

            entry.normalizedTitle.contains(normalizedQuery) &&
                (include.isEmpty() || include.any {
                    it == entry.genre || it in entry.categories
                }) &&
                entry.genre !in exclude &&
                entry.categories.none { it in exclude } &&
                (status == null || entry.status == status)
        }

        return if (descending) {
            result.reversed()
        } else {
            result
        }
    }

    internal fun parseRecentUpdates(
        doc: Document
    ): List<Entry> {
        val pattern = Regex(
            "^/([0-9]+)(?:-[0-9]+)?/[^/]+\\.html$"
        )

        val updates = mutableMapOf<String, Pair<Long, Entry>>()

        for (row in doc.select(".publi[datetime]")) {
            val timestamp = row.attr("datetime")
                .toLongOrNull()
                ?.takeIf { it > 0L }
                ?: continue

            val link = row.selectFirst(
                "a.l_manga[href]"
            ) ?: continue

            val raw = runCatching {
                java.net.URI(link.attr("href").trim())
            }.getOrNull() ?: continue

            if (raw.userInfo != null) continue

            val uri = runCatching {
                java.net.URI(doc.baseUri()).resolve(raw)
            }.getOrNull() ?: continue

            if (
                uri.scheme != "https" ||
                uri.host !in setOf(
                    "m.scan-manga.com",
                    "www.scan-manga.com"
                ) ||
                uri.userInfo != null ||
                (uri.port != -1 && uri.port != 443)
            ) continue

            val path = uri.rawPath ?: continue
            val match = pattern.matchEntire(path)
                ?: continue

            val id = match.groupValues[1]
            if (id.toLongOrNull() == null) continue

            val title = link.text().trim()
            if (title.isBlank()) continue

            val genre = when {
                row.hasClass("shonenlisting") -> "Shonen"
                row.hasClass("seinenlisting") -> "Seinen"
                row.hasClass("shojolisting") -> "Shojo"
                row.hasClass("joseilisting") -> "Josei"
                else -> ""
            }

            val entry = Entry(
                id = id,
                title = title,
                url = "https://www.scan-manga.com$path",
                genre = genre,
                status = "",
                cover = row.selectFirst("img[src], img[data-original]")
                    ?.let { it.attr("data-original").ifBlank { it.attr("src") } }
                    ?.takeIf { it.startsWith(COVER_PREFIX) },
            )

            if (timestamp > (updates[id]?.first ?: 0L)) {
                updates[id] = timestamp to entry
            }
        }

        return updates.values.sortedWith(
            compareByDescending<Pair<Long, Entry>> {
                it.first
            }.thenBy {
                it.second.id
            }
        ).map { it.second }
    }

    private val recentMutex = Mutex()

    private var recentCache: List<Entry>? = null

    private var recentCachedAt = 0L

    suspend fun recentUpdates(
        loader: suspend () -> Document
    ): List<Entry> = recentMutex.withLock {

        val previous = recentCache

        if (
            previous != null &&
            System.nanoTime() - recentCachedAt <
                300_000_000_000L
        ) {
            return@withLock previous
        }

        val entries = parseRecentUpdates(loader())

        check(entries.isNotEmpty()) {
            "ScanManga: recent updates are unavailable"
        }

        recentCache = entries
        recentCachedAt = System.nanoTime()

        println(
            "ScanManga recent updates: entries=${entries.size}"
        )

        entries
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
                now - cachedAt < 21_600_000_000_000L
            ) {
                println("ScanManga performance: cacheHit=true")
                return@withLock previous
            }

            val loadStart = System.nanoTime()
            val document = loader()
            println(
                "ScanManga performance: loadMs=" +
                    (System.nanoTime() - loadStart) / 1_000_000L
            )
            val parseStart = System.nanoTime()
            val entries = parseDocument(document)
            println(
                "ScanManga performance: parseMs=" +
                    (System.nanoTime() - parseStart) / 1_000_000L
            )

            println(
                "ScanManga catalogue diagnostic: " +
                    "entries=${entries.size} " +
                    "mobileRows=${document.select(".listing").size} " +
                    "onePiece=${entries.count { it.normalizedTitle.contains("one piece") }} " +
                    "naruto=${entries.count { it.normalizedTitle.contains("naruto") }}"
            )

            if (entries.isEmpty()) {
                val uri = runCatching {
                    java.net.URI(document.location())
                }.getOrNull()

                val host = uri?.host ?: "unknown"
                val path = uri?.path ?: "unknown"
                val rows = document.select("div.texte_lettre").size
                val links = document.select("a.texte_manga[href]").size
                val names = document.select(".hover_text_manga[rel]").size

                val mobileRows =
                    document.select(".listing").size

                val mobileLinks =
                    document.select(".listing a[href]").size

                val allLinks =
                    document.select("a[href]").size

                val seriesPattern =
                    Regex("^/[0-9]+(?:-[0-9]+)?/[^/]+\\.html$")

                val seriesLinks =
                    document.select("a[href]").count { link ->
                        val linkUri = runCatching {
                            java.net.URI(link.absUrl("href"))
                        }.getOrNull()

                        linkUri != null &&
                            linkUri.scheme == "https" &&
                            linkUri.host in setOf(
                                "www.scan-manga.com",
                                "m.scan-manga.com"
                            ) &&
                            seriesPattern.matches(
                                linkUri.path.orEmpty()
                            )
                    }

                val scripts =
                    document.select("script").size

                val htmlSize =
                    document.outerHtml().length

                val pageTitle =
                    document.title()
                        .replace(Regex("\\s+"), " ")
                        .take(100)

                val cfBlocked =
                    document.selectFirst(
                        "[data-translate=blocked_why_headline]"
                    ) != null ||
                    pageTitle.contains(
                        "Attention Required",
                        ignoreCase = true
                    )

                val cfChallenge =
                    document.selectFirst(
                        "#challenge-form, #challenge-error-title"
                    ) != null ||
                    pageTitle.contains(
                        "Just a moment",
                        ignoreCase = true
                    )

                throw IllegalStateException(
                    "ScanManga catalogue is empty: " +
                        "host=$host path=$path " +
                        "rows=$rows links=$links names=$names " +
                        "mobileRows=$mobileRows " +
                        "mobileLinks=$mobileLinks " +
                        "allLinks=$allLinks " +
                        "seriesLinks=$seriesLinks " +
                        "scripts=$scripts " +
                        "htmlSize=$htmlSize " +
                        "cfBlocked=$cfBlocked " +
                        "cfChallenge=$cfChallenge " +
                        "pageTitle=$pageTitle"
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