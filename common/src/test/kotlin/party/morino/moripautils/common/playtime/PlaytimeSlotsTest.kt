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
import java.time.Instant
import java.time.LocalDate

/**
 * [PlaytimeSlots] の窓とブロックの計算のテスト
 */
class PlaytimeSlotsTest {
    @Test
    @DisplayName("Aligns blocks to JST so that a day starts at 00:00 JST")
    fun alignsBlocksToJst() {
        // 2026-12-12 23:59 JST は 22:00 JST (13:00 UTC) に始まるブロックの最後の窓
        val lastWindow = PlaytimeSlots.windowIndex(Instant.parse("2026-12-12T14:59:59Z"))
        assertEquals(Instant.parse("2026-12-12T13:00:00Z").epochSecond, PlaytimeSlots.blockStartOf(lastWindow))
        assertEquals(23, PlaytimeSlots.bitOf(lastWindow))
        assertEquals(LocalDate.of(2026, 12, 12), PlaytimeSlots.dateOf(PlaytimeSlots.blockStartOf(lastWindow)))

        // 1 秒後の 2026-12-13 00:00 JST は翌日の最初のブロックの最初の窓
        val firstWindow = PlaytimeSlots.windowIndex(Instant.parse("2026-12-12T15:00:00Z"))
        assertEquals(Instant.parse("2026-12-12T15:00:00Z").epochSecond, PlaytimeSlots.blockStartOf(firstWindow))
        assertEquals(0, PlaytimeSlots.bitOf(firstWindow))
        assertEquals(LocalDate.of(2026, 12, 13), PlaytimeSlots.dateOf(PlaytimeSlots.blockStartOf(firstWindow)))
        assertEquals(Instant.parse("2026-12-12T15:00:00Z"), PlaytimeSlots.startOfDay(LocalDate.of(2026, 12, 13)))
    }

    @Test
    @DisplayName("Places windows inside a block and counts minutes from the bitmap")
    fun placesWindowsInsideBlock() {
        // 02:07 JST (17:07 UTC の前日) は 02:00 JST に始まるブロックの 2 番目の窓
        val window = PlaytimeSlots.windowIndex(Instant.parse("2026-12-12T17:07:30Z"))
        assertEquals(Instant.parse("2026-12-12T17:00:00Z").epochSecond, PlaytimeSlots.blockStartOf(window))
        assertEquals(1, PlaytimeSlots.bitOf(window))
        assertEquals(Instant.parse("2026-12-12T17:05:00Z"), PlaytimeSlots.windowStart(window))
        // 立っているビットの数 × 5 分
        assertEquals(15, PlaytimeSlots.minutesOf(0b1011))
        assertEquals(120, PlaytimeSlots.minutesOf((1 shl 24) - 1))
    }
}
