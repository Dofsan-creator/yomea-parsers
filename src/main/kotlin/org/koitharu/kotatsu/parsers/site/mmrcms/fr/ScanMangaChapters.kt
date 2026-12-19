package org.koitharu.kotatsu.parsers.site.mmrcms.fr

import org.jsoup.nodes.Document
import java.net.URI

internal class ScanMangaChapters {

    data class Entry(
        val id: Long,
        val url: String,
        val number: Float,
        val title: String?,
    )

    private val chapterNumber = Regex(
        """(?i)^(?:chapitre|chapter|ch\.?)\s*(\d+(?:[.,]\d+)?)(.*)$"""
    )

    private val chapterId = Regex(
        """_(\d+)\.html$"""
    )

    fun parse(doc: Document): List<Entry> {

        val entries = ArrayList<Entry>()
        val seen = HashSet<Long>()

        for (row in doc.select("li.chapitre, td.publimg")) {

            val name = row.selectFirst(
                ".chapitre_nom a, span.i a[href]"
            ) ?: continue

            val link = row.selectFirst(
                "a.lecture_en_ligne[href]"
            ) ?: name

            val url = link.absUrl("href")

            val uri = runCatching {
                URI(url)
            }.getOrNull() ?: continue

            if (
                uri.scheme != "https" ||
                uri.host !in setOf("www.scan-manga.com", "m.scan-manga.com") ||
                uri.userInfo != null ||
                (uri.port != -1 && uri.port != 443) ||
                !uri.path.startsWith("/lecture-en-ligne/")
            ) {
                continue
            }

            val id = chapterId.find(uri.path)
                ?.groupValues?.get(1)
                ?.toLongOrNull()
                ?: continue

            if (id <= 0L) continue

            val label = name.text().trim()

            if (label.isBlank()) continue

            val match = chapterNumber.matchEntire(label)

            val number = match
                ?.groupValues?.get(1)
                ?.replace(',', '.')
                ?.toFloatOrNull()
                ?.takeIf { it.isFinite() }
                ?: 0f

            val title = if (match == null) {
                label
            } else {
                match.groupValues[2]
                    .trim(' ', '-', ':', '\u2013')
                    .takeIf { it.isNotBlank() }
            }

            if (!seen.add(id)) continue

            entries.add(
                Entry(
                    id = id,
                    url = uri.rawPath,
                    number = number,
                    title = title,
                )
            )
        }

        return entries.asReversed().toList()
    }
}