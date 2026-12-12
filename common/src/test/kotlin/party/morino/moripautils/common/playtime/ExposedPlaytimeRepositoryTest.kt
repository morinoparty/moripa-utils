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
import org.junit.jupiter.api.io.TempDir
import org.koin.dsl.module
import party.morino.moripautils.common.database.MoripaUtilsDatabase
import party.morino.moripautils.common.di.MoripaUtilsKoinContext
import party.morino.moripautils.common.model.config.DatabaseConfig
import party.morino.moripautils.common.model.config.SqliteConfig
import party.morino.moripautils.common.model.playtime.PlaytimeRecord
import party.morino.moripautils.common.playtime.database.ExposedPlaytimeRepository
import party.morino.moripautils.common.playtime.database.PlaytimeDatabaseSchema
import java.nio.file.Path
import java.util.UUID

/**
 * [ExposedPlaytimeRepository] を一時ディレクトリの SQLite ファイル (共有データベース) で動かすテスト
 */
open class ExposedPlaytimeRepositoryTest {
    @TempDir
    lateinit var tempDir: Path

    protected lateinit var database: MoripaUtilsDatabase

    @BeforeEach
    fun setUp() {
        database = createDatabase()
        MoripaUtilsKoinContext.start(
            listOf(
                module {
                    single { database }
                    single { PlaytimeDatabaseSchema() }
                },
            ),
        )
    }

    /**
     * テストに使う空の共有データベースを生成する (既定は一時ディレクトリの SQLite ファイル)
     *
     * @return 接続前の共有データベース
     */
    protected open fun createDatabase(): MoripaUtilsDatabase = MoripaUtilsDatabase(DatabaseConfig(sqlite = SqliteConfig(file = "moripa-utils.db")), tempDir)

    @AfterEach
    fun tearDown() {
        database.close()
        MoripaUtilsKoinContext.stop()
    }

    @Test
    @DisplayName("ORs window bits into existing rows and queries by range and server")
    fun upsertsWithOrAndQueries() = runBlocking {
        val repository = ExposedPlaytimeRepository()
        val alice = UUID.randomUUID()
        val bob = UUID.randomUUID()

        // 同じ行への書き込みはビットの論理和になり、同じビットを重ねて書いても変わらない
        repository.markOnline(alice, "main", BLOCK, 0b001)
        repository.markOnline(alice, "main", BLOCK, 0b100)
        repository.markOnline(alice, "main", BLOCK, 0b100)
        // サーバーやブロックが違えば別の行になる
        repository.markOnline(alice, "lobby", BLOCK, 0b010)
        repository.markOnline(alice, "main", BLOCK + BLOCK_SECONDS, 1 shl 23)
        repository.markOnline(bob, "main", BLOCK, 0b1)

        assertEquals(
            setOf(
                PlaytimeRecord("main", BLOCK, 0b101),
                PlaytimeRecord("lobby", BLOCK, 0b010),
                PlaytimeRecord("main", BLOCK + BLOCK_SECONDS, 1 shl 23),
            ),
            repository.findBlocks(alice, BLOCK, BLOCK + 2 * BLOCK_SECONDS, null).toSet(),
        )
        // 終わりは含まず、サーバーで絞り込める
        assertEquals(listOf(PlaytimeRecord("main", BLOCK, 0b101)), repository.findBlocks(alice, BLOCK, BLOCK + BLOCK_SECONDS, "main"))
        assertEquals(emptyList<PlaytimeRecord>(), repository.findBlocks(bob, BLOCK + 1, BLOCK + BLOCK_SECONDS, null))
    }

    companion object {
        /** テストで使うブロックの開始時刻 (2026-12-12 22:00 JST) */
        private const val BLOCK = 1_797_080_400L

        /** ブロックの長さ (秒) */
        private const val BLOCK_SECONDS = 7_200L
    }
}
