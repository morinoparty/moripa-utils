/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import java.io.IOException
import java.math.BigInteger
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPrivateKeySpec
import java.util.Base64

/**
 * [MoristagramKeyStore] の鍵の作成と読み込み、[MoristagramSigningKey] の公開鍵と鍵の ID のテスト
 */
class MoristagramKeyStoreTest {
    @TempDir
    lateinit var tempDir: Path

    /** まだ存在しない generated フォルダ */
    private val directory: Path get() = tempDir.resolve("generated")
    private val privateKeyFile: Path get() = directory.resolve(MoristagramKeyStore.PRIVATE_KEY_FILE_NAME)
    private val jwksFile: Path get() = directory.resolve(MoristagramKeyStore.JWKS_FILE_NAME)

    /** 秘密鍵のファイルを置いておく */
    private fun placePrivateKeyFile(content: String) {
        Files.createDirectories(directory)
        Files.writeString(privateKeyFile, content)
    }

    private fun pemOf(key: PrivateKey): String =
        "-----BEGIN PRIVATE KEY-----\n${Base64.getMimeEncoder().encodeToString(key.encoded)}\n-----END PRIVATE KEY-----\n"

    @Test
    @DisplayName("Creates an owner-only key once and keeps it on the next start")
    fun createsKeyOnce() {
        val created = MoristagramKeyStore(directory).loadOrCreate()
        val privateKeyBytes = Files.readAllBytes(privateKeyFile)
        if ("posix" in tempDir.fileSystem.supportedFileAttributeViews()) {
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(privateKeyFile)))
        }

        // JWKS は消えていても秘密鍵から作り直される
        Files.delete(jwksFile)
        val reloaded = MoristagramKeyStore(directory).loadOrCreate()

        assertArrayEquals(privateKeyBytes, Files.readAllBytes(privateKeyFile))
        assertEquals(created.keyId, reloaded.keyId)
        assertEquals("${reloaded.jwks}\n", Files.readString(jwksFile))
        // 一時ファイルは残らない
        assertEquals(setOf(privateKeyFile, jwksFile), Files.list(directory).use { it.toList().toSet() })
    }

    // 期待値は Node.js の crypto で計算したもの。43 は y、379 は x の先頭の byte が 0 になる鍵で、座標を 32 byte にそろえないと一致しない
    @ParameterizedTest
    @CsvSource(
        "1, axfR8uEsQkf4vOblY6RA8ncDfYEt6zOg9KE5RdiYwpY, T-NC4v4af5uO5-tKfA-eFivOM1drMV7Oy7ZAaDe_UfU, " +
            "xx0BcA-wMohw8atYDJOe6peGModklG2wRHBlXHMvl0M",
        "43, mGriUG8f8QTQQjCGHY9LSY9LxMbQCbMPdUTcEpuC0o0, ADzMwKZGDgrjKKTZfTx7YdhvxiicGJ8lJREMRBuwfpc, " +
            "WZsjbh58q8kl1WsGShqtiycImZtCgGbukDn4RAacMig",
        "379, AFVDiUrz0A7X10Cr29dclrBod7eH219w7qeLkKjXwAo, u0yFo9jqKe-q-iRAaRLdhNWxTcMr9lbvbGvVil2UP5I, " +
            "7Yxe6c_3bAa6kiaK1G-BZmi9EeNsUmlcbdnrtLeuK4E",
    )
    @DisplayName("Derives the public JWK and the RFC 7638 key id from a placed private key")
    fun derivesPublicJwk(scalar: BigInteger, x: String, y: String, keyId: String) {
        val privateKey = KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(scalar, P256.PARAMETERS))
        placePrivateKeyFile(pemOf(privateKey))

        val signingKey = MoristagramKeyStore(directory).loadOrCreate()

        assertEquals(keyId, signingKey.keyId)
        val jwk: JsonObject = signingKey.jwks.getValue("keys").jsonArray.single().jsonObject
        assertEquals(
            mapOf("kty" to "EC", "crv" to "P-256", "x" to x, "y" to y, "kid" to keyId, "alg" to "ES256", "use" to "sig"),
            jwk.mapValues { it.value.jsonPrimitive.content },
        )
    }

    @Test
    @DisplayName("Derives the same public point as the JDK key generator")
    fun derivesSamePointAsJdk() {
        val generator = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }
        repeat(20) {
            val pair = generator.generateKeyPair()
            assertEquals((pair.public as ECPublicKey).w, P256.publicPointOf((pair.private as ECPrivateKey).s))
        }
    }

    @Test
    @DisplayName("Rejects corrupt and non P-256 keys without touching the file")
    fun rejectsInvalidKeyFiles() {
        val p384 = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp384r1")) }.generateKeyPair()
        val rsa = KeyPairGenerator.getInstance("RSA").generateKeyPair()
        val invalidContents = listOf(
            "",
            "not a key",
            "-----BEGIN PRIVATE KEY-----\nAAAA\n-----END PRIVATE KEY-----\n",
            pemOf(p384.private),
            pemOf(rsa.private),
        )

        for (content in invalidContents) {
            placePrivateKeyFile(content)

            assertThrows(IOException::class.java, { MoristagramKeyStore(directory).loadOrCreate() }, content)

            // 新しい鍵で上書きせず、使えない鍵の JWKS も作らない
            assertEquals(content, Files.readString(privateKeyFile))
            assertFalse(Files.exists(jwksFile))
        }
    }
}
