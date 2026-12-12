/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.gametest

import party.morino.fukurou.FukurouConfig
import party.morino.fukurou.junit.GameServerExtension
import party.morino.fukurou.plugin.PluginSource
import party.morino.fukurou.server.Isolation
import party.morino.fukurou.server.ServerSpec
import party.morino.fukurou.server.ServerType
import party.morino.fukurou.server.paper.Paper
import party.morino.fukurou.server.paper.PaperChannel

/**
 * MoripaUtils を入れた Paper サーバー
 *
 * `@ExtendWith(MoripaUtilsServer::class)` を付けたテストクラスはすべてこの 1 台のサーバーを共有する。
 * 設定は既定の config.conf (ticket 機能が有効、空の SQLite データベース) のまま使う。
 */
class MoripaUtilsServer : GameServerExtension() {
    /** /ticket は全員に許可された権限 (moripautils.ticket.use) で動くため、OP にしない */
    val alice by player("Alice")

    /**
     * 起動するサーバーの種類
     *
     * CI は FUKUROU_MINECRAFT_VERSION / FUKUROU_PAPER_CHANNEL (または -Pfukurou.*) を渡す。
     * 省略時は [DEFAULT_VERSION] を、alpha ビルドまで含めて使う。
     */
    override fun type(config: FukurouConfig): ServerType =
        Paper.fromProperties(config, defaultVersion = DEFAULT_VERSION, defaultChannel = PaperChannel.Alpha)

    override fun ServerSpec.configure() {
        // result の id は paper-<version>-moripautils になる
        label = "moripautils"
        plugins {
            // gameTest タスクが shadowJar の成果物のパスを fukurou.plugin.moripautils に渡す
            underTest(PluginSource.systemProperty("moripautils"))
        }
        // ブロックは使わないので、リセットはプレイヤーの状態だけにする
        isolation = Isolation.Reset(arena = null)
    }

    companion object {
        /** -Pfukurou.minecraftVersion を省略したときの Minecraft のバージョン */
        const val DEFAULT_VERSION = "26.3"

        /** コマンドの実行中の例外 (MoripaUtils のコードを含むスタックトレースも検出する) */
        val COMMAND_ERRORS = Regex("Exception executing command|Unhandled exception|at party\\.morino\\.moripautils\\.")
    }
}
