/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.observability.otlp

import com.sun.net.httpserver.HttpServer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.koin.core.component.inject
import party.morino.moripautils.common.di.CommonModule
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.common.di.MoripaUtilsKoinContext
import party.morino.moripautils.common.model.config.HttpServerConfig
import party.morino.moripautils.common.model.config.MoripaUtilsConfig
import party.morino.moripautils.common.model.config.ObservabilityConfig
import party.morino.moripautils.common.model.config.OtlpConfig
import party.morino.moripautils.common.observability.metrics.JvmMetricsCollector
import party.morino.moripautils.common.observability.metrics.MetricsExporter
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class OtlpMetricsPusherTest : MoripaUtilsKoinComponent {

    private val exporter: MetricsExporter by inject()
    private val pusher: OtlpMetricsPusher by inject()

    /** 受け取ったリクエスト (パスと Authorization ヘッダー) */
    private data class ReceivedRequest(val path: String, val authorization: String?, val bodySize: Int)

    /** OTLP の受信口の代わりに使うローカルの HTTP サーバー */
    private var collector: HttpServer? = null

    @AfterEach
    fun tearDown() {
        exporter.stop()
        MoripaUtilsKoinContext.stop()
        collector?.stop(0)
    }

    /** 受け取ったリクエストを積むスタブの受信口を起動し、そのベース URL を返す */
    private fun startStubCollector(received: LinkedBlockingQueue<ReceivedRequest>): String {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val body = exchange.requestBody.readAllBytes()
            received.add(ReceivedRequest(exchange.requestURI.path, exchange.requestHeaders.getFirst("Authorization"), body.size))
            exchange.sendResponseHeaders(200, -1)
            exchange.close()
        }
        server.start()
        collector = server
        return "http://127.0.0.1:${server.address.port}"
    }

    private fun startKoin(otlp: OtlpConfig) {
        // HTTP サーバーはポート 0 で空いているポートに逃がす
        val config = MoripaUtilsConfig(
            observability = ObservabilityConfig(http = HttpServerConfig(port = 0), otlp = otlp),
        )
        MoripaUtilsKoinContext.start(listOf(CommonModule.create(config)))
    }

    @Test
    @DisplayName("Pushes metrics to /v1/metrics with the bearer token")
    fun pushesMetricsWithBearerToken() {
        val received = LinkedBlockingQueue<ReceivedRequest>()
        val endpoint = startStubCollector(received)
        startKoin(OtlpConfig(enabled = true, endpoint = endpoint, token = "test-token", intervalSeconds = 1))

        exporter.start(listOf(JvmMetricsCollector()))
        assertTrue(pusher.isRunning)

        // 送信間隔 (1 秒) の数倍待てば最初の送信が届く
        val request = received.poll(15, TimeUnit.SECONDS)
        assertNotNull(request, "no OTLP request was received")
        assertEquals("/v1/metrics", request!!.path)
        assertEquals("Bearer test-token", request.authorization)
        assertTrue(request.bodySize > 0)
    }

    @Test
    @DisplayName("Does not push when otlp is disabled")
    fun doesNotPushWhenDisabled() {
        startKoin(OtlpConfig())

        exporter.start(listOf(JvmMetricsCollector()))

        assertFalse(pusher.isRunning)
    }

    @Test
    @DisplayName("Stop ends pushing and double stop is a no-op")
    fun stopEndsPushing() {
        val received = LinkedBlockingQueue<ReceivedRequest>()
        val endpoint = startStubCollector(received)
        startKoin(OtlpConfig(enabled = true, endpoint = endpoint, intervalSeconds = 1))
        exporter.start(listOf(JvmMetricsCollector()))

        exporter.stop()
        assertFalse(pusher.isRunning)
        exporter.stop()
    }
}
