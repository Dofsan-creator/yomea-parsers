package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.core.ParsersBundleImpl
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** Inspection of French parser configuration only. No provider requests or production modifications. */
class FrenchSourcePreflightTest {

    @Test
    fun inspectFirstCatalogueRequestWithoutNetwork() = kotlinx.coroutines.runBlocking<Unit> {
        val rows = mutableListOf("id,first_host,outcome")
        val failures = mutableListOf<String>()
        for (source in ParsersBundleImpl.sources.filter { it.locale == "fr" }.sortedBy { it.name }) {
            val requests = java.util.concurrent.CopyOnWriteArrayList<okhttp3.HttpUrl>()
            // Pages a source reads through the WebView (MangaFire) are a route too, held to the same HTTPS rule.
            val rendered = java.util.concurrent.CopyOnWriteArrayList<okhttp3.HttpUrl>()
            val ctx = PepperCarrotFrTest.Context(OkHttpClient.Builder().addInterceptor { chain ->
                requests.add(chain.request().url)
                throw java.io.IOException("Offline catalogue probe")
            }.build(), onRenderedPage = { url -> url.toHttpUrlOrNull()?.let(rendered::add) })
            val parser = ParsersBundleImpl.newParser(source, ctx)
            val result = runCatching {
                parser.getList(0, parser.availableSortOrders.first(), org.koitharu.kotatsu.parsers.model.MangaListFilter())
            }
            val first = requests.firstOrNull() ?: rendered.firstOrNull()
            val outcome = when {
                first != null && !(requests + rendered).all { it.isHttps } -> "INSECURE_REQUEST"
                requests.isNotEmpty() -> "HTTPS_REQUEST"
                rendered.isNotEmpty() -> "HTTPS_RENDERED_PAGE"
                result.getOrNull()?.isNotEmpty() == true -> "LOCAL_CATALOGUE"
                else -> "NO_ROUTE_" + (result.exceptionOrNull()?.javaClass?.simpleName ?: "EMPTY")
            }
            rows += listOf(source.name, first?.host.orEmpty(), outcome).joinToString(",")
            if (outcome !in setOf("HTTPS_REQUEST", "HTTPS_RENDERED_PAGE", "LOCAL_CATALOGUE")) failures += source.name + "=" + outcome
        }
        val file = File("build/reports/yomea-sources/french-catalogue-routes.csv")
        file.parentFile.mkdirs()
        file.writeText(rows.joinToString("\n", postfix = "\n"))
        assertTrue(failures.isEmpty(), failures.joinToString())
    }

    @Test
    fun inspectFrenchParsersWithoutNetwork() {
        val bundle = ParsersBundleImpl
        val french = bundle.sources.filter {
            it.locale.lowercase(Locale.ROOT).split('-', '_').first() == "fr"
        }.sortedBy { it.name }
        assertTrue(french.isNotEmpty())
        val attempts = AtomicInteger(0)
        val context = PepperCarrotFrTest.Context(OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor {
                attempts.incrementAndGet()
                error("Network forbidden in French preflight")
            }.build())
        val folder = File("build/reports/yomea-sources")
        check(folder.isDirectory || folder.mkdirs())
        fun csv(value: String): String {
            val safe = if (value.firstOrNull() in listOf('=', '+', '-', '@', '\t', '\r')) "'" + value else value
            return "\"" + safe.replace("\"", "\"\"") + "\""
        }
        fun validHost(host: String): Boolean {
            if (host.isBlank() || host.any { it.isWhitespace() || it in "/\\@?#:" }) return false
            val parsed = ("https://" + host + "/").toHttpUrlOrNull() ?: return false
            return parsed.isHttps && parsed.host.contains('.') && parsed.port == 443
        }

        val failures = mutableListOf<String>()
        File(folder, "french-preflight.csv").bufferedWriter(Charsets.UTF_8).use { out ->
            out.appendLine("id,engine,registry_broken,identity,domain_syntax,default_matches_config,search_declared,author_search_declared,sort_orders,config_key_count,config_key_duplicates,auto_update_disabled_default,cloudflare_interception_default,inspection_status")
            for (source in french) {
                val fields = try {
                    val parser = bundle.newParser(source, context)
                    val keys = mutableListOf<ConfigKey<*>>()
                    parser.onCreateConfig(keys)
                    val presets = parser.configKeyDomain.presetValues
                    val sort = parser.availableSortOrders
                    val duplicateKeys = keys.groupingBy { it.key }.eachCount().filterValues { it > 1 }.keys.sorted()
                    val identity = parser.source.name == source.name && bundle.findSource(source.name) == source
                    if (!identity || sort.isEmpty()) failures += source.name
                    listOf(source.name,
                        parser.javaClass.superclass?.simpleName.orEmpty(), source.isBroken.toString(),
                        if (identity) "OK" else "ERROR",
                        if (presets.all(::validHost) && validHost(parser.domain)) "OK" else "REVIEW",
                        (parser.domain == parser.configKeyDomain.defaultValue).toString(),
                        parser.filterCapabilities.isSearchSupported.toString(),
                        parser.filterCapabilities.isAuthorSearchSupported.toString(),
                        sort.map { it.name }.sorted().joinToString(";"),
                        keys.size.toString(), duplicateKeys.joinToString(";"),
                        keys.filterIsInstance<ConfigKey.DisableUpdateChecking>().firstOrNull()?.defaultValue?.toString() ?: "UNDECLARED",
                        keys.filterIsInstance<ConfigKey.InterceptCloudflare>().firstOrNull()?.defaultValue?.toString() ?: "UNDECLARED",
                        "INSPECTED")
                } catch (e: Exception) {
                    failures += source.name
                    listOf(source.name, "", source.isBroken.toString(), "", "", "", "", "", "", "", "", "", "", "ERROR:" + e.javaClass.simpleName)
                }
                out.appendLine(fields.joinToString(",") { csv(it) })
            }
        }
        assertEquals(0, attempts.get(), "No French preflight may contact a provider")
        assertTrue(failures.isEmpty(), "Configuration inspection failed: " + failures.joinToString(", "))
    }
}
