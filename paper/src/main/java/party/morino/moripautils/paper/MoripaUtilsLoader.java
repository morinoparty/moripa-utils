/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper;

import io.papermc.paper.plugin.loader.PluginClasspathBuilder;
import io.papermc.paper.plugin.loader.PluginLoader;
import io.papermc.paper.plugin.loader.library.impl.MavenLibraryResolver;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.graph.Dependency;
import org.eclipse.aether.graph.Exclusion;
import org.eclipse.aether.repository.RemoteRepository;
import party.morino.moripautils.common.BuildConstants;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * MoripaUtils のローダークラス。
 * ビルド時に生成したライブラリ一覧 (JAR に同梱していない依存) と AWS SDK を Paper に取得させる。
 *
 * Kotlin 標準ライブラリ自体もここで取得するため、このクラスは Kotlin ではなく Java で記述する。
 * (BuildConstants の値はコンパイル時定数なので、javac が埋め込み、実行時に Kotlin のクラスを読み込まない)
 */
@SuppressWarnings("unused")
public class MoripaUtilsLoader implements PluginLoader {
    // paper/build.gradle.kts の generatePaperLibraries タスクが生成するリソース
    private static final String LIBRARIES_RESOURCE = "paper-libraries.txt";

    /** 実行時に解決する AWS SDK のアーティファクト (gradle/libs.versions.toml の storage バンドルと揃える) */
    private static final List<String> AWS_SDK_ARTIFACTS = List.of("s3", "url-connection-client");

    @Override
    public void classloader(PluginClasspathBuilder classpathBuilder) {
        MavenLibraryResolver resolver = new MavenLibraryResolver();
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(LIBRARIES_RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException(LIBRARIES_RESOURCE + " is not found in the plugin jar");
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            // 1 行に 1 つの Maven 座標 (group:artifact:version) が書かれている
            reader.lines()
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .forEach(coordinate -> resolver.addDependency(new Dependency(new DefaultArtifact(coordinate), null)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        // S3 互換ストレージのクライアント (約 10MB あるため JAR に同梱せず、実行時に解決する)
        // HTTP クライアントは JDK 標準の URLConnection 実装を使うので、既定で付いてくる Netty / Apache 実装は除外する
        List<Exclusion> unusedHttpClients = List.of(
            new Exclusion("software.amazon.awssdk", "netty-nio-client", "*", "*"),
            new Exclusion("software.amazon.awssdk", "apache-client", "*", "*"),
            new Exclusion("software.amazon.awssdk", "apache5-client", "*", "*")
        );
        for (String artifactId : AWS_SDK_ARTIFACTS) {
            resolver.addDependency(new Dependency(
                new DefaultArtifact("software.amazon.awssdk:" + artifactId + ":" + BuildConstants.AWS_SDK_VERSION),
                null,
                false,
                unusedHttpClients
            ));
        }

        // Paper が推奨する Maven Central のミラー (Maven Central を直接参照すると Paper に警告される)
        resolver.addRepository(
            new RemoteRepository.Builder("central", "default", MavenLibraryResolver.MAVEN_CENTRAL_DEFAULT_MIRROR).build()
        );
        classpathBuilder.addLibrary(resolver);
    }
}
