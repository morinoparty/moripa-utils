/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import party.morino.moripautils.api.model.playtime.DailyPlaytime
import party.morino.moripautils.api.model.playtime.PlaytimeBlock
import party.morino.moripautils.common.model.playtime.PlaytimeRecord
import java.time.Instant
import java.time.LocalDate

/**
 * [PlaytimeAggregator] のブロックごと / 日ごとの集計のテスト
 */
class PlaytimeAggregatorTest {
    /** 2026-12-12 22:00 JST に始まるブロック */
    private val lateBlock = Instant.parse("2026-12-12T13:00:00Z").epochSecond

    /** 2026-12-13 00:00 JST に始まるブロック */
    private val nextDayBlock = Instant.parse("2026-12-12T15:00:00Z").epochSecond

    /** 2026-12-12 00:00 JST に始まるブロック */
    private val earlyBlock = Instant.parse("2026-12-11T15:00:00Z").epochSecond

    @Test
    @DisplayName("Merges servers per window so simultaneous play is counted once")
    fun mergesServersPerWindow() {
        val records = listOf(
            PlaytimeRecord("lobby", lateBlock, 0b0011),
            // 窓 1 は lobby と重なっているため、合わせると 3 つの窓 (15 分) になる
            PlaytimeRecord("main", lateBlock, 0b0110),
            PlaytimeRecord("main", earlyBlock, 0b1),
        )

        assertEquals(
            listOf(
                PlaytimeBlock(Instant.ofEpochSecond(earlyBlock), 5),
                PlaytimeBlock(Instant.ofEpochSecond(lateBlock), 15),
            ),
            PlaytimeAggregator.blocks(records),
        )
    }

    @Test
    @DisplayName("Sums merged blocks per JST day")
    fun sumsPerJstDay() {
        val records = listOf(
            PlaytimeRecord("main", earlyBlock, 0b1),
            PlaytimeRecord("main", lateBlock, 0b11),
            PlaytimeRecord("lobby", lateBlock, 0b11),
            PlaytimeRecord("main", nextDayBlock, 0b111),
        )

        assertEquals(
            listOf(DailyPlaytime(LocalDate.of(2026, 12, 12), 15), DailyPlaytime(LocalDate.of(2026, 12, 13), 15)),
            PlaytimeAggregator.daily(records),
        )
    }
}
