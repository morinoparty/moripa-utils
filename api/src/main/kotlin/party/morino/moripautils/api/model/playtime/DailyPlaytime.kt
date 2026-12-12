/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.api.model.playtime

import java.time.LocalDate

/**
 * 日本時間 (JST) の 1 日分のプレイ時間
 *
 * @property date 日本時間の日付
 * @property minutes プレイ時間 (分)。その日の 12 ブロックの合計で、0 から 1440 まで
 */
data class DailyPlaytime(
    val date: LocalDate,
    val minutes: Int,
)
