/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.database

import org.testcontainers.mysql.MySQLContainer
import party.morino.moripautils.common.model.config.DatabaseConfig
import party.morino.moripautils.common.model.config.DatabaseType
import party.morino.moripautils.common.model.config.MysqlConfig
import java.nio.file.Path
import java.sql.DriverManager
import java.util.UUID

/**
 * データベースのテストで共有する MySQL のコンテナ
 *
 * [PostgresqlTestDatabase] と同じく JVM ごとに 1 回だけ起動し、テストごとに新しいデータベースを作って接続する。
 * Docker が無い環境では使わないよう、呼び出し側のテストクラスに `@Testcontainers(disabledWithoutDocker = true)` を付けること。
 */
object MysqlTestDatabase {
    /** 使用する MySQL のイメージ */
    private const val IMAGE = "mysql:8"

    /** 最初に使われたときに起動するコンテナ (テストごとにデータベースを作れるよう root で接続する) */
    private val container: MySQLContainer by lazy {
        MySQLContainer(IMAGE).withUsername("root").withPassword("test").apply { start() }
    }

    /**
     * 新しいデータベースを作成し、そこを使う接続を返す
     *
     * @param dataDirectory プラグインのデータフォルダ (MySQL では使わないが、接続の生成に必要)
     * @return 空のデータベースに接続する共有データベース
     */
    fun create(dataDirectory: Path): MoripaUtilsDatabase {
        val name = "test_" + UUID.randomUUID().toString().replace("-", "")
        DriverManager.getConnection(container.jdbcUrl, container.username, container.password).use { connection ->
            connection.createStatement().use { it.execute("CREATE DATABASE $name") }
        }
        val config = MysqlConfig(
            host = container.host,
            port = container.firstMappedPort,
            database = name,
            user = container.username,
            password = container.password,
        )
        return MoripaUtilsDatabase(DatabaseConfig(type = DatabaseType.MYSQL, mysql = config), dataDirectory)
    }
}
