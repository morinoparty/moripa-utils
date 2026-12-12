/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.api.model.playtime

import java.time.Instant

/**
 * 2 時間のブロック 1 つ分のプレイ時間
 *
 * ブロックは日本時間 (JST, UTC+9) の 0:00, 2:00, … 22:00 から始まる 2 時間で、1 日はちょうど 12 ブロックになる。
 * ブロックは 5 分の窓 24 個に分かれ、プレイヤーが一瞬でも接続していた窓を 5 分として数える。
 *
 * @property blockStart ブロックの開始時刻
 * @property minutes プレイ時間 (分)。接続していた窓の数 × 5 で、0 から 120 まで
 */
data class PlaytimeBlock(
    val blockStart: Instant,
    val minutes: Int,
)
