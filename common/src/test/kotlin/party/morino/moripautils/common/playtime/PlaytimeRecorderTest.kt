/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.koin.dsl.module
import party.morino.moripautils.common.di.MoripaUtilsKoinContext
import party.morino.moripautils.common.model.config.MoripaUtilsConfig
import party.morino.moripautils.common.model.playtime.PlaytimeRecord
import java.time.Instant
import java.util.UUID
import java.util.logging.Logger

/**
 * [PlaytimeRecorder] の書き込みの間引きのテスト
 */
class PlaytimeRecorderTest {
    private val repository = RecordingRepository()

    @BeforeEach
    fun setUp() {
        MoripaUtilsKoinContext.start(
            listOf(
                module {
                    single { MoripaUtilsConfig(server = "lobby") }
                    single<PlaytimeRepository> { repository }
                    single { PlaytimeService() }
                    single { PlaytimeScope() }
                },
            ),
        )
    }

    @AfterEach
    fun tearDown() {
        MoripaUtilsKoinContext.stop()
    }

    @Test
    @DisplayName("Writes each window once per player and retries after a failure")
    fun writesEachWindowOnce() = runBlocking {
        val recorder = PlaytimeRecorder(Logger.getAnonymousLogger())
        val player = UUID.randomUUID()
        // 2026-12-13 00:05 JST の窓 (ブロックの 2 番目)
        val window = PlaytimeSlots.windowIndex(Instant.parse("2026-12-12T15:05:00Z"))

        // 失敗した書き込みは記録済みにならず、次の記録で書き込み直す
        repository.failNext = true
        recorder.record(player, window)
        recorder.record(player, window)
        recorder.record(player, window)
        recorder.record(player, window + 1)
        // 退出すると忘れるため、同じ窓でも書き込み直す
        recorder.forget(player)
        recorder.record(player, window + 1)

        val block = Instant.parse("2026-12-12T15:00:00Z").epochSecond
        assertEquals(
            listOf(PlaytimeRecord("lobby", block, 0b010), PlaytimeRecord("lobby", block, 0b100), PlaytimeRecord("lobby", block, 0b100)),
            repository.writes,
        )
    }

    /**
     * 書き込みを記録するだけのリポジトリ
     */
    private class RecordingRepository : PlaytimeRepository {
        /** 書き込まれた内容 (書き込んだ順) */
        val writes = mutableListOf<PlaytimeRecord>()

        /** 次の書き込みを失敗させるかどうか */
        var failNext = false

        override suspend fun markOnline(playerUuid: UUID, serverId: String, blockStart: Long, windows: Int) {
            if (failNext) {
                failNext = false
                error("database is down")
            }
            writes += PlaytimeRecord(serverId, blockStart, windows)
        }

        override suspend fun findBlocks(playerUuid: UUID, fromBlockStart: Long, toBlockStart: Long, serverId: String?): List<PlaytimeRecord> =
            emptyList()
    }
}
