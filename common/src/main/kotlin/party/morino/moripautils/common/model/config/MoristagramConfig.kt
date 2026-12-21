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
 * もりすたぐらむ (moristagram 機能) の設定
 *
 * クライアント mod の要求に応じて、撮影したときのサーバー名や座標に署名した撮影トークンを発行する。
 * トークンのサーバー名には config.conf の server を使うため、サーバーごとに必ず別の server を設定すること。
 *
 * @property enabled moristagram 機能を有効にするかどうか (Paper のみ)。false の場合はチャンネルを登録せず、鍵も作らない
 * @property moripathOrigin 画像の送信先として mod に渡す moripath のオリジン (例: https://moripath.example.com)。末尾の / やパスは付けない
 * @property tokenLifetimeSeconds 撮影トークンの有効期限 (秒)。1 以上でなければならない
 * @throws IllegalArgumentException 有効なのに moripathOrigin が http(s) のオリジンでない場合、または tokenLifetimeSeconds が 1 未満の場合
 */
@Serializable
data class MoristagramConfig(
    val enabled: Boolean = false,
    val moripathOrigin: String = "",
    val tokenLifetimeSeconds: Int = 900,
) {
    init {
        // 期限が 0 以下だと、発行した時点で使えないトークンになる
        require(tokenLifetimeSeconds >= 1) {
            "moristagram.tokenLifetimeSeconds must be at least 1, but was $tokenLifetimeSeconds"
        }
        // 無効のままなら moripathOrigin は空でよい (既定の config.conf をそのまま読めるようにする)
        if (enabled) {
            require(ORIGIN_PATTERN.matches(moripathOrigin)) {
                "moristagram.moripathOrigin must be an http(s) origin without a path when moristagram is enabled, but was '$moripathOrigin'"
            }
        }
    }

    companion object {
        /** オリジンとして指定できる値のパターン (スキームとホスト、ポートだけ。mod が API のパスをつなげるため末尾の / も許さない) */
        private val ORIGIN_PATTERN: Regex = Regex("^https?://[^/?#\\s]+$")
    }
}
