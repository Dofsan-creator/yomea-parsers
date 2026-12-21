package org.koitharu.kotatsu.parsers.site.fr

import java.io.IOException
import org.json.JSONArray
import org.json.JSONException

/** Pages of the MangaReader theme reader: `ts_reader.run({..."sources":[{"images":[...]}]})`. */
internal fun lireScanReaderPages(script: String): List<String> {
    val start = script.indexOf("ts_reader.run(")
    if (start < 0) throw IOException("Missing LireScan reader data")
    val json = try {
        org.json.JSONTokener(script.substring(start + "ts_reader.run(".length)).nextValue() as org.json.JSONObject
    } catch (e: Exception) {
        throw IOException("Invalid LireScan reader data", e)
    }
    val sources = json.optJSONArray("sources") ?: throw IOException("Missing LireScan reader sources")
    for (i in 0 until sources.length()) {
        val images = sources.optJSONObject(i)?.optJSONArray("images") ?: continue
        val urls = List(images.length()) { images.optString(it).trim() }.filter { it.isNotEmpty() }
        if (urls.isNotEmpty()) return urls
    }
    throw IOException("Empty LireScan chapter")
}

internal fun lireScanPages(script: String): List<String> {
    val start = Regex(
        """(?:\bchapter1\b|"chapter1"|'chapter1')\s*:\s*(?=\[)"""
    ).find(script)
        ?: throw IOException("Missing LireScan page list")

    val array = try {
        JSONArray(script.substring(start.range.last + 1))
    } catch (e: JSONException) {
        throw IOException("Invalid LireScan page list", e)
    }

    if (array.length() == 0) {
        throw IOException("Empty LireScan chapter")
    }

    return List(array.length()) { index ->
        (array.opt(index) as? String)
            ?.takeIf { it.isNotBlank() }
            ?: throw IOException("Invalid LireScan page at $index")
    }
}