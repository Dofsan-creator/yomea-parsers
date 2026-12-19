package org.koitharu.kotatsu.parsers.site.fr

import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import java.io.IOException
import java.net.ServerSocket
import java.net.InetAddress
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlin.system.measureTimeMillis

internal class ScanMangaCoverTimeoutTest {

    @Test
    fun interruptsSlowResponseBody() {

        ServerSocket(
            0,
            1,
            InetAddress.getByName("127.0.0.1")
        ).use { server ->

            val worker = thread(isDaemon = true) {
                try {
                    server.accept().use { socket ->

                        socket.soTimeout = 5000

                        val reader =
                            socket.getInputStream()
                                .bufferedReader()

                        while (true) {
                            val line =
                                reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }

                        val output =
                            socket.getOutputStream()

                        output.write(
                            (
                                "HTTP/1.1 200 OK\r\n" +
                                "Content-Type: text/html\r\n" +
                                "Content-Length: 100\r\n" +
                                "Connection: close\r\n\r\n" +
                                "<html>"
                            ).toByteArray()
                        )

                        output.flush()

                        Thread.sleep(10000)
                    }
                } catch (_: Exception) {
                    // Expected during cleanup.
                }
            }

            val client = OkHttpClient.Builder()
                .callTimeout(2, TimeUnit.SECONDS)
                .readTimeout(2, TimeUnit.SECONDS)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()

            try {
                val request = Request.Builder()
                    .url(
                        "http://127.0.0.1:" +
                        server.localPort + "/slow"
                    )
                    .build()

                val elapsed = measureTimeMillis {

                    assertThrows(IOException::class.java) {
                        client.newCall(request)
                            .execute().use {
                                it.body.string()
                            }
                    }
                }

                println("TIMEOUT_MS=$elapsed")

                assertTrue(
                    elapsed in 1500L..4500L,
                    "Unexpected timeout: $elapsed ms"
                )

                println("TIMEOUT_RESEAU_OK=True")

            } finally {
                client.dispatcher.cancelAll()
                client.connectionPool.evictAll()
                client.dispatcher.executorService.shutdown()
                worker.interrupt()
                server.close()
                worker.join(1000)
            }
        }
    }
}