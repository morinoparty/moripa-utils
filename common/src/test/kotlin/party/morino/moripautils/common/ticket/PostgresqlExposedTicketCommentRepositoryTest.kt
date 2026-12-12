/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.ticket

import org.testcontainers.junit.jupiter.Testcontainers
import party.morino.moripautils.common.database.MoripaUtilsDatabase
import party.morino.moripautils.common.database.PostgresqlTestDatabase

/**
 * [ExposedTicketCommentRepositoryTest] と同じテストを PostgreSQL のコンテナで実行する (Docker が無い環境ではスキップする)
 */
@Testcontainers(disabledWithoutDocker = true)
class PostgresqlExposedTicketCommentRepositoryTest : ExposedTicketCommentRepositoryTest() {
    override fun createDatabase(): MoripaUtilsDatabase = PostgresqlTestDatabase.create(tempDir)
}
