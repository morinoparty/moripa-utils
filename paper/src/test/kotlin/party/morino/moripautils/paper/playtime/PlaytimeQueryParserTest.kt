/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.playtime

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import party.morino.moripautils.paper.model.playtime.PlaytimeGranularity
import party.morino.moripautils.paper.model.playtime.PlaytimeQuery
import java.time.LocalDate

/**
 * [PlaytimeQueryParser] のクエリの検証のテスト
 */
class PlaytimeQueryParserTest {
    private val today = LocalDate.of(2026, 12, 13)

    @Test
    @DisplayName("Defaults to the last 365 days in blocks across all servers")
    fun defaultsToLastYear() {
        assertEquals(
            PlaytimeQuery(LocalDate.of(2025, 12, 14), today, null, PlaytimeGranularity.BLOCK),
            PlaytimeQueryParser.parse(null, null, " ", null, today),
        )
        assertEquals(
            PlaytimeQuery(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "main", PlaytimeGranularity.DAY),
            PlaytimeQueryParser.parse("2026-01-01", "2026-01-31", "main", "DAY", today),
        )
    }

    @Test
    @DisplayName("Accepts up to 366 days and rejects longer or invalid ranges")
    fun rejectsInvalidRanges() {
        // 両端を含めて 366 日 (閏年の 1 年分) までは受け付ける
        PlaytimeQueryParser.parse("2028-01-01", "2028-12-31", null, null, today)
        assertThrows<IllegalArgumentException> { PlaytimeQueryParser.parse("2025-12-30", "2026-12-31", null, null, today) }
        assertThrows<IllegalArgumentException> { PlaytimeQueryParser.parse("2026-02-01", "2026-01-01", null, null, today) }
        assertThrows<IllegalArgumentException> { PlaytimeQueryParser.parse("2026/01/01", null, null, null, today) }
        assertThrows<IllegalArgumentException> { PlaytimeQueryParser.parse(null, null, null, "week", today) }
    }
}
