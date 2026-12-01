/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.observability.otlp

import io.prometheus.metrics.exporter.opentelemetry.OpenTelemetryExporter
import io.prometheus.metrics.model.registry.PrometheusRegistry
import org.koin.core.component.inject
import party.morino.moripautils.common.BuildConstants
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.common.model.config.MoripaUtilsConfig

/**
 * 共通レジストリのメトリクスを OTLP で定期的に送信 (push) する
 *
 * 送信は client_java の [OpenTelemetryExporter] (同梱の OpenTelemetry SDK の PeriodicMetricReader) が
 * 別スレッドで行うので、メインスレッドは止めない。送信の失敗 (接続できない、401 など) は SDK が
 * java.util.logging に警告を出すだけで、次の周期にまた送る。
 *
 * resource 属性は Prometheus の pull と同じラベルになるように付ける:
 * service.name は job、service.instance.id (= config.conf の server) は instance になる。
 *
 * @property defaultServiceName config.conf の serviceName が空のときに使う service.name (プラットフォームごとに異なる)
 */
class OtlpMetricsPusher(
    private val defaultServiceName: String,
) : MoripaUtilsKoinComponent {
    private val config: MoripaUtilsConfig by inject()
    private val registry: PrometheusRegistry by inject()

    /** 送信中のエクスポーター (停止中は null) */
    private var exporter: OpenTelemetryExporter? = null

    /** 送信中かどうか */
    val isRunning: Boolean
        get() = exporter != null

    /**
     * 設定で有効なら送信を開始する
     *
     * 無効な場合や既に送信中の場合は何もしない。
     *
     * @return 送信を開始した (または既に送信中) なら true、設定で無効なら false
     */
    fun start(): Boolean {
        val otlp = config.observability.otlp
        if (!otlp.enabled) {
            return false
        }
        if (exporter != null) {
            return true
        }
        val builder = OpenTelemetryExporter.builder()
            .registry(registry)
            .protocol(otlp.protocol)
            .endpoint(otlp.endpoint)
            .intervalSeconds(otlp.intervalSeconds)
            .timeoutSeconds(otlp.timeoutSeconds)
            .serviceName(otlp.serviceName.ifEmpty { defaultServiceName })
            .serviceInstanceId(config.server)
            .serviceVersion(BuildConstants.VERSION)
            // Prometheus 形式のメトリクス名 (minecraft_players_online など) をそのまま送り、
            // pull と同じ PromQL / ダッシュボードで扱えるようにする
            .preserveNames(true)
        otlp.resourceAttributes.forEach { (key, value) -> builder.resourceAttribute(key, value) }
        otlp.headers.forEach { (key, value) -> builder.header(key, value) }
        if (otlp.token.isNotEmpty()) {
            builder.header(AUTHORIZATION_HEADER, "Bearer ${otlp.token}")
        }
        exporter = builder.buildAndStart()
        return true
    }

    /**
     * 送信を停止する
     *
     * 停止時に未送信のメトリクスを 1 回送る (SDK の shutdown の挙動)。送信していない場合は何もしない。
     */
    fun stop() {
        exporter?.close()
        exporter = null
    }

    private companion object {
        /** Bearer トークンを載せるヘッダー名 */
        const val AUTHORIZATION_HEADER = "Authorization"
    }
}
