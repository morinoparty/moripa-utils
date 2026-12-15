/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.api.playtime

import party.morino.moripautils.api.model.playtime.DailyPlaytime
import party.morino.moripautils.api.model.playtime.PlaytimeBlock
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.CompletableFuture

/**
 * プレイヤーごとのプレイ時間 (playtime 機能) を取得する API
 *
 * プレイ時間は 5 分の窓ごとに記録しており、日本時間 (JST) にそろえた 2 時間のブロック単位、または日本時間の日単位で返す。
 * サーバー (config.conf の server) を指定するとそのサーバーだけを、null にするとすべてのサーバーを合わせた値を返す。
 * 合わせるときは窓ごとに論理和を取るため、複数のサーバーに同時に接続していた時間を二重に数えない。
 *
 * プレイ時間が 0 のブロックや日は結果に含めない (グリッドの空きセルは呼び出し側で埋める)。
 * Java のプラグインからも使えるよう、結果は [CompletableFuture] で返す。
 * playtime 機能が無効な場合や MoripaUtils が有効化されていない場合は [IllegalStateException] で、
 * 範囲の終わりが始まりより前などの不正な引数は [IllegalArgumentException] で例外的に完了する。
 * 期間の長さに上限は無い (MineAuth の HTTP API だけは 366 日までに制限している)。
 */
interface PlaytimeAPI {
    /**
     * 2 時間のブロックごとのプレイ時間を取得する
     *
     * @param playerUuid プレイヤーの UUID
     * @param from この時刻以降に始まるブロックを返す (含む)
     * @param to この時刻より前に始まるブロックを返す (含まない)
     * @param serverId サーバーの識別子 (config.conf の server)。null の場合はすべてのサーバーを合わせる
     * @return ブロックの開始時刻の昇順に並んだ、プレイ時間が 0 でないブロック
     */
    fun getBlocks(playerUuid: UUID, from: Instant, to: Instant, serverId: String?): CompletableFuture<List<PlaytimeBlock>>

    /**
     * 日本時間の日ごとのプレイ時間を取得する
     *
     * @param playerUuid プレイヤーの UUID
     * @param from 最初の日 (日本時間、含む)
     * @param to 最後の日 (日本時間、含む)
     * @param serverId サーバーの識別子 (config.conf の server)。null の場合はすべてのサーバーを合わせる
     * @return 日付の昇順に並んだ、プレイ時間が 0 でない日
     */
    fun getDailyTotals(playerUuid: UUID, from: LocalDate, to: LocalDate, serverId: String?): CompletableFuture<List<DailyPlaytime>>
}
