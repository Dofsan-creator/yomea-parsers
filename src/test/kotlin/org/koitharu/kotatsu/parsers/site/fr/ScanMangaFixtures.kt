package org.koitharu.kotatsu.parsers.site.fr

import java.io.File
import java.util.zip.GZIPInputStream

internal object ScanMangaFixtures {

    val catalogue: File by lazy {
        extract("catalogue.html.gz")
    }

    val details: File by lazy {
        extract("details.html.gz")
    }

    private fun extract(name: String): File {
        val stream = requireNotNull(
            javaClass.getResourceAsStream("/scanmanga/$name")
        ) {
            "Missing ScanManga fixture: $name"
        }

        val file = File.createTempFile("scanmanga-", ".html")
        file.deleteOnExit()

        GZIPInputStream(stream).use { input ->
            file.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        return file
    }
}