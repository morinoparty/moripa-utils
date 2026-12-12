/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.model.playtime

/**
 * MineAuth の HTTP API で返すプレイ時間の単位
 *
 * @property id クエリ (granularity) とレスポンスで使う名前
 */
enum class PlaytimeGranularity(val id: String) {
    /** 日本時間にそろえた 2 時間のブロックごと */
    BLOCK("block"),

    /** 日本時間の日ごと */
    DAY("day"),
}
