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
 * MineAuth の HTTP API で返す、1 ブロックまたは 1 日分のプレイ時間
 *
 * @property start ブロックの開始時刻 (granularity = block では ISO-8601 形式の UTC) または日付 (granularity = day では yyyy-MM-dd の日本時間の日付)
 * @property minutes プレイ時間 (分)
 */
@Serializable
data class PlaytimeEntryResponse(
    val start: String,
    val minutes: Int,
)
