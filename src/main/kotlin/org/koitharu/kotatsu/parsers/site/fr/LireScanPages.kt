package org.koitharu.kotatsu.parsers.site.fr

import java.io.IOException
import org.json.JSONArray
import org.json.JSONException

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