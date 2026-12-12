/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

import xyz.jpenilla.resourcefactory.bukkit.Permission
import xyz.jpenilla.resourcefactory.paper.PaperPluginYaml

plugins {
    java
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.shadow)
    alias(libs.plugins.run.paper)
    alias(libs.plugins.resource.factory)
}

group = "party.morino"
version = project.version.toString()

dependencies {
    implementation(project(":common"))
    implementation(project(":api"))
    compileOnly(libs.paper.api)

    implementation(libs.bundles.commands.paper)

    implementation(libs.kotlinx.serialization.json)
    // 設定ファイル (config.conf) の HOCON 形式 (common と同じものを Paper 側のコードからも参照できるようにする)
    implementation(libs.bundles.config)
    // チケット機能の永続化 (Exposed + SQLite)。Paper 側でテーブル定義やリポジトリを書けるようにする
    implementation(libs.bundles.database)
    // MineAuth の公開 API。実行時は MineAuth プラグインのクラスを joinClasspath で参照するため同梱しない
    compileOnly(libs.mineauth.api)
    // WorldEdit の API。実行時は WorldEdit / FAWE プラグインのクラスを joinClasspath で参照するため同梱しない
    compileOnly(libs.bundles.worldedit) { isTransitive = false }
    // HuskSync の API。実行時は HuskSync プラグインのクラスを joinClasspath で参照するため同梱しない
    compileOnly(libs.husksync.common)
    // HuskSync の RedisManager の親の型を解決するためだけに使う (実行時は HuskSync 側のクラスを使う)
    compileOnly(libs.lettuce.core) { isTransitive = false }
    // S3 互換ストレージのクライアント。JAR に同梱せず、MoripaUtilsLoader が実行時に解決する
    compileOnly(libs.bundles.storage)
    implementation(libs.bundles.coroutines.bukkit)

    // JARにバンドル
    implementation(libs.koin.core)
    // Prometheus クライアント (レジストリ / HTTP エクスポーター / JVM メトリクス)
    implementation(libs.bundles.prometheus)

    // テスト依存関係
    testImplementation(libs.paper.api)
    testImplementation(libs.bundles.junit.jupiter)
    testImplementation(libs.bundles.koin.test)
    testImplementation(libs.mockk)
    testImplementation(libs.mock.bukkit)
    // スクレイプ結果をテキスト形式で検証するために使う
    testImplementation(libs.prometheus.textformats)
}

tasks {
    build {
        dependsOn("shadowJar")
    }
    shadowJar {
        // 他プラグインが同梱する Prometheus クライアントとクラスが衝突しないようにパッケージを移動する
        relocate("io.prometheus.metrics", "party.morino.moripautils.libs.io.prometheus.metrics")
        // MineAuth など同じサーバー上の他プラグインも Koin を使うため、GlobalContext などが共有されないよう移動する
        relocate("org.koin", "party.morino.moripautils.libs.org.koin")
        // Typesafe Config も他プラグインが同梱していることがあるため移動する
        relocate("com.typesafe.config", "party.morino.moripautils.libs.com.typesafe.config")
        // SQLite の JDBC ドライバー (org.xerial:sqlite-jdbc) は Paper 本体がサーバーのクラスパスに同梱しており、
        // プラグインのクラスローダーは親 (サーバー) を優先するため、同梱しても使われない。
        // 約 13MB のネイティブライブラリを JAR に含めないよう除外し、実行時はサーバー同梱のドライバーを使う。
        // (org.sqlite はネイティブライブラリのパスをパッケージ名から求めるため、relocate で新しい版を使うこともできない)
        dependencies {
            exclude(dependency("org.xerial:sqlite-jdbc:.*"))
            // @NotNull などのアノテーションは実行時に使わない
            exclude(dependency("org.jetbrains:annotations:.*"))
        }
        // Exposed の JDBC 接続自動登録 (META-INF/services) を JAR 内で結合して失わないようにする
        mergeServiceFiles()
        // 依存ライブラリのライセンスファイルが JAR 直下で重複しないよう除外する
        exclude("META-INF/LICENSE", "META-INF/NOTICE")
        // cloud-annotations に含まれるコンパイル時のアノテーションプロセッサーは実行時に使わない
        exclude("org/incendo/cloud/annotations/processing/**")
        exclude("META-INF/services/javax.annotation.processing.Processor")
        exclude("META-INF/gradle/incremental.annotation.processors")
    }
    test {
        useJUnitPlatform()
        testLogging {
            showStandardStreams = true
            events("passed", "skipped", "failed")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
    runServer {
        minecraftVersion("26.2")
    }
}

sourceSets.main {
    resourceFactory {
        paperPluginYaml {
            name = rootProject.name
            version = project.version.toString()
            website = "https://github.com/morinoparty/moripa-utils"
            main = "$group.moripautils.paper.MoripaUtils"
            bootstrapper = "$group.moripautils.paper.MoripaUtilsBootstrap"
            loader = "$group.moripautils.paper.MoripaUtilsLoader"
            apiVersion = "26.2"
            dependencies {
                // MineAuth は任意依存。先にロードし、joinClasspath で mineauth-api のクラスを参照できるようにする
                server("MineAuth", load = PaperPluginYaml.Load.BEFORE, required = false, joinClasspath = true)
                // WorldEdit / FAWE は任意依存。クリップボードを schematic として書き出したり、世界樹の葉を置き換えたりするために API のクラスを参照する
                // (FAWE は FastAsyncWorldEdit という名前で動作するため、両方を宣言しておく)
                server("WorldEdit", load = PaperPluginYaml.Load.BEFORE, required = false, joinClasspath = true)
                server("FastAsyncWorldEdit", load = PaperPluginYaml.Load.BEFORE, required = false, joinClasspath = true)
                // HuskSync は任意依存。スナップショットから進捗だけを復元するために API のクラスを参照する
                server("HuskSync", load = PaperPluginYaml.Load.BEFORE, required = false, joinClasspath = true)
            }
            permissions {
                // /mu reload で config.conf を再読み込みする権限
                register("moripautils.reload") {
                    description = "Allows reloading config.conf with /mu reload"
                    default = Permission.Default.OP
                }
                // /ticket でお問い合わせを送信する権限 (全員に許可)
                register("moripautils.ticket.use") {
                    description = "Allows submitting tickets with /ticket"
                    default = Permission.Default.TRUE
                }
                // /mu schematic upload で WorldEdit のクリップボードをストレージへアップロードする権限
                register("moripautils.schematic.upload") {
                    description = "Allows uploading the WorldEdit clipboard as a schematic with /mu schematic upload"
                    default = Permission.Default.OP
                }
                // /mu worldtree で世界樹の季節を切り替える権限
                register("moripautils.worldtree.manage") {
                    description = "Allows switching the world tree season with /mu worldtree"
                    default = Permission.Default.OP
                }
                // /mu advancement restore で HuskSync のスナップショットから進捗だけを復元する権限
                register("moripautils.advancement.restore") {
                    description = "Allows restoring only advancements from a HuskSync snapshot with /mu advancement restore"
                    default = Permission.Default.OP
                }
                // チケットの閲覧や対応、新しいチケットなどの通知の受け取りを行うスタッフ向けの権限
                register("moripautils.ticket.staff") {
                    description = "Allows viewing and handling tickets, and receives ticket notifications"
                    default = Permission.Default.OP
                }
            }
        }
    }
}
