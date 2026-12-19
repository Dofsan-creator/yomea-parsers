package org.koitharu.kotatsu.parsers.site.mmrcms.fr

import org.jsoup.nodes.Document
import org.koitharu.kotatsu.parsers.model.*
import java.net.URI

internal class ScanMangaMetadata {

    data class Details(
        val cover: String?,
        val description: String?,
        val authors: Set<String>,
        val genres: Set<String>,
        val category: String?,
        val year: Int?,
        val publisher: String?,
        val status: String?,
        val team: String?,
        val rating: Float?,
    )

    fun parse(doc: Document): Details {
        val labels = doc.select(
            ".contenu_titres_fiche_technique > ul > li"
        )

        val values = doc.select(
            ".contenu_texte_fiche_technique > ul > li"
        )

        val fields = labels.zip(values).associate {
            it.first.text().trim() to it.second
        }

        val cover = doc.selectFirst(
            "meta[property=og:image]"
        )?.attr("content")?.trim()?.takeIf {
            isValidCover(it)
        } ?: doc.selectFirst("img[itemprop=image]")
            ?.let { image ->
                resolveCover(
                    image.attr("src"),
                    image.baseUri()
                )
            }
            ?.takeIf { isValidCover(it) }
            ?: doc.selectFirst("meta[itemprop=image]")
                ?.attr("content")
                ?.takeIf { isValidCover(it) }

        val synopsis = doc.selectFirst(
            ".texte_synopsis_manga p[itemprop=description], .titres_desc[itemprop=description], .titres_desc [itemprop=description]"
        )?.clone()?.let {
            it.select(
                "[style*=hidden], [hidden], script, style"
            ).remove()
            it.wholeText().trim().takeIf { text ->
                text.isNotBlank()
            }
        }

        val authors = doc.select(
            ".contenu_texte_fiche_technique [itemprop=author] a, [itemprop=author] a, a[itemprop=author]"
        ).map {
            it.text().trim()
        }.filter {
            it.isNotBlank()
        }.toSet()

        val genres = fields["Genres"]
            ?.select("a.infoBulle")
            ?.map { it.ownText().trim() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty().ifEmpty {
                doc.select("[itemprop=genre]").flatMap { element ->
                    val links = element.select("a")
                    if (links.isEmpty()) {
                        listOf(element.text().trim())
                    } else {
                        links.map { it.text().trim() }
                    }
                }.filter { it.isNotBlank() }.toSet()
            }

        val rating = doc.selectFirst(
            "[itemprop=ratingValue]"
        )?.attr("content")?.toFloatOrNull()

        val maximum = doc.selectFirst(
            "[itemprop=bestRating]"
        )?.attr("content")?.toFloatOrNull()

        val normalizedRating =
            if (
                rating != null &&
                maximum != null &&
                maximum > 0f &&
                rating in 0f..maximum
            ) {
                rating / maximum
            } else {
                null
            }

        return Details(
            cover = cover,
            description = synopsis,
            authors = authors,
            genres = genres,
            category = fields["Cat\u00E9gorie"]?.text(),
            year = fields["Ann\u00E9e"]?.text()?.toIntOrNull(),
            publisher = fields["\u00C9diteur original"]?.text(),
            status = fields["Statut"]?.text(),
            team = fields["Team"]?.text(),
            rating = normalizedRating,
        )
    }

    private fun resolveCover(
        value: String,
        base: String,
    ): String? = runCatching {
        val raw = URI(value.trim())

        if (value.isBlank() || raw.userInfo != null) {
            null
        } else {
            val resolved = if (raw.isAbsolute) {
                raw
            } else {
                URI(base).resolve(raw)
            }

            resolved.toString().takeIf {
                isValidCover(it)
            }
        }
    }.getOrNull()

    private fun isValidCover(value: String): Boolean =
        runCatching {
            val uri = URI(value)
            uri.scheme == "https" &&
                uri.host == "static.scan-manga.com" &&
                uri.userInfo == null &&
                (uri.port == -1 || uri.port == 443) &&
                uri.path.startsWith("/img/manga/")
        }.getOrDefault(false)
}