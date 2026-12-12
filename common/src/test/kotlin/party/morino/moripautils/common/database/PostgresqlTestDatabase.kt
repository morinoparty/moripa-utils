/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.database

import org.testcontainers.postgresql.PostgreSQLContainer
import party.morino.moripautils.common.model.config.DatabaseConfig
import party.morino.moripautils.common.model.config.DatabaseType
import party.morino.moripautils.common.model.config.PostgresqlConfig
import java.nio.file.Path
import java.sql.DriverManager
import java.util.UUID

/**
 * データベースのテストで共有する PostgreSQL のコンテナ
 *
 * コンテナの起動は数秒かかるため、テストの JVM ごとに 1 回だけ起動して使い回す (終了時は Testcontainers が片付ける)。
 * テストごとに新しいスキーマを作って接続するため、テスト同士でテーブルの中身が混ざらない。
 * Docker が無い環境では使わないよう、呼び出し側のテストクラスに `@Testcontainers(disabledWithoutDocker = true)` を付けること。
 */
object PostgresqlTestDatabase {
    /** 使用する PostgreSQL のイメージ */
    private const val IMAGE = "postgres:17-alpine"

    /** 最初に使われたときに起動するコンテナ */
    private val container: PostgreSQLContainer by lazy {
        PostgreSQLContainer(IMAGE).apply { start() }
    }

    /**
     * 新しいスキーマを作成し、そこを使う接続を返す
     *
     * 既定の public ではないスキーマを使うことで、[PostgresqlConfig.schema] の指定が効いていることも確かめる。
     *
     * @param dataDirectory プラグインのデータフォルダ (PostgreSQL では使わないが、接続の生成に必要)
     * @return 空のスキーマに接続する共有データベース
     */
    fun create(dataDirectory: Path): MoripaUtilsDatabase {
        val schema = "test_" + UUID.randomUUID().toString().replace("-", "")
        DriverManager.getConnection(container.jdbcUrl, container.username, container.password).use { connection ->
            connection.createStatement().use { it.execute("CREATE SCHEMA $schema") }
        }
        val config = PostgresqlConfig(
            host = container.host,
            port = container.firstMappedPort,
            database = container.databaseName,
            user = container.username,
            password = container.password,
            schema = schema,
        )
        return MoripaUtilsDatabase(DatabaseConfig(type = DatabaseType.POSTGRESQL, postgresql = config), dataDirectory)
    }
}
