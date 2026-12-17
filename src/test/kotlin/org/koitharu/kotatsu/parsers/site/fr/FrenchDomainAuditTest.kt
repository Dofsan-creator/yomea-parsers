package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Offline response classification: never approve an unverified destination from a redirect alone. */
class FrenchDomainAuditTest {
    private fun classify(origin: HttpUrl, status: Int, location: String? = null): String {
        if (status in listOf(301, 302, 303, 307, 308)) {
            val next = location?.let(origin::resolve) ?: return "INVALID_REDIRECT"
            if (!next.isHttps || next.port != 443 || next.username.isNotEmpty() || next.password.isNotEmpty()) return "UNSAFE_REDIRECT"
            if (next.host != origin.host) return "DOMAIN_REVIEW_REQUIRED"
            return if (status == 301 || status == 308) "SAME_HOST_PERMANENT_REDIRECT" else "SAME_HOST_TEMPORARY_REDIRECT"
        }
        return when (status) {
            in 200..299 -> "HTTP_OK_NOT_READING_VERIFIED"
            401 -> "AUTH_REQUIRED"
            403, 451 -> "ACCESS_RESTRICTED"
            429 -> "RATE_LIMITED"
            404, 410 -> "NOT_FOUND"
            in 500..599 -> "SERVER_ERROR"
            else -> "OTHER_HTTP_STATUS"
        }
    }

    @Test fun redirectsAreNotAutomaticDomainMigrations() {
        val old = "https://old.example.org/catalogue".toHttpUrl()
        assertEquals("DOMAIN_REVIEW_REQUIRED", classify(old, 301, "https://new.example.org/catalogue"))
        assertEquals("DOMAIN_REVIEW_REQUIRED", classify(old, 302, "https://new.example.org/catalogue"))
        assertEquals("SAME_HOST_PERMANENT_REDIRECT", classify(old, 308, "/new-catalogue"))
        assertEquals("SAME_HOST_TEMPORARY_REDIRECT", classify(old, 307, "/maintenance"))
        assertEquals("UNSAFE_REDIRECT", classify(old, 301, "http://new.example.org/"))
        assertEquals("INVALID_REDIRECT", classify(old, 301))
    }

    @Test fun restrictionsAndDowntimeAreNotDomainChanges() {
        val old = "https://old.example.org/".toHttpUrl()
        assertEquals("HTTP_OK_NOT_READING_VERIFIED", classify(old, 200))
        assertEquals("ACCESS_RESTRICTED", classify(old, 403))
        assertEquals("ACCESS_RESTRICTED", classify(old, 451))
        assertEquals("RATE_LIMITED", classify(old, 429))
        assertEquals("SERVER_ERROR", classify(old, 503))
        assertEquals("NOT_FOUND", classify(old, 410))
    }
}
