/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.database

import party.morino.moripautils.common.model.config.DatabaseConfig
import party.morino.moripautils.common.model.config.DatabaseType
import party.morino.moripautils.common.model.config.MysqlConfig
import party.morino.moripautils.common.model.config.PostgresqlConfig
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.nio.file.Path

/**
 * 設定から JDBC の接続 URL を組み立てる (外部状態に依存しない純粋関数の集まり)
 */
object JdbcUrlBuilder {
    /**
     * 設定された種類のデータベースへ接続する JDBC URL を組み立てる
     *
     * @param config データベースの設定
     * @param dataDirectory プラグインのデータフォルダ (SQLite の相対パスの基準になる)
     * @return JDBC URL
     */
    fun build(config: DatabaseConfig, dataDirectory: Path): String = when (config.type) {
        DatabaseType.SQLITE -> "jdbc:sqlite:${sqliteFile(config, dataDirectory)}"
        DatabaseType.MYSQL -> mysql(config.mysql)
        DatabaseType.POSTGRESQL -> postgresql(config.postgresql)
    }

    /**
     * SQLite のデータベースファイルの絶対パスを求める
     *
     * @param config データベースの設定
     * @param dataDirectory プラグインのデータフォルダ
     * @return データベースファイルの絶対パス (相対パスはデータフォルダからの相対として解決する)
     */
    fun sqliteFile(config: DatabaseConfig, dataDirectory: Path): Path =
        dataDirectory.resolve(config.sqlite.file).toAbsolutePath()

    /**
     * MySQL の JDBC URL を組み立てる
     *
     * @param config MySQL の接続設定
     * @return jdbc:mysql://host:port/database?key=value の形の URL (プロパティが無ければ ? 以降を付けない)
     */
    private fun mysql(config: MysqlConfig): String =
        withProperties("jdbc:mysql://${config.host}:${config.port}/${config.database}", config.properties)

    /**
     * PostgreSQL の JDBC URL を組み立てる
     *
     * スキーマは JDBC ドライバーの currentSchema として渡す (properties に同じキーがあっても schema を優先する)。
     *
     * @param config PostgreSQL の接続設定
     * @return jdbc:postgresql://host:port/database?currentSchema=schema&key=value の形の URL
     */
    private fun postgresql(config: PostgresqlConfig): String = withProperties(
        "jdbc:postgresql://${config.host}:${config.port}/${config.database}",
        // 設定ファイルに書いた順を保ちつつ、currentSchema を先頭に置く
        linkedMapOf(POSTGRESQL_SCHEMA_PROPERTY to config.schema) + config.properties.filterKeys { it != POSTGRESQL_SCHEMA_PROPERTY },
    )

    /**
     * 接続プロパティをクエリ文字列として URL に付け加える
     *
     * @param base ? より前の URL
     * @param properties 付け加える接続プロパティ
     * @return base?key=value&... の形の URL (プロパティが無ければ base のまま)
     */
    private fun withProperties(base: String, properties: Map<String, String>): String {
        if (properties.isEmpty()) return base
        // 値に & や = が含まれても URL が壊れないようにエンコードする
        val query = properties.entries.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }
        return "$base?$query"
    }

    /**
     * URL のクエリ文字列に使えるようにエンコードする
     *
     * @param value エンコードする文字列
     * @return UTF-8 でエンコードした文字列
     */
    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8)

    /** PostgreSQL の JDBC ドライバーで、接続後に使うスキーマを指定するプロパティ名 */
    private const val POSTGRESQL_SCHEMA_PROPERTY = "currentSchema"
}
