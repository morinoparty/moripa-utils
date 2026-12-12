/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.model.playtime

import kotlinx.serialization.Serializable

/**
 * MineAuth の HTTP API で返すプレイ時間のレスポンス
 *
 * プレイ時間が 0 のブロックや日は [entries] に含めない (グリッドの空きセルは呼び出し側で埋める)。
 *
 * @property playerUuid プレイヤーの UUID
 * @property server 絞り込んだサーバー (すべてのサーバーを合わせた場合は null)
 * @property from 最初の日 (yyyy-MM-dd の日本時間の日付、含む)
 * @property to 最後の日 (yyyy-MM-dd の日本時間の日付、含む)
 * @property granularity 単位 (block / day)
 * @property totalMinutes 期間全体のプレイ時間 (分)
 * @property entries 開始時刻の昇順に並んだ、プレイ時間が 0 でないブロックまたは日
 */
@Serializable
data class PlaytimeResponse(
    val playerUuid: String,
    val server: String?,
    val from: String,
    val to: String,
    val granularity: String,
    val totalMinutes: Int,
    val entries: List<PlaytimeEntryResponse>,
)
