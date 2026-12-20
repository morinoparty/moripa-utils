/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import party.morino.moripautils.common.model.moristagram.MoristagramTokenFailure
import party.morino.moripautils.common.model.moristagram.MoristagramTokenRequest
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer
import java.util.UUID

/**
 * mod とやり取りするプラグインメッセージの形式
 *
 * 数値はすべてビッグエンディアン。文字列は UTF-8 の byte 数 (符号なし 16 bit) と、その byte 列で表す。
 */
object MoristagramProtocol {
    /** 撮影トークンの要求 (mod → サーバー) のチャンネル */
    const val REQUEST_CHANNEL = "moristagram:token_request"

    /** 撮影トークンの応答 (サーバー → mod) のチャンネル */
    const val RESPONSE_CHANNEL = "moristagram:token_response"

    /** moripath が受け付けるサーバー名 (撮影トークンの server) */
    val ACCEPTED_SERVERS: Set<String> = setOf("main", "res", "lobby")

    /** プロトコルのバージョン */
    const val VERSION = 1

    /** 要求の大きさ (バージョンの 1 byte と、UUID の 16 byte) */
    private const val REQUEST_SIZE = 17

    /** 成功を表す結果の番号 (失敗の番号は [MoristagramTokenFailure.code]) */
    private const val RESULT_SUCCESS = 0

    /** 文字列の長さとして表せる最大の byte 数 */
    private const val MAX_STRING_BYTES = 0xFFFF

    /**
     * 撮影トークンの要求を読み取る
     *
     * バージョンが違う要求にも「バージョンが合わない」と応答できるよう、その場合は先頭のバージョンと captureId だけを読み、
     * 後ろに知らない項目が続いていても受け付ける。
     *
     * @param message 受け取った byte 列
     * @return 読み取った要求。形式が壊れている場合は null
     */
    fun decodeRequest(message: ByteArray): MoristagramTokenRequest? {
        if (message.size < REQUEST_SIZE) return null
        val buffer = ByteBuffer.wrap(message)
        val version = buffer.get().toUByte().toInt()
        // 同じバージョンなら大きさは必ず決まっている
        if (version == VERSION && message.size != REQUEST_SIZE) return null
        return MoristagramTokenRequest(version, UUID(buffer.getLong(), buffer.getLong()))
    }

    /**
     * 成功の応答を作る
     *
     * @param captureId 要求に入っていた captureId
     * @param ttlSeconds トークンの残り秒数
     * @param moripathOrigin 画像の送信先になる moripath のオリジン
     * @param token 撮影トークン
     * @return mod に送る byte 列
     */
    fun encodeSuccess(captureId: UUID, ttlSeconds: Int, moripathOrigin: String, token: String): ByteArray =
        encodeResponse(captureId, RESULT_SUCCESS) {
            writeInt(ttlSeconds)
            writeString(moripathOrigin)
            writeString(token)
        }

    /**
     * 失敗の応答を作る (成功のときだけある項目は付けない)
     *
     * @param captureId 要求に入っていた captureId
     * @param failure 発行しなかった理由
     * @return mod に送る byte 列
     */
    fun encodeFailure(captureId: UUID, failure: MoristagramTokenFailure): ByteArray = encodeResponse(captureId, failure.code) {}

    /**
     * 応答に共通する先頭の項目を書き、残りを [body] に任せる
     */
    private fun encodeResponse(captureId: UUID, result: Int, body: DataOutputStream.() -> Unit): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).apply {
            writeByte(VERSION)
            writeLong(captureId.mostSignificantBits)
            writeLong(captureId.leastSignificantBits)
            writeByte(result)
            body()
        }
        return bytes.toByteArray()
    }

    /**
     * 文字列を長さ付きの UTF-8 で書く (DataOutputStream.writeUTF は標準の UTF-8 ではないため使わない)
     */
    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.encodeToByteArray()
        require(bytes.size <= MAX_STRING_BYTES) { "String is too long to encode: ${bytes.size} bytes" }
        writeShort(bytes.size)
        write(bytes)
    }
}
