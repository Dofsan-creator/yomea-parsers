package org.koitharu.kotatsu.parsers.site.fr

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.io.IOException

class LireScanUtilsTest {
	@Test
	fun preservesPageOrderAndDecodesEscapes() {
		val expected = listOf("/a.jpg", "/b.jpg")
		assertEquals(expected, lireScanPages("""const manga = {chapter1: ["/a.jpg","/b.jpg"]};"""))
		assertEquals(expected, lireScanPages("""{"chapter1" : [ "\/a.jpg", "/b.jpg" ], "extra": []}"""))
	}

	@Test
	fun neverUsesScriptOrBlankPageAsImage() {
		for (script in listOf("chapter10: []", "chapter1: []", """chapter1: ["a",""]""", "chapter1: [null]")) {
			assertThrows(IOException::class.java) { lireScanPages(script) }
		}
	}
}
