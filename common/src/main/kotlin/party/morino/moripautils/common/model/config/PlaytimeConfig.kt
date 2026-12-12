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
 * プレイ時間の記録 (playtime 機能) の設定
 *
 * プレイヤーの接続を 5 分の窓ごとに、共有データベースの playtime_blocks テーブルへ記録する。
 * サーバーは config.conf の server で区別するため、同じデータベースを共有するサーバーにはそれぞれ別の server を設定すること。
 *
 * @property enabled playtime 機能を有効にするかどうか (Paper のみ)。false の場合は記録もせず、テーブルも用意しない
 */
@Serializable
data class PlaytimeConfig(
    val enabled: Boolean = true,
)
