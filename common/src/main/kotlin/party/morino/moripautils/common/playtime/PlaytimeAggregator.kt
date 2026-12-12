/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import party.morino.moripautils.api.model.playtime.DailyPlaytime
import party.morino.moripautils.api.model.playtime.PlaytimeBlock
import party.morino.moripautils.common.model.playtime.PlaytimeRecord
import java.time.Instant

/**
 * データベースの行をブロックごと / 日ごとのプレイ時間にまとめる (外部状態に依存しない純粋関数の集まり)
 */
object PlaytimeAggregator {
    /**
     * 行をブロックごとのプレイ時間にまとめる
     *
     * 同じブロックに複数のサーバーの行がある場合は、窓ごとに論理和を取ってから数える。
     * 同時に複数のサーバーへ接続していた時間を二重に数えないためである。
     *
     * @param records まとめる行 (1 つのサーバーだけの場合はブロックごとに 1 行)
     * @return ブロックの開始時刻の昇順に並んだ、プレイ時間が 0 でないブロック
     */
    fun blocks(records: List<PlaytimeRecord>): List<PlaytimeBlock> = records
        .groupBy { it.blockStart }
        .map { (blockStart, rows) -> blockStart to rows.fold(0) { windows, row -> windows or row.windows } }
        .filter { (_, windows) -> windows != 0 }
        .sortedBy { (blockStart, _) -> blockStart }
        .map { (blockStart, windows) -> PlaytimeBlock(Instant.ofEpochSecond(blockStart), PlaytimeSlots.minutesOf(windows)) }

    /**
     * 行を日本時間の日ごとのプレイ時間にまとめる
     *
     * @param records まとめる行
     * @return 日付の昇順に並んだ、プレイ時間が 0 でない日 (その日の 12 ブロックの合計)
     */
    fun daily(records: List<PlaytimeRecord>): List<DailyPlaytime> = blocks(records)
        // blocks は開始時刻の昇順なので、groupBy の結果も日付の昇順になる
        .groupBy { PlaytimeSlots.dateOf(it.blockStart.epochSecond) }
        .map { (date, blocks) -> DailyPlaytime(date, blocks.sumOf { it.minutes }) }
}
