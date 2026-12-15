/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import org.testcontainers.junit.jupiter.Testcontainers
import party.morino.moripautils.common.database.MoripaUtilsDatabase
import party.morino.moripautils.common.database.MysqlTestDatabase

/**
 * [ExposedPlaytimeRepositoryTest] と同じテストを MySQL のコンテナで実行する (Docker が無い環境ではスキップする)
 *
 * upsert は MySQL だけ構文 (ON DUPLICATE KEY UPDATE) が異なるため、MySQL でも確かめる。
 */
@Testcontainers(disabledWithoutDocker = true)
class MysqlExposedPlaytimeRepositoryTest : ExposedPlaytimeRepositoryTest() {
    override fun createDatabase(): MoripaUtilsDatabase = MysqlTestDatabase.create(tempDir)
}
