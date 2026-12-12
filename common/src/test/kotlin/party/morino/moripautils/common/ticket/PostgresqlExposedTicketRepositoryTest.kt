/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.ticket

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertTrue
import org.testcontainers.junit.jupiter.Testcontainers
import party.morino.moripautils.common.database.MoripaUtilsDatabase
import party.morino.moripautils.common.database.PostgresqlTestDatabase

/**
 * [ExposedTicketRepositoryTest] と同じテストを PostgreSQL のコンテナで実行する (Docker が無い環境ではスキップする)
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgresqlExposedTicketRepositoryTest : ExposedTicketRepositoryTest() {
    override fun createDatabase(): MoripaUtilsDatabase = PostgresqlTestDatabase.create(tempDir)

    override fun assertCreatedInConfiguredLocation() {
        // database.postgresql.schema で指定したスキーマ (テストごとに作るもの) に tickets テーブルが作られている
        val created = runBlocking {
            database.query {
                exec(
                    "SELECT 1 FROM information_schema.tables WHERE table_schema = current_schema() AND table_schema LIKE 'test_%' AND table_name = 'tickets'",
                ) { it.next() } ?: false
            }
        }
        assertTrue(created)
    }
}
