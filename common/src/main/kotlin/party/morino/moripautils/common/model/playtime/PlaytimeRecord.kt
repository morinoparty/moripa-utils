/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.model.playtime

/**
 * playtime_blocks テーブルの 1 行 (1 人のプレイヤーの、1 つのサーバーでの 2 時間のブロック 1 つ分)
 *
 * @property serverId サーバーの識別子 (config.conf の server)
 * @property blockStart ブロックの開始時刻 (UTC のエポック秒。日本時間の偶数時ちょうど)
 * @property windows 接続していた 5 分の窓のビットマップ (ビット 0 がブロックの最初の 5 分。24 ビットを使う)
 */
data class PlaytimeRecord(
    val serverId: String,
    val blockStart: Long,
    val windows: Int,
)
