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
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import party.morino.moripautils.common.model.config.MoripaUtilsConfig
import party.morino.moripautils.common.model.moristagram.MoristagramCapture
import java.time.Clock
import java.util.Base64
import java.util.UUID

/**
 * 撮影トークン (ES256 で署名した JWT) を発行する
 *
 * @param config 登録したときのコンテナにある設定 (サーバー名と有効期限を使う)
 * @param signingKey 署名に使う鍵
 * @param clock 現在時刻 (テストで差し替える)
 */
class MoristagramTokenIssuer(
    private val config: MoripaUtilsConfig,
    private val signingKey: MoristagramSigningKey,
    private val clock: Clock = Clock.systemUTC(),
) {
    /**
     * 撮影トークンを発行する
     *
     * @param capture 撮影の状況
     * @return 署名済みの JWT
     */
    fun issue(capture: MoristagramCapture): String {
        val issuedAt = clock.instant().epochSecond
        val header = buildJsonObject {
            put("alg", "ES256")
            put("typ", TOKEN_TYPE)
            put("kid", signingKey.keyId)
        }
        val claims = buildJsonObject {
            put("iss", ISSUER)
            put("aud", AUDIENCE)
            put("sub", capture.playerUuid.toString())
            // moripath で下書きと投稿の ID になるため、推測できないランダムな値にする
            put("jti", UUID.randomUUID().toString())
            put("iat", issuedAt)
            put("exp", issuedAt + config.moristagram.tokenLifetimeSeconds)
            put("server", config.server)
            put("world", capture.world)
            putJsonObject("pos") {
                put("x", capture.x)
                put("y", capture.y)
                put("z", capture.z)
            }
            putJsonArray("nearby") { capture.nearby.forEach { add(it.toString()) } }
            // 後から足したクレーム (mod はトークンの中身を読まず、古い moripath は知らないクレームを無視するため、プロトコルのバージョンは変えない)
            putJsonArray("online") { capture.online.forEach { add(it.toString()) } }
        }
        val signingInput = "${encode(header)}.${encode(claims)}"
        return "$signingInput.${encode(signingKey.sign(signingInput.encodeToByteArray()))}"
    }

    private fun encode(json: JsonObject): String = encode(json.toString().encodeToByteArray())

    private fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    companion object {
        /** JWT の typ (ほかの用途の JWT と取り違えないようにする) */
        private const val TOKEN_TYPE = "moristagram-upload+jwt"

        /** JWT の iss */
        private const val ISSUER = "moripa-utils"

        /** JWT の aud */
        private const val AUDIENCE = "moristagram-upload"
    }
}
