package org.koitharu.kotatsu.parsers.site.fr

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.koitharu.kotatsu.parsers.site.madara.fr.MangaHub

/** Synthetic HTML only: the chapter body is either the site's anti-bot check or the chapter. */
class MangaHubGateTest {

	@Test
	fun turnstileCheckIsRecognised() {
		assertTrue(MangaHub.isVerificationGate("""<div class="reading-content"><div class="cf-turnstile" data-sitekey="x"></div></div>"""))
		assertTrue(MangaHub.isVerificationGate("""<script>fetch('/wp-admin/admin-ajax.php?action=mh_verify_turnstile')</script>"""))
	}

	@Test
	fun ordinaryChapterIsNotAGate() {
		assertFalse(MangaHub.isVerificationGate("""<div class="reading-content"><div class="page-break"><img src="https://mangahub.fr/p1.jpg"></div></div>"""))
	}
}
