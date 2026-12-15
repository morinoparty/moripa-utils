/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.model.config

import kotlinx.serialization.Serializable

/**
 * メトリクスを OTLP で送信 (push) する設定
 *
 * Prometheus からスクレイプできない場所 (WireGuard の外など) のサーバーから、OpenTelemetry Collector へ
 * メトリクスを送るために使う。HTTP サーバー ([ObservabilityConfig.http]) によるスクレイプとは独立して動き、併用できる。
 *
 * @property enabled OTLP での送信を有効にするかどうか
 * @property endpoint 送信先のベース URL (例: https://otel.example.com)。
 *   protocol が http/protobuf の場合は末尾に /v1/metrics が自動で付く
 * @property protocol 送信に使うプロトコル (http/protobuf または grpc)
 * @property token 送信先が要求する Bearer トークン。空なら Authorization ヘッダーを付けない
 * @property headers 追加で付ける HTTP ヘッダー (トークン以外の認証方式などに使う)
 * @property intervalSeconds 送信間隔 (秒)。1 以上でなければならない
 * @property timeoutSeconds 1 回の送信のタイムアウト (秒)。1 以上でなければならない
 * @property serviceName OTLP の service.name。Prometheus では job ラベルになる。
 *   空ならプラットフォームの既定 (Paper: minecraft-paper / Velocity: minecraft-velocity) を使う
 * @property resourceAttributes 追加で付ける resource 属性 (例: deployment.environment.name)
 * @throws IllegalArgumentException 有効なのに endpoint が http(s) の URL でない場合、protocol が不正な場合、
 *   intervalSeconds / timeoutSeconds が 1 未満の場合
 */
@Serializable
data class OtlpConfig(
    val enabled: Boolean = false,
    val endpoint: String = "",
    val protocol: String = PROTOCOL_HTTP_PROTOBUF,
    val token: String = "",
    val headers: Map<String, String> = emptyMap(),
    val intervalSeconds: Int = 30,
    val timeoutSeconds: Int = 10,
    val serviceName: String = "",
    val resourceAttributes: Map<String, String> = emptyMap(),
) {
    init {
        // kotlinx.serialization はデコード時にも init ブロックを実行するので、config.conf の値もここで検証される
        require(protocol in SUPPORTED_PROTOCOLS) {
            "observability.otlp.protocol must be one of $SUPPORTED_PROTOCOLS, but was '$protocol'"
        }
        require(intervalSeconds >= 1) {
            "observability.otlp.intervalSeconds must be at least 1, but was $intervalSeconds"
        }
        require(timeoutSeconds >= 1) {
            "observability.otlp.timeoutSeconds must be at least 1, but was $timeoutSeconds"
        }
        // 無効のままなら endpoint は空でよい (既定の config.conf をそのまま読めるようにする)
        if (enabled) {
            require(endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
                "observability.otlp.endpoint must be an http(s) URL when otlp is enabled, but was '$endpoint'"
            }
        }
    }

    companion object {
        /** OTLP/HTTP (protobuf)。リバースプロキシ越しでも通しやすいので既定にする */
        const val PROTOCOL_HTTP_PROTOBUF: String = "http/protobuf"

        /** OTLP/gRPC */
        const val PROTOCOL_GRPC: String = "grpc"

        /** 指定できるプロトコル */
        val SUPPORTED_PROTOCOLS: Set<String> = setOf(PROTOCOL_HTTP_PROTOBUF, PROTOCOL_GRPC)
    }
}
