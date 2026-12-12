/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.model.playtime

import java.time.LocalDate

/**
 * MineAuth の HTTP API で受け取ったプレイ時間の取得条件 (検証済み)
 *
 * @property from 最初の日 (日本時間、含む)
 * @property to 最後の日 (日本時間、含む)
 * @property serverId 絞り込むサーバー (null の場合はすべてのサーバーを合わせる)
 * @property granularity 返す単位
 */
data class PlaytimeQuery(
    val from: LocalDate,
    val to: LocalDate,
    val serverId: String?,
    val granularity: PlaytimeGranularity,
)
