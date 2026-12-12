/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.playtime

import party.morino.moripautils.paper.model.playtime.PlaytimeGranularity
import party.morino.moripautils.paper.model.playtime.PlaytimeQuery
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * MineAuth の HTTP API のクエリをプレイ時間の取得条件に変換する (外部状態に依存しない純粋関数の集まり)
 *
 * MineAuth の型に依存しないため、MineAuth が無くてもテストできる。
 */
object PlaytimeQueryParser {
    /** 1 回のリクエストで取得できる最大の日数 (1 年分のグリッド) */
    const val MAX_DAYS: Long = 366

    /** from を省略したときの日数 (to を含めて 365 日) */
    private const val DEFAULT_DAYS: Long = 365

    /**
     * クエリを検証して取得条件にする
     *
     * @param from 最初の日 (yyyy-MM-dd、省略時は to の 364 日前)
     * @param to 最後の日 (yyyy-MM-dd、省略時は today)
     * @param server 絞り込むサーバー (省略時や空の場合はすべてのサーバーを合わせる)
     * @param granularity 単位 (block / day、大文字小文字は区別しない。省略時は block)
     * @param today 日本時間の今日の日付
     * @return 検証済みの取得条件
     * @throws IllegalArgumentException 日付や単位の形式が不正な場合、from が to より後の場合、期間が [MAX_DAYS] 日を超える場合
     */
    fun parse(from: String?, to: String?, server: String?, granularity: String?, today: LocalDate): PlaytimeQuery {
        val toDate = to?.let { parseDate("to", it) } ?: today
        val fromDate = from?.let { parseDate("from", it) } ?: toDate.minusDays(DEFAULT_DAYS - 1)
        require(!fromDate.isAfter(toDate)) { "from ($fromDate) must not be after to ($toDate)" }
        // 両端を含めた日数で数える
        val days = ChronoUnit.DAYS.between(fromDate, toDate) + 1
        require(days <= MAX_DAYS) { "The range must be at most $MAX_DAYS days, but was $days days" }
        return PlaytimeQuery(
            from = fromDate,
            to = toDate,
            serverId = server?.takeIf { it.isNotBlank() },
            granularity = parseGranularity(granularity),
        )
    }

    /**
     * yyyy-MM-dd 形式の日付を読み取る
     *
     * @param name エラーメッセージに使うクエリ名
     * @param value 日付の文字列
     * @return 日付
     * @throws IllegalArgumentException 形式が不正な場合
     */
    private fun parseDate(name: String, value: String): LocalDate = try {
        LocalDate.parse(value)
    } catch (e: DateTimeParseException) {
        throw IllegalArgumentException("$name must be a date in yyyy-MM-dd format, but was '$value'", e)
    }

    /**
     * 単位を読み取る
     *
     * @param value 単位の名前 (省略時は block)
     * @return 単位
     * @throws IllegalArgumentException 未知の名前の場合
     */
    private fun parseGranularity(value: String?): PlaytimeGranularity {
        if (value.isNullOrBlank()) return PlaytimeGranularity.BLOCK
        return PlaytimeGranularity.entries.firstOrNull { it.id.equals(value, ignoreCase = true) }
            ?: throw IllegalArgumentException(
                "granularity must be one of ${PlaytimeGranularity.entries.joinToString { it.id }}, but was '$value'",
            )
    }
}
