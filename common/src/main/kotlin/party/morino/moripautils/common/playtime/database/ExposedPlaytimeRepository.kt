/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime.database

import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.bitwiseOr
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert
import org.koin.core.component.inject
import party.morino.moripautils.common.database.MoripaUtilsDatabase
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.common.model.playtime.PlaytimeRecord
import party.morino.moripautils.common.playtime.PlaytimeRepository
import java.util.UUID

/**
 * 共有データベース ([MoripaUtilsDatabase]) の playtime_blocks テーブルにプレイ時間を保存するリポジトリ
 *
 * Exposed の DSL だけを使うため、SQLite / MySQL / PostgreSQL のどれでも同じように動く。
 * テーブルは最初の操作時に [PlaytimeDatabaseSchema] が (無ければ) 作成する。
 */
class ExposedPlaytimeRepository :
    PlaytimeRepository,
    MoripaUtilsKoinComponent {
    private val database: MoripaUtilsDatabase by inject()
    private val schema: PlaytimeDatabaseSchema by inject()

    override suspend fun markOnline(playerUuid: UUID, serverId: String, blockStart: Long, windows: Int) {
        dbQuery {
            // 既に行があれば windows = windows | (挿入しようとした値) にする
            // (ON CONFLICT DO UPDATE / ON DUPLICATE KEY UPDATE。読み出してから書き込まないので、重複した書き込みも無害)
            PlaytimeBlocksTable.upsert(
                onUpdate = {
                    it[PlaytimeBlocksTable.windows] = PlaytimeBlocksTable.windows bitwiseOr insertValue(PlaytimeBlocksTable.windows)
                },
            ) {
                it[PlaytimeBlocksTable.playerUuid] = playerUuid.toString()
                it[PlaytimeBlocksTable.serverId] = serverId
                it[PlaytimeBlocksTable.blockStart] = blockStart
                it[PlaytimeBlocksTable.windows] = windows
            }
        }
    }

    override suspend fun findBlocks(
        playerUuid: UUID,
        fromBlockStart: Long,
        toBlockStart: Long,
        serverId: String?,
    ): List<PlaytimeRecord> = dbQuery {
        val statement = PlaytimeBlocksTable.selectAll().where {
            (PlaytimeBlocksTable.playerUuid eq playerUuid.toString()) and
                (PlaytimeBlocksTable.blockStart greaterEq fromBlockStart) and
                (PlaytimeBlocksTable.blockStart less toBlockStart)
        }
        // サーバーが指定されたときだけ絞り込む (null はすべてのサーバーを合わせる)
        serverId?.let { id -> statement.andWhere { PlaytimeBlocksTable.serverId eq id } }
        statement.map {
            PlaytimeRecord(
                serverId = it[PlaytimeBlocksTable.serverId],
                blockStart = it[PlaytimeBlocksTable.blockStart],
                windows = it[PlaytimeBlocksTable.windows],
            )
        }
    }

    /**
     * テーブルを用意してからトランザクションを実行する
     *
     * @param T 処理の戻り値の型
     * @param block トランザクション内で実行する処理
     * @return 処理の結果
     */
    private suspend fun <T> dbQuery(block: JdbcTransaction.() -> T): T {
        schema.ensureCreated()
        return database.query(block)
    }
}
