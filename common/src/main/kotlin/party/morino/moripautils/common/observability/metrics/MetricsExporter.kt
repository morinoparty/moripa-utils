/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.observability.metrics

import io.prometheus.metrics.model.registry.PrometheusRegistry
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import org.koin.core.component.inject
import party.morino.moripautils.common.observability.http.MetricsHttpServer
import party.morino.moripautils.common.observability.otlp.OtlpMetricsPusher

/**
 * コレクターの登録と HTTP サーバー / OTLP 送信の起動 / 停止をまとめて行うエクスポーターの入口
 *
 * プラットフォーム側のプラグインは、収集したいコレクターの一覧を [start] に渡すだけでよい。
 */
class MetricsExporter : MoripaUtilsKoinComponent {
    private val registry: PrometheusRegistry by inject()
    private val httpServer: MetricsHttpServer by inject()
    private val otlpPusher: OtlpMetricsPusher by inject()

    /** 起動済みかどうか (二重 start / stop を無視するためのガード) */
    private var isStarted: Boolean = false

    /**
     * コレクターをレジストリに登録し、OTLP の送信 (設定で有効な場合) と HTTP サーバーを起動する
     *
     * 既に起動済みの場合は何もしない。OTLP の送信は HTTP サーバーのバインドより先に始めるので、
     * ポートが使用中で HTTP サーバーだけ起動できなくても送信は続く (どちらも [stop] で止まる)。
     *
     * @param collectors 登録するコレクターの一覧
     * @throws IllegalArgumentException 同名のメトリクスが重複して登録された場合 (どのコレクターかをメッセージに含める)
     * @throws java.io.IOException HTTP サーバーのバインドに失敗した場合
     */
    fun start(collectors: List<MetricsCollector>) {
        if (isStarted) {
            return
        }
        collectors.forEach { collector ->
            try {
                collector.register(registry)
            } catch (e: IllegalArgumentException) {
                // どのコレクターで重複登録が起きたのか分かるように ID を付けて再スローする
                throw IllegalArgumentException("Failed to register metrics collector '${collector.id}': ${e.message}", e)
            }
        }
        otlpPusher.start()
        // ここから先で HTTP サーバーのバインドに失敗しても、stop() で OTLP の送信を止められるよう先に起動済みにする
        isStarted = true
        httpServer.start()
    }

    /**
     * HTTP サーバーと OTLP の送信を停止する
     *
     * 起動していない場合は何もしない。
     */
    fun stop() {
        if (!isStarted) {
            return
        }
        httpServer.stop()
        otlpPusher.stop()
        isStarted = false
    }
}
