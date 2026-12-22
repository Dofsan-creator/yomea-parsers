package org.koitharu.kotatsu.parsers.site.madara.fr

import org.koitharu.kotatsu.parsers.Broken
import org.koitharu.kotatsu.parsers.MangaLoaderContext
import org.koitharu.kotatsu.parsers.MangaSourceParser
import org.koitharu.kotatsu.parsers.config.ConfigKey
import org.koitharu.kotatsu.parsers.model.*
import org.koitharu.kotatsu.parsers.site.madara.MadaraParser

@Broken("The site encrypts its catalogue and its pages")
@MangaSourceParser("EPSILONSOFT", "EpsilonSoft", "fr")
internal class EpsilonSoft(context: MangaLoaderContext) :
	MadaraParser(context, MangaParserSource.EPSILONSOFT, "epsilonsoft.to") {
	override val datePattern = "dd/MM/yy"
	override val withoutAjax = true

	// The site answers 403 "Ouvrez dans votre navigateur" to any agent carrying the WebView "; wv" token.
	// Present the engine's own agent as plain Chrome so the Cloudflare check can be solved by the user.
	override val userAgentKey = ConfigKey.UserAgent(browserUserAgent(context.getDefaultUserAgent()))

	internal companion object {

		private val WEBVIEW_TOKEN = Regex(""";\s*wv\)""")
		private val WEBVIEW_VERSION = Regex("""\s+Version/\d+(?:\.\d+)*""")

		fun browserUserAgent(engineUserAgent: String): String =
			engineUserAgent.replace(WEBVIEW_TOKEN, ")").replace(WEBVIEW_VERSION, "")
	}
}
