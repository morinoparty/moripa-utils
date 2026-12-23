/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

plugins {
    java
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    // Kotlin ソースの @Plugin を Velocity のアノテーションプロセッサで処理し velocity-plugin.json を生成する
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.shadow)
}

group = "party.morino"
version = project.version.toString()

dependencies {
    implementation(project(":common"))
    implementation(project(":api"))
    compileOnly(libs.velocity.api)
    // annotationProcessor は Java ソースにしか効かないため、Kotlin では kapt を使う
    kapt(libs.velocity.api)

    implementation(libs.bundles.commands.velocity)

    // compileOnly
    // Kotlin の標準ライブラリと kotlinx-serialization は JAR に同梱する
    // (他のプラグインから借りると、同名のクラスが別々のクラスローダーから読み込まれて LinkageError になるため)
    implementation(libs.kotlinx.serialization.json)
    implementation(kotlin("stdlib-jdk8"))
    // ticket の公開 API (TicketService / Exposed) が使うため、kotlinx-coroutines も同梱する
    implementation(libs.kotlinx.coroutines.core)
    compileOnly(libs.bundles.coroutines.velocity)
    // ticket の公開 API が共有データベース (MySQL) に接続するための JDBC ドライバー (Velocity 本体には同梱されていない)
    implementation(libs.mysql.connector)
    // PostgreSQL を使う場合の JDBC ドライバー (Velocity 本体には同梱されていない)
    implementation(libs.postgresql)

    // JARにバンドル
    implementation(libs.koin.core)
    // 設定ファイル (config.conf) の HOCON 形式
    implementation(libs.bundles.config)
    // Prometheus クライアント (レジストリ / HTTP エクスポーター / JVM メトリクス)
    implementation(libs.bundles.prometheus)

    // テスト依存関係
    testImplementation(libs.bundles.junit.jupiter)
    // compileOnly はテストのクラスパスに乗らないため、テストでは Velocity API を明示的に追加する
    testImplementation(libs.velocity.api)
    // スクレイプ結果をテキスト形式で検証するために使う
    testImplementation(libs.prometheus.textformats)
    testImplementation(libs.bundles.koin.test)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.bundles.coroutines.velocity)
    testImplementation(libs.koin.core)
    testImplementation(kotlin("stdlib-jdk8"))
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
        // 同じプロキシ上の他プラグインも Koin を使うため、GlobalContext などが共有されないよう移動する
        relocate("org.koin", "party.morino.moripautils.libs.org.koin")
        // Typesafe Config も他プラグインが同梱していることがあるため移動する
        relocate("com.typesafe.config", "party.morino.moripautils.libs.com.typesafe.config")
        mergeServiceFiles()
        // Shadow 9 は既定 (EXCLUDE) では重複したファイルを結合の前に捨ててしまい、
        // META-INF/services/java.sql.Driver が最初の 1 つ (MySQL) だけになる。INCLUDE にして結合させる
        // (結合されないファイルの重複は JAR に出力されないことを確認済み)
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
        // 依存ライブラリのライセンスファイルが JAR 直下で重複しないよう除外する
        exclude("META-INF/LICENSE", "META-INF/NOTICE")
        dependencies {
            // Velocity の ticket の公開 API は MySQL / PostgreSQL にだけ接続するため、SQLite (ネイティブ込みで十数 MB) は同梱しない
            // (Exposed と、Exposed が依存する kotlin-reflect は同梱する)
            exclude(dependency("org.xerial:sqlite-jdbc:.*"))
            // @NotNull などのアノテーションは実行時に使わない
            exclude(dependency("org.jetbrains:annotations:.*"))
            // Velocity 本体が提供しているライブラリ (プラグインのクラスローダーは親の Velocity を優先するため、同梱しても使われない)
            exclude(dependency("org.slf4j:slf4j-api:.*"))
            // cloud が使う GeantyRef (Velocity 4.4.1 は同じ 1.3.16 を同梱している)
            exclude(dependency("io.leangen.geantyref:geantyref:.*"))
            // Protocol Buffers は mysql-connector-j の X DevAPI (X Protocol) だけが使う。JDBC (クラシックプロトコル) では使わない
            exclude(dependency("com.google.protobuf:protobuf-java:.*"))
        }
        // 同梱する依存のうち、プラグインのコードから参照されないクラスを落として JAR を小さくする。
        // minimize() はクラスの参照を静的にたどるため、ServiceLoader や Class.forName、リフレクションでクラスを読み込む依存は丸ごと残す
        minimize {
            // 外部プラグインが使う api はすべて残す (common は Velocity から使うクラスだけを残す)
            exclude(project(":api"))
            // kotlin-reflect は内部の実装を ServiceLoader (META-INF/services) で読み込む
            exclude(dependency("org.jetbrains.kotlin:kotlin-reflect:.*"))
            // Exposed は JDBC の接続 (DatabaseConnectionAutoRegistration) を ServiceLoader で読み込む
            exclude(dependency("org.jetbrains.exposed:.*:.*"))
            // MySQL の JDBC ドライバーは java.sql.Driver を ServiceLoader で、内部の実装をクラス名で読み込む
            exclude(dependency("com.mysql:mysql-connector-j:.*"))
            // PostgreSQL の JDBC ドライバーも java.sql.Driver を ServiceLoader で、認証方式などの実装をクラス名で読み込む
            exclude(dependency("org.postgresql:postgresql:.*"))
            // kotlinx.serialization は実行時に型からシリアライザーを探すとき、Companion をリフレクションで読み込む
            exclude(dependency("org.jetbrains.kotlinx:kotlinx-serialization-.*:.*"))
        }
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
}
