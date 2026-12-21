package org.koitharu.kotatsu.parsers.site.fr

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.site.madara.fr.EpsilonSoft

class EpsilonSoftUserAgentTest {

	@Test
	fun removesWebViewMarkers() {
		val webView = "Mozilla/5.0 (Linux; Android 13; TECNO CH6i Build/TP1A.220624.014; wv) " +
			"AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/159.0.8154.107 Mobile Safari/537.36"
		assertEquals(
			"Mozilla/5.0 (Linux; Android 13; TECNO CH6i Build/TP1A.220624.014) " +
				"AppleWebKit/537.36 (KHTML, like Gecko) Chrome/159.0.8154.107 Mobile Safari/537.36",
			EpsilonSoft.browserUserAgent(webView),
		)
	}

	@Test
	fun keepsBrowserAgentUnchanged() {
		val chrome = "Mozilla/5.0 (Linux; Android 13; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
			"Chrome/159.0.0.0 Mobile Safari/537.36"
		assertEquals(chrome, EpsilonSoft.browserUserAgent(chrome))
	}
}
