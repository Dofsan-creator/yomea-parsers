package org.koitharu.kotatsu.parsers.site.fr

internal fun lireScanPages(script: String): List<String> {
	val start = Regex("""(?:\bchapter1\b|"chapter1"|'chapter1')\s*:\s*(?=\[)""").find(script)
		?: throw java.io.IOException("Missing LireScan page list")
	val array = org.json.JSONArray(script.substring(start.range.last + 1))
	if (array.length() == 0) throw java.io.IOException("Empty LireScan chapter")
	return List(array.length()) { index ->
		(array.get(index) as? String)?.takeIf { it.isNotBlank() }
			?: throw java.io.IOException("Invalid LireScan page at $index")
	}
}
