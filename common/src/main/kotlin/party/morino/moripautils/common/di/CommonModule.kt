/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.di

import io.prometheus.metrics.model.registry.PrometheusRegistry
import org.koin.core.module.Module
import org.koin.dsl.module
import party.morino.moripautils.common.model.config.MoripaUtilsConfig
import party.morino.moripautils.common.observability.http.MetricsHttpServer
import party.morino.moripautils.common.observability.metrics.MetricsExporter
import party.morino.moripautils.common.observability.otlp.OtlpMetricsPusher

/**
 * Paper / Velocity 共通の Koin モジュールを生成するファクトリ
 */
object CommonModule {
    /**
     * 共通モジュールを生成する
     *
     * @param config 読み込み済みの設定 (プラットフォーム側で MoripaUtilsConfigLoader から取得する)
     * @param defaultOtlpServiceName config.conf の observability.otlp.serviceName が空のときに送る service.name。
     *   Prometheus の job ラベルになるので、スクレイプ設定の例 (minecraft-paper / minecraft-velocity) に揃える
     * @return 設定 / レジストリ / HTTP サーバー / OTLP の送信 / エクスポーターをシングルトンとして提供する Koin モジュール
     */
    fun create(
        config: MoripaUtilsConfig,
        defaultOtlpServiceName: String = PAPER_OTLP_SERVICE_NAME,
    ): Module = module {
        // 読み込み済みの設定をそのまま共有する (機能ごとの設定も取り出しやすいように個別にも登録する)
        single { config }
        single { config.observability }
        single { config.ticket }
        single { config.storage }
        single { config.worldTree }
        single { config.playtime }
        single { config.moristagram }
        // すべてのコレクターが登録する共通レジストリ
        single { PrometheusRegistry() }
        single { MetricsHttpServer() }
        single { OtlpMetricsPusher(defaultOtlpServiceName) }
        single { MetricsExporter() }
    }

    /** Paper の既定の OTLP service.name */
    const val PAPER_OTLP_SERVICE_NAME: String = "minecraft-paper"

    /** Velocity の既定の OTLP service.name */
    const val VELOCITY_OTLP_SERVICE_NAME: String = "minecraft-velocity"
}
