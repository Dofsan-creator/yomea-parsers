package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.safety.Safelist
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.SinglePageMangaParser
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.util.LinkResolver
import org.koitharu.kotatsu.parsers.util.await
import org.koitharu.kotatsu.parsers.util.generateUid
import org.koitharu.kotatsu.parsers.util.htmlPageUrl
import org.koitharu.kotatsu.parsers.util.textPages
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.Normalizer
import java.util.Locale

/** Curated French public-domain originals; Wikisource transcriptions retain attribution. */
@MangaSourceParser("WIKISOURCE_FR", "Wikisource (sélection française)", "fr", ContentType.BOOK)
internal class WikisourceFr(context: MangaLoaderContext) :
    SinglePageMangaParser(context, MangaParserSource.WIKISOURCE_FR) {

    override val configKeyDomain = ConfigKey.Domain("fr.wikisource.org")
    override val availableSortOrders = setOf(SortOrder.ALPHABETICAL)
    override val filterCapabilities = MangaListFilterCapabilities(
        isSearchSupported = true, isAuthorSearchSupported = true, isSearchWithFiltersSupported = true,
    )
    override suspend fun getFilterOptions() = MangaListFilterOptions(
        availableStates = setOf(MangaState.FINISHED),
        availableContentTypes = setOf(ContentType.BOOK),
    )

    private val client by lazy {
        context.httpClient.newBuilder().followRedirects(false).followSslRedirects(false).build()
    }

    private data class Work(val key: String, val title: String, val author: String, val page: String) {
        val url get() = "work/" + key
        val publicUrl get() = "https://fr.wikisource.org/wiki/".toHttpUrl().newBuilder()
            .addPathSegments(page.replace(' ', '_')).build().toString()
    }

    private val works = listOf(
        Work("perrault-chaperon-1902", "Le Petit Chaperon rouge", "Charles Perrault",
            "Contes de Perrault (éd. 1902)/Le petit Chaperon rouge"),
        Work("perrault-chat-1902", "Le Maître Chat ou le Chat botté", "Charles Perrault",
            "Contes de Perrault (éd. 1902)/Le maître Chat ou le Chat botté"),
        Work("lafontaine-corbeau-1874", "Le Corbeau et le Renard", "Jean de La Fontaine",
            "Fables de La Fontaine (éd. 1874)/Le Corbeau et le Renard"),
        Work("maupassant-horla-1895", "Le Horla", "Guy de Maupassant",
            "Le Horla (recueil, Ollendorff 1895)/Le Horla"),
    )

    private fun normalized(value: String) =
        Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)

    private fun work(url: String): Work = works.firstOrNull { it.url == url }
        ?: throw IOException("Unknown curated Wikisource work")

    override suspend fun getList(order: SortOrder, filter: MangaListFilter): List<Manga> {
        val query = normalized(filter.query.orEmpty().trim())
        val author = normalized(filter.author.orEmpty().trim())
        if (filter.types.isNotEmpty() && ContentType.BOOK !in filter.types) return emptyList()
        if (filter.locale?.language?.let { it.isNotEmpty() && it != sourceLocale.language } == true) return emptyList()
        if (filter.states.isNotEmpty() && MangaState.FINISHED !in filter.states) return emptyList()
        return works.filter {
            normalized(it.title + " " + it.author).contains(query) && normalized(it.author).contains(author)
        }.sortedBy { normalized(it.title) }.map {
            Manga(
                id = generateUid(it.url), title = it.title, altTitles = emptySet(),
                url = it.url, publicUrl = it.publicUrl, rating = RATING_UNKNOWN,
                contentRating = null, coverUrl = null, tags = emptySet(),
                state = MangaState.FINISHED, authors = setOf(it.author), source = source,
                description = "Texte classique intégral dans une sélection de Wikisource. " +
                    "Consulter l’édition, les contributeurs et les conditions de réutilisation : " + it.publicUrl,
            )
        }
    }

    override suspend fun resolveLink(resolver: LinkResolver, link: HttpUrl): Manga? {
        val book = getList(SortOrder.ALPHABETICAL, MangaListFilter()).singleOrNull {
            val public = it.publicUrl.toHttpUrl()
            link.host == public.host && link.pathSegments == public.pathSegments
        } ?: return null
        return getDetails(book)
    }

    override suspend fun getDetails(manga: Manga): Manga {
        val entry = work(manga.url)
        return manga.copy(publicUrl = entry.publicUrl, chapters = listOf(
            MangaChapter(id = generateUid(entry.url + "/text"), title = "Texte intégral",
                number = 1f, volume = 0, url = entry.url, scanlator = null,
                uploadDate = 0L, branch = null, source = source),
        ))
    }

    override suspend fun getPages(chapter: MangaChapter): List<MangaPage> {
        work(chapter.url)
        return textPages(chapter, source)
    }

    override suspend fun getPageUrl(page: MangaPage): String {
        val entry = work(page.url)
        val api = "https://fr.wikisource.org/w/api.php".toHttpUrl().newBuilder()
            .addQueryParameter("action", "parse")
            .addQueryParameter("page", entry.page)
            .addQueryParameter("prop", "text|revid")
            .addQueryParameter("format", "json")
            .addQueryParameter("formatversion", "2")
            .addQueryParameter("maxlag", "5")
            .build()
        val request = Request.Builder().url(api)
            .header("User-Agent", "Yomea/0.2.5 (https://github.com/Dofsan-creator/yomea-parsers)")
            .header("Accept", "application/json").build()
        val json = client.newCall(request).await().use { response ->
            if (!response.isSuccessful) throw IOException("Wikisource HTTP " + response.code)
            val input = response.body?.byteStream() ?: throw IOException("Missing Wikisource response")
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val count = input.read(buf)
                if (count < 0) break
                if (out.size() + count > 2 * 1024 * 1024) throw IOException("Wikisource response too large")
                out.write(buf, 0, count)
            }
            JSONObject(out.toString("UTF-8"))
        }
        if (json.has("error")) throw IOException("Wikisource API: " + json.getJSONObject("error").optString("code"))
        val parsed = json.getJSONObject("parse")
        if (parsed.optLong("revid") <= 0L) throw IOException("Missing Wikisource revision")
        val root = Jsoup.parseBodyFragment(parsed.getString("text")).body()
        root.select("script,style,iframe,object,embed,form,noscript,svg,img,.ws-noexport,.noprint,.mw-editsection").remove()
        val cleaned = Jsoup.clean(root.html(), Safelist.none().addTags(
            "p", "div", "br", "hr", "h1", "h2", "h3", "h4", "b", "strong", "i", "em",
            "blockquote", "pre", "ol", "ul", "li", "sup", "sub", "span", "table", "tr", "td", "th",
        ))
        if (Jsoup.parseBodyFragment(cleaned).text().isBlank()) throw IOException("No readable text")
        val footer = Jsoup.parseBodyFragment("").body()
        val note = footer.appendElement("p")
        note.appendText("Source : " + entry.author + " — ")
        note.appendElement("a").attr("href", entry.publicUrl).text("Wikisource, édition et historique des contributeurs")
        note.appendText(" · ")
        note.appendElement("a").attr("href", "https://fr.wikisource.org/w/index.php?oldid=" + parsed.getLong("revid")).text("Révision utilisée")
        note.appendText(" · Texte mis en forme pour Yomea, sans images. ")
        note.appendElement("a").attr("href", "https://creativecommons.org/licenses/by-sa/4.0/").text("CC BY-SA 4.0 pour les contributions applicables")
        return context.htmlPageUrl(cleaned + "<hr>" + footer.html())
    }
}
