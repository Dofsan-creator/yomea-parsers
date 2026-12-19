package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.koitharu.kotatsu.parsers.site.mmrcms.fr.ScanManga
import java.util.concurrent.Executors
import java.util.concurrent.Callable
import java.util.concurrent.TimeUnit

class ScanMangaSharedCacheTest {

    private fun engine(parser: ScanManga): Any {
        val field = ScanManga::class.java
            .getDeclaredField("engine")
        field.isAccessible = true
        return field.get(parser)
    }

    @Test
    fun sharesEngineForSameContext() {
        val context = PepperCarrotFrTest.Context(
            OkHttpClient()
        )

        val first = ScanManga(context)
        val second = ScanManga(context)

        assertSame(engine(first), engine(second))
        println("PARTAGE_MEME_CONTEXTE=OK")
    }

    @Test
    fun isolatesDifferentContexts() {
        val client = OkHttpClient()

        val first = ScanManga(
            PepperCarrotFrTest.Context(client)
        )

        val second = ScanManga(
            PepperCarrotFrTest.Context(client)
        )

        assertNotSame(engine(first), engine(second))
        println("ISOLATION_CONTEXTES=OK")
    }

    @Test
    fun retainsEngineWhenParserIsRecreated() {
        val context = PepperCarrotFrTest.Context(
            OkHttpClient()
        )

        val original = engine(ScanManga(context))

        repeat(100) {
            assertSame(
                original,
                engine(ScanManga(context))
            )
        }

        println("RECREATION_100_INSTANCES=OK")
    }

    @Test
    fun concurrentInstancesShareSameEngine() {
        val context = PepperCarrotFrTest.Context(
            OkHttpClient()
        )

        val executor = Executors.newFixedThreadPool(8)

        try {
            val tasks = List(64) {
                Callable {
                    engine(ScanManga(context))
                }
            }

            val results = executor.invokeAll(
                tasks, 10, TimeUnit.SECONDS
            ).map { it.get() }

            val first = results.first()

            results.forEach {
                assertSame(first, it)
            }

            println("CONCURRENCE_64_INSTANCES=OK")
        } finally {
            executor.shutdownNow()
        }
    }
}