package org.koitharu.kotatsu.parsers.site.pizzareader.fr

import org.json.JSONObject
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.model.MangaParserSource
import org.koitharu.kotatsu.parsers.site.pizzareader.PizzaReaderParser
import org.koitharu.kotatsu.parsers.util.json.getStringOrNull

@MangaSourceParser("FMTEAM", "FmTeam", "fr")
internal class FmTeam(context: MangaLoaderContext) :
	PizzaReaderParser(context, MangaParserSource.FMTEAM, "fmteam.fr") {
	override val ongoingFilter = "en cours"
	override val completedFilter = "terminé"

	// FmTeam only keeps the latest chapters online, so a list position would shift every release.
	public override fun chapterNumber(chapter: JSONObject, index: Int): Float {
		val number = chapter.optDouble("chapter", Double.NaN)
		if (number.isNaN() || number < 0) return index + 1f
		val sub = chapter.optInt("subchapter", 0).coerceAtLeast(0)
		return if (sub == 0) number.toFloat() else "${number.toLong()}.$sub".toFloat()
	}

	public override fun chapterDate(chapter: JSONObject): String? =
		chapter.getStringOrNull("published_on") ?: chapter.getStringOrNull("updated_at")
}
