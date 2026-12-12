/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.model.config

import kotlinx.serialization.Serializable

/**
 * PostgreSQL の接続設定 (database.type = postgresql のときに使う)
 *
 * JDBC ドライバー (org.postgresql:postgresql) は Paper / Velocity のどちらにも同梱されていないため、
 * Paper では MoripaUtilsLoader が実行時に取得し、Velocity では JAR に同梱したものを使う。
 *
 * @property host 接続先のホスト名 / アドレス
 * @property port 接続先のポート番号
 * @property database 使用するデータベース名。事前に作成しておくこと
 * @property user 接続ユーザー名
 * @property password 接続パスワード
 * @property schema テーブルを作成・参照するスキーマ (JDBC の currentSchema として渡す)。public 以外を使う場合は事前に作成しておくこと
 * @property properties JDBC URL に付け加える接続プロパティ (例: sslmode = require)
 * @throws IllegalArgumentException host / database / user が空、port が範囲外、または schema が空の場合
 */
@Serializable
data class PostgresqlConfig(
    val host: String = "localhost",
    val port: Int = DEFAULT_PORT,
    val database: String = "moripa_utils",
    val user: String = "postgres",
    val password: String = "",
    val schema: String = DEFAULT_SCHEMA,
    val properties: Map<String, String> = emptyMap(),
) {
    init {
        // 接続先が決まらない設定は起動時に失敗させ、接続時の分かりにくいエラーを避ける
        require(host.isNotBlank()) { "database.postgresql.host must not be blank" }
        require(port in 1..MAX_PORT) { "database.postgresql.port must be in 1..$MAX_PORT, but was $port" }
        require(database.isNotBlank()) { "database.postgresql.database must not be blank" }
        require(user.isNotBlank()) { "database.postgresql.user must not be blank" }
        // 空のスキーマ名ではテーブルの作成先が決まらず、接続後に分かりにくいエラーになるため弾く
        require(schema.isNotBlank()) { "database.postgresql.schema must not be blank" }
    }

    companion object {
        /** PostgreSQL の既定ポート */
        const val DEFAULT_PORT: Int = 5432

        /** PostgreSQL が新しいデータベースに用意する既定のスキーマ */
        const val DEFAULT_SCHEMA: String = "public"

        /** ポート番号の上限 */
        private const val MAX_PORT: Int = 65535
    }
}
