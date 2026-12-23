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
import java.net.URI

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
        // MoripaUtilsLoader はライブラリを Google のミラーから取るが、AWS SDK の bom-internal が import する junit-bom だけは
        // ミラーの設定が効かず Maven Central に問い合わせ、CI では 429 でプラグインの読み込みが失敗することがある。
        // 同じミラーから取った POM を先に libraries/ に置き、Maven Central への問い合わせをなくす。
        // 空の BOM で代用すると AWS SDK の依存が黙って解決されなくなるため、本物の POM を使う
        file("libraries/$JUNIT_BOM_POM", URI("$MAVEN_CENTRAL_MIRROR/$JUNIT_BOM_POM").toURL().readText())
        // ブロックは使わないので、リセットはプレイヤーの状態だけにする
        isolation = Isolation.Reset(arena = null)
    }

    companion object {
        /** -Pfukurou.minecraftVersion を省略したときの Minecraft のバージョン */
        const val DEFAULT_VERSION = "26.3"

        /** MoripaUtilsLoader と同じ Maven Central のミラー */
        private const val MAVEN_CENTRAL_MIRROR = "https://maven-central.storage-download.googleapis.com/maven2"

        /**
         * AWS SDK が使う junit-bom の POM。バージョンは software.amazon.awssdk:aws-sdk-java-pom の junit5.version に合わせる
         *
         * ずれてもテストは動くが、server.log に repo.maven.apache.org からの Downloading が再び現れる。
         */
        private const val JUNIT_BOM_POM = "org/junit/junit-bom/5.10.3/junit-bom-5.10.3.pom"

        /** コマンドの実行中の例外 (MoripaUtils のコードを含むスタックトレースも検出する) */
        val COMMAND_ERRORS = Regex("Exception executing command|Unhandled exception|at party\\.morino\\.moripautils\\.")
    }
}
