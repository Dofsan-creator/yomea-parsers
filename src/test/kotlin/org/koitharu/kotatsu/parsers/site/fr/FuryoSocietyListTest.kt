package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import org.jsoup.Jsoup
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.model.SortOrder

class FuryoSocietyListTest {

	private val parser = FuryoSociety(PepperCarrotFrTest.Context(OkHttpClient.Builder().build()))

	private fun card(slug: String, title: String, cover: String) = """
		<div class="grid-item-container"><div class="fs-card"><div class="media">
		<a href="https://furyosociety.com/series/$slug/"><img class="fs-card-img" src="$cover"></a>
		<div class="media-body"><span class="fs-comic-title"><a href="https://furyosociety.com/series/$slug/" title="$title">$title</a></span>
		<span>Vol. 3</span></div></div></div></div>
	""".trimIndent()

	private fun tab(id: String, vararg cards: String) = """
		<div id="$id" class="fs-chap-container">
		<div class="fs-card-container desktop">${cards.joinToString("")}</div>
		<div class="fs-card-container mobile">${cards.joinToString("")}</div>
		</div>
	""".trimIndent()

	private val catalogue = Jsoup.parse(
		"<html><body>" +
			tab(
				"fs-tous",
				card("gangking", "GANGKING", "https://furyosociety.com/content/gk.jpg"),
				card("dustland", "Dustland", ""),
			) +
			tab("fs-encours", card("gangking", "GANGKING", "https://furyosociety.com/content/gk.jpg")) +
			"</body></html>",
		"https://furyosociety.com/mangas",
	)

	@Test
	fun keepsOneEntryPerSeries() {
		val list = parser.parseList(catalogue, "")
		assertEquals(listOf("GANGKING", "Dustland"), list.map { it.title })
		assertEquals(listOf("/series/gangking/", "/series/dustland/"), list.map { it.url })
	}

	@Test
	fun emptyCoverIsNull() {
		assertNull(parser.parseList(catalogue, "").last().coverUrl)
	}

	@Test
	fun filtersByQuery() {
		assertEquals(listOf("Dustland"), parser.parseList(catalogue, "dust").map { it.title })
	}

	@Test
	fun readsLatestUpdatesTable() {
		val home = Jsoup.parse(
			"""<div class="container-tight latest"><table><tr>
			<td><img class="rounded-circle fs-chap-img" src=""></td>
			<td><span class="fs-comic-title"><a href="https://furyosociety.com/series/kyo-kara-ore-wa/" title="KYO KARA ORE WA !!">KYO KARA ORE WA !!</a></span></td>
			<td><a class="fs-chapter" href="https://furyosociety.com/read/kyo-kara-ore-wa/fr/3/17/">Vol.3 Ch.17</a></td>
			</tr></table></div>""",
			"https://furyosociety.com/",
		)
		val list = parser.parseList(home, "")
		assertEquals(listOf("KYO KARA ORE WA !!"), list.map { it.title })
		assertEquals("/series/kyo-kara-ore-wa/", list.single().url)
	}

	@Test
	fun implausibleChapterDateIsUnknown() {
		val format = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.FRENCH)
		assertEquals(0L, parser.parseChapterDate(format, "Il y a 61 ans"))
		val recent = parser.parseChapterDate(format, "Il y a 4 jours")
		val days = (System.currentTimeMillis() - recent) / 86_400_000L
		assertEquals(4L, days)
	}

	@Test
	fun opensOnWholeCatalogue() {
		assertEquals(SortOrder.ALPHABETICAL, parser.defaultSortOrder)
		assertEquals(SortOrder.ALPHABETICAL, parser.availableSortOrders.first())
	}
}
