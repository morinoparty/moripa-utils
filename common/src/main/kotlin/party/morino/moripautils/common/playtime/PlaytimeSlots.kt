/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * プレイ時間を記録する 5 分の窓と 2 時間のブロックの計算 (外部状態に依存しない純粋関数の集まり)
 *
 * 窓はエポック分を 5 で割った番号 (epochMinute / 5) で表す。
 * ブロックは日本時間 (UTC+9) にそろえ、1 日がちょうど 12 ブロック (0:00, 2:00, … 22:00) になるようにする。
 * 日本時間には夏時間が無いため、固定のオフセットで計算できる (blockIndex = (epochHour + 9) / 2)。
 * 9 時間は 5 分の倍数なので、窓がブロックの境界をまたぐことはない。
 */
object PlaytimeSlots {
    /** 窓の長さ (分) */
    const val WINDOW_MINUTES: Int = 5

    /** 1 つのブロックに含まれる窓の数 (2 時間 / 5 分) */
    const val WINDOWS_PER_BLOCK: Int = 24

    /** ブロックと日の境界にそろえるタイムゾーン (日本時間) */
    val ZONE: ZoneOffset = ZoneOffset.ofHours(9)

    /** 窓の長さ (秒) */
    private const val WINDOW_SECONDS: Long = WINDOW_MINUTES * 60L

    /** ブロックの長さ (秒) */
    private const val BLOCK_SECONDS: Long = WINDOW_SECONDS * WINDOWS_PER_BLOCK

    /** UTC から日本時間へのオフセット (秒) */
    private val OFFSET_SECONDS: Long = ZONE.totalSeconds.toLong()

    /**
     * 時刻を含む窓の番号を求める
     *
     * @param instant 時刻
     * @return 窓の番号 (epochMinute / 5)
     */
    fun windowIndex(instant: Instant): Long = Math.floorDiv(instant.epochSecond, WINDOW_SECONDS)

    /**
     * 窓の開始時刻を求める
     *
     * @param windowIndex 窓の番号
     * @return 窓の開始時刻
     */
    fun windowStart(windowIndex: Long): Instant = Instant.ofEpochSecond(windowIndex * WINDOW_SECONDS)

    /**
     * 窓を含むブロックの開始時刻を求める
     *
     * @param windowIndex 窓の番号
     * @return ブロックの開始時刻 (UTC のエポック秒)
     */
    fun blockStartOf(windowIndex: Long): Long {
        val seconds = windowIndex * WINDOW_SECONDS
        // 日本時間に直してから 2 時間で切り捨て、UTC に戻す
        return Math.floorDiv(seconds + OFFSET_SECONDS, BLOCK_SECONDS) * BLOCK_SECONDS - OFFSET_SECONDS
    }

    /**
     * 窓がブロックの中で何番目かを求める
     *
     * @param windowIndex 窓の番号
     * @return ブロックの中の位置 (0 から 23。ビットマップのビット番号になる)
     */
    fun bitOf(windowIndex: Long): Int = ((windowIndex * WINDOW_SECONDS - blockStartOf(windowIndex)) / WINDOW_SECONDS).toInt()

    /**
     * ブロックが属する日本時間の日付を求める
     *
     * @param blockStart ブロックの開始時刻 (UTC のエポック秒)
     * @return 日本時間の日付
     */
    fun dateOf(blockStart: Long): LocalDate = Instant.ofEpochSecond(blockStart).atOffset(ZONE).toLocalDate()

    /**
     * 日本時間の日付が始まる時刻を求める
     *
     * @param date 日本時間の日付
     * @return その日の 0:00 (日本時間) の時刻
     */
    fun startOfDay(date: LocalDate): Instant = date.atStartOfDay(ZONE).toInstant()

    /**
     * ビットマップからプレイ時間 (分) を求める
     *
     * @param windows 接続していた窓のビットマップ
     * @return 立っているビットの数 × 5
     */
    fun minutesOf(windows: Int): Int = Integer.bitCount(windows) * WINDOW_MINUTES
}
