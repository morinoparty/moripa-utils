/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

import java.time.Duration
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
    // S3 互換ストレージのクライアント。JAR に同梱せず、MoripaUtilsLoader が実行時に解決する (runtimeClasspath に含めず、ローダーに直接書く)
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

// JAR に同梱する依存。これ以外の runtimeClasspath の外部依存は MoripaUtilsLoader が実行時に Paper に取得させる
fun isBundled(
    group: String,
    module: String,
    version: String,
): Boolean =
    // common / api モジュール
    group == "party.morino" ||
        // スナップショット版は Paper が参照する Maven Central のミラーにない
        version.endsWith("-SNAPSHOT") ||
        // shadowJar で relocate する依存は、移動後のパッケージ名で参照するため同梱する
        group == "io.insert-koin" ||
        group == "io.prometheus" ||
        group == "com.typesafe" ||
        // Typesafe Config (relocate する) を参照するため、HOCON のフォーマットも一緒に同梱して参照先を書き換える
        (group == "org.jetbrains.kotlinx" && module == "kotlinx-serialization-hocon")

// 同梱も取得もしない依存
fun isProvided(
    group: String,
    module: String,
): Boolean =
    // SQLite の JDBC ドライバーは Paper 本体に同梱されているものを使う (下の shadowJar を参照)
    group == "org.xerial" ||
        // @NotNull などのアノテーションは実行時に使わない
        (group == "org.jetbrains" && module == "annotations")

// runtimeClasspath のうち同梱しない外部依存 (KMP は解決済みの -jvm アーティファクトになる)
val runtimeLibraries =
    configurations.runtimeClasspath.map { configuration ->
        configuration.incoming.artifacts.artifacts
            .mapNotNull { it.id.componentIdentifier as? ModuleComponentIdentifier }
            .filterNot { isBundled(it.group, it.module, it.version) || isProvided(it.group, it.module) }
            .map { "${it.group}:${it.module}:${it.version}" }
            .distinct()
    }

// MoripaUtilsLoader が読み込むライブラリ一覧をリソースとして生成する
val generatePaperLibraries by tasks.registering {
    val libraries = runtimeLibraries
    val outputDirectory = layout.buildDirectory.dir("generated/paper-libraries")
    // 依存が変わったときだけ再生成されるようにする
    inputs.property("libraries", libraries)
    outputs.dir(outputDirectory)
    doLast {
        outputDirectory.get().file("paper-libraries.txt").asFile.writeText(libraries.get().joinToString("\n"))
    }
}

sourceSets.main {
    resources.srcDir(generatePaperLibraries)
}

tasks {
    build {
        dependsOn("shadowJar")
    }
    shadowJar {
        // 他プラグインが同梱する Prometheus クライアントとクラスが衝突しないようにパッケージを移動する
        relocate("io.prometheus.metrics", "party.morino.moripautils.libs.io.prometheus.metrics")
        // OTLP エクスポーターが依存する OTel agent 連携のクラス (io.prometheus.metrics の外にある)
        relocate("io.prometheus.otelagent", "party.morino.moripautils.libs.io.prometheus.otelagent")
        // MineAuth など同じサーバー上の他プラグインも Koin を使うため、GlobalContext などが共有されないよう移動する
        relocate("org.koin", "party.morino.moripautils.libs.org.koin")
        // Typesafe Config も他プラグインが同梱していることがあるため移動する
        relocate("com.typesafe.config", "party.morino.moripautils.libs.com.typesafe.config")
        // SQLite の JDBC ドライバー (org.xerial:sqlite-jdbc) は Paper 本体がサーバーのクラスパスに同梱しており、
        // プラグインのクラスローダーは親 (サーバー) を優先するため、同梱しても使われない。
        // 約 13MB のネイティブライブラリを JAR に含めないよう除外し、実行時はサーバー同梱のドライバーを使う。
        // (org.sqlite はネイティブライブラリのパスをパッケージ名から求めるため、relocate で新しい版を使うこともできない)
        // そのほかの外部依存 (Kotlin 標準ライブラリ、kotlinx、Exposed、cloud など) は MoripaUtilsLoader が実行時に取得するので同梱しない
        // (isBundled / isProvided を参照)
        dependencies {
            exclude { !isBundled(it.moduleGroup, it.moduleName, it.moduleVersion) }
        }
        // 同梱する依存の META-INF/services を JAR 内で結合して失わないようにする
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
        minecraftVersion("26.3")
    }
}

testing {
    suites {
        // ゲーム内テスト (fukurou) は Minecraft のクライアントと Xvfb が要るため、既定の test (./gradlew build が実行する) とは分ける。
        // 独自の JvmTestSuite は check に含まれないので、build では実行されない
        register<JvmTestSuite>("gameTest") {
            // fukurou v3 は JUnit 6 を前提にしている
            useJUnitJupiter(libs.versions.junit)
            dependencies {
                implementation(libs.fukurou)
                // JUnit 6 が suspend のテストメソッドを呼ぶには kotlinx-coroutines-core が要る
                implementation(libs.kotlinx.coroutines.core)
                runtimeOnly(libs.junit.platform.launcher)
            }
            targets.configureEach {
                testTask.configure {
                    description = "Runs the in-game tests with fukurou (needs Xvfb, xdotool, xmodmap and Mesa; CI only)"
                    // CI は build-gradle ジョブの JAR を -Pfukurou.plugin.moripautils で渡す。無ければここで shadowJar を作る
                    val prebuilt = providers.gradleProperty("fukurou.plugin.moripautils")
                    if (!prebuilt.isPresent) dependsOn(tasks.shadowJar)
                    val pluginJar =
                        prebuilt.orElse(tasks.shadowJar.flatMap { it.archiveFile }.map { it.asFile.absolutePath })
                    // -Pfukurou.* をすべてシステムプロパティとして渡す (minecraftVersion, paperChannel, acceptEula, outDir …)
                    val forwarded = providers.gradlePropertiesPrefixedBy("fukurou.")
                    jvmArgumentProviders.add(
                        CommandLineArgumentProvider {
                            forwarded.get().filterKeys { it != "fukurou.plugin.moripautils" }.map { (k, v) -> "-D$k=$v" } +
                                "-Dfukurou.plugin.moripautils=${pluginJar.get()}"
                        },
                    )
                    // 出力先と作業ディレクトリの既定値 (-Pfukurou.outDir / FUKUROU_OUT_DIR があればそちらが優先される)
                    systemProperty("fukurou.outDir.default", layout.buildDirectory.dir("fukurou/out").get().asFile.absolutePath)
                    systemProperty("fukurou.workDir.default", layout.buildDirectory.dir("fukurou/work").get().asFile.absolutePath)
                    // サーバーのリースとメモリ予算は 1 つの JVM を前提にしている
                    maxParallelForks = 1
                    forkEvery = 0
                    maxHeapSize = "512m"
                    // 実機テストは入力が同じでも結果が変わり、バージョンなどは環境変数で渡るので、
                    // UP-TO-DATE にもビルドキャッシュからの復元にもしない
                    outputs.upToDateWhen { false }
                    outputs.cacheIf { false }
                    // CI の timeout-minutes (30) より短くし、強制終了の前に JUnit の XML と result.json を書き終える
                    timeout.set(Duration.ofMinutes(25))
                    testLogging {
                        showStandardStreams = true
                        events("passed", "skipped", "failed")
                        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                    }
                }
            }
        }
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
            apiVersion = "26.3"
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
                // MineAuth の HTTP API で任意のプレイヤーのプレイ時間を閲覧するスタッフ向けの権限
                register("moripautils.playtime.staff") {
                    description = "Allows viewing any player's playtime through the MineAuth HTTP API"
                    default = Permission.Default.OP
                }
                // もりスタグラムの撮影トークンの発行を受ける権限 (全員に許可)
                register("moripautils.moristagram.use") {
                    description = "Allows the Moristagram client mod to request capture tokens"
                    default = Permission.Default.TRUE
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
