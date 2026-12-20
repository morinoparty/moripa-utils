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
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.math.BigInteger
import java.security.MessageDigest
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.util.Base64

/**
 * 撮影トークンに署名する P-256 の鍵
 *
 * 公開鍵と鍵の ID は秘密鍵から計算する。同じ秘密鍵なら、どのサーバーでも同じ ID になる。
 *
 * @param privateKey P-256 の秘密鍵
 * @throws IllegalArgumentException P-256 の秘密鍵でない場合
 */
class MoristagramSigningKey(
    private val privateKey: ECPrivateKey,
) {
    /** JWK の x (公開鍵の x 座標) */
    private val x: String

    /** JWK の y (公開鍵の y 座標) */
    private val y: String

    init {
        require(P256.matches(privateKey.params)) { "The key is not on the P-256 curve" }
        val publicPoint = P256.publicPointOf(privateKey.s)
        x = encodeCoordinate(publicPoint.affineX)
        y = encodeCoordinate(publicPoint.affineY)
    }

    /** 鍵の ID (RFC 7638 の SHA-256 thumbprint。必須の項目だけを、名前の順に空白なしで並べた JSON から計算する) */
    val keyId: String = run {
        val thumbprintInput = """{"crv":"P-256","kty":"EC","x":"$x","y":"$y"}"""
        BASE64_URL.encodeToString(MessageDigest.getInstance("SHA-256").digest(thumbprintInput.encodeToByteArray()))
    }

    /** 公開鍵だけの JWKS (moripath に登録する内容) */
    val jwks: JsonObject = buildJsonObject {
        putJsonArray("keys") {
            addJsonObject {
                put("kty", "EC")
                put("crv", "P-256")
                put("x", x)
                put("y", y)
                put("kid", keyId)
                put("alg", "ES256")
                put("use", "sig")
            }
        }
    }

    /**
     * ES256 で署名する
     *
     * @param data 署名するデータ
     * @return JWS の形式 (r と s をつなげた 64 byte) の署名
     */
    fun sign(data: ByteArray): ByteArray = Signature.getInstance("SHA256withECDSAinP1363Format").run {
        initSign(privateKey)
        update(data)
        sign()
    }

    companion object {
        /** P-256 の座標の byte 数 */
        private const val COORDINATE_BYTES = 32

        /** JWK と JWT で使う、パディングなしの base64url */
        private val BASE64_URL: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()

        /**
         * 座標を、必ず 32 byte の base64url にする
         *
         * BigInteger.toByteArray は符号のための 0 を付けたり、先頭の 0 を省いたりするため、長さをそろえる。
         */
        private fun encodeCoordinate(value: BigInteger): String {
            val bytes = value.toByteArray().takeLast(COORDINATE_BYTES).toByteArray()
            return BASE64_URL.encodeToString(ByteArray(COORDINATE_BYTES - bytes.size) + bytes)
        }
    }
}
