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
import org.junit.jupiter.api.extension.ExtendWith
import party.morino.moripautils.api.MoripaUtilsPaperAPI
import party.morino.moripautils.api.model.playtime.PlaytimeBlock
import party.morino.moripautils.common.playtime.PlaytimeSlots
import party.morino.moripautils.paper.MoripaUtilsTest
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * 参加したプレイヤーが記録され、公開 API (MoripaUtilsPaperAPI.playtime) から読み出せることを検証する
 */
@ExtendWith(MoripaUtilsTest::class)
class PlaytimeRecordingTest {
    @Test
    @DisplayName("Records a joined player and returns the window through the public API")
    fun recordsJoinedPlayer() {
        val player = MoripaUtilsTest.server.addPlayer()
        val api = MoripaUtilsPaperAPI.getInstance().playtime
        val now = Instant.now()
        val blockStart = Instant.ofEpochSecond(PlaytimeSlots.blockStartOf(PlaytimeSlots.windowIndex(now)))
        val range = { api.getBlocks(player.uniqueId, blockStart, blockStart.plus(Duration.ofHours(2)), null).get(5, TimeUnit.SECONDS) }

        // 書き込みは I/O スレッドで非同期に行われるため、反映されるまで待つ
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        var blocks = range()
        while (blocks.isEmpty() && System.nanoTime() < deadline) {
            Thread.sleep(POLL_INTERVAL_MILLIS)
            blocks = range()
        }

        // 窓の境界をまたいだ場合はタイマーがもう 1 つの窓を記録しうるため、5 分以上であることを確かめる
        val block = blocks.single()
        assertEquals(blockStart, block.blockStart)
        assertEquals(true, block.minutes >= PlaytimeSlots.WINDOW_MINUTES, "$block")
        assertEquals(listOf(block.minutes), blocks.map(PlaytimeBlock::minutes))
    }

    companion object {
        /** 書き込みの反映を確かめる間隔 */
        private const val POLL_INTERVAL_MILLIS = 50L
    }
}
