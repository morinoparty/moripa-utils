/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import party.morino.moripautils.common.model.config.MoripaUtilsConfig
import party.morino.moripautils.common.model.config.MoristagramConfig
import party.morino.moripautils.common.model.moristagram.MoristagramCapture
import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger

/**
 * [MoristagramTokenService] の応答と、発行した撮影トークンのテスト
 */
class MoristagramTokenServiceTest {
    private val player = UUID.fromString("0CCAC2D8-368E-4229-9D9B-80455C5ED79C")
    private val other = UUID.fromString("11111111-2222-4333-8444-555555555555")
    private val elsewhere = UUID.fromString("AAAAAAAA-BBBB-4CCC-8DDD-EEEEEEEEEEEE")
    private val capture =
        MoristagramCapture(player, "world_nether", x = -13, y = 64, z = 200, nearby = listOf(other), online = listOf(other, elsewhere))
    private val captureId = UUID.randomUUID()

    private val signingKey = MoristagramSigningKey(
        KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair().private as ECPrivateKey
        },
    )
    private val config = MoripaUtilsConfig(
        server = "lobby",
        moristagram = MoristagramConfig(enabled = true, moripathOrigin = "https://moripath.example.com", tokenLifetimeSeconds = 600),
    )
    private val service = MoristagramTokenService(
        config.moristagram,
        MoristagramTokenIssuer(config, signingKey, Clock.fixed(Instant.ofEpochSecond(1_800_000_000), ZoneOffset.UTC)),
        // 失敗のテストでスタックトレースを出さない
        Logger.getAnonymousLogger().apply { level = Level.OFF },
    )

    /** 要求の byte 列を作る */
    private fun request(version: Int = MoristagramProtocol.VERSION): ByteArray =
        ByteBuffer.allocate(17).put(version.toByte()).putLong(captureId.mostSignificantBits).putLong(captureId.leastSignificantBits).array()

    /** 応答の結果の番号 (バージョンと captureId の後ろの 1 byte) */
    private fun resultOf(response: ByteArray?): Int = response!![17].toInt()

    private fun decode(part: String): ByteArray = Base64.getUrlDecoder().decode(part)

    private fun parse(part: String): JsonObject = Json.parseToJsonElement(decode(part).decodeToString()).jsonObject

    /** JWKS に書いた公開鍵だけを使って署名を検証する */
    private fun verify(signingInput: String, signature: ByteArray): Boolean {
        val jwk = signingKey.jwks.getValue("keys").jsonArray.single().jsonObject
        val (x, y) = listOf("x", "y").map { BigInteger(1, decode(jwk.getValue(it).jsonPrimitive.content)) }
        val publicKey = KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), P256.PARAMETERS))
        return Signature.getInstance("SHA256withECDSAinP1363Format").run {
            initVerify(publicKey)
            update(signingInput.encodeToByteArray())
            verify(signature)
        }
    }

    @Test
    @DisplayName("Issues an ES256 JWT that verifies with the published key")
    fun issuesVerifiableToken() {
        val response = ByteBuffer.wrap(service.respond(request(), player, hasPermission = true) { capture }!!)

        assertEquals(MoristagramProtocol.VERSION, response.get().toInt())
        assertEquals(captureId, UUID(response.getLong(), response.getLong()))
        assertEquals(0, response.get().toInt())
        assertEquals(600, response.getInt())
        val (origin, token) = List(2) { ByteArray(response.getShort().toInt()).also(response::get).decodeToString() }
        assertEquals(0, response.remaining())
        assertEquals("https://moripath.example.com", origin)

        val (header, claims, signature) = token.split(".")
        assertEquals(64, decode(signature).size)
        assertTrue(verify("$header.$claims", decode(signature)))
        assertEquals(
            Json.parseToJsonElement("""{"alg":"ES256","typ":"moristagram-upload+jwt","kid":"${signingKey.keyId}"}"""),
            parse(header),
        )
        val jti = parse(claims).getValue("jti").jsonPrimitive.content
        assertEquals(4, UUID.fromString(jti).version())
        assertEquals(
            Json.parseToJsonElement(
                """
                {
                  "iss": "moripa-utils", "aud": "moristagram-upload", "sub": "0ccac2d8-368e-4229-9d9b-80455c5ed79c", "jti": "$jti",
                  "iat": 1800000000, "exp": 1800000600, "server": "lobby", "world": "world_nether",
                  "pos": { "x": -13, "y": 64, "z": 200 }, "nearby": ["11111111-2222-4333-8444-555555555555"],
                  "online": ["11111111-2222-4333-8444-555555555555", "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee"]
                }
                """,
            ),
            parse(claims),
        )
    }

    @Test
    @DisplayName("Reports why a token was not issued without consuming the limit")
    fun reportsFailures() {
        assertNull(service.respond(ByteArray(3), player, hasPermission = true) { capture })
        // 発行に至らない要求は回数に数えない
        repeat(20) {
            assertEquals(3, resultOf(service.respond(request(version = 2), player, hasPermission = true) { capture }))
            assertEquals(2, resultOf(service.respond(request(), player, hasPermission = false) { capture }))
        }
        assertEquals(4, resultOf(service.respond(request(), player, hasPermission = true) { error("no world") }))
        repeat(9) { assertEquals(0, resultOf(service.respond(request(), player, hasPermission = true) { capture })) }
        assertEquals(1, resultOf(service.respond(request(), player, hasPermission = true) { capture }))
    }
}
