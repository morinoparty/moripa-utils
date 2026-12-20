/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import party.morino.moripautils.common.model.config.MoristagramConfig
import party.morino.moripautils.common.model.moristagram.MoristagramCapture
import party.morino.moripautils.common.model.moristagram.MoristagramTokenFailure
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger

/**
 * 撮影トークンの要求を受け取り、応答を作る
 *
 * @param config 登録したときのコンテナにある moristagram 機能の設定
 * @param issuer 撮影トークンを発行する役
 * @param logger 発行の失敗を記録するロガー
 */
class MoristagramTokenService(
    private val config: MoristagramConfig,
    private val issuer: MoristagramTokenIssuer,
    private val logger: Logger,
) {
    private val rateLimiter = MoristagramRateLimiter()

    /**
     * 要求に対する応答を作る
     *
     * @param message 受け取った要求の byte 列
     * @param playerUuid 要求したプレイヤーの UUID
     * @param hasPermission 要求したプレイヤーが機能を使う権限を持つかどうか
     * @param capture 撮影の状況を読み取る関数 (発行するときだけ呼ぶ)
     * @return mod に送る応答の byte 列。要求の形式が壊れていて応答しない場合は null
     */
    fun respond(
        message: ByteArray,
        playerUuid: UUID,
        hasPermission: Boolean,
        capture: () -> MoristagramCapture,
    ): ByteArray? {
        val request = MoristagramProtocol.decodeRequest(message) ?: return null
        val failure = when {
            request.version != MoristagramProtocol.VERSION -> MoristagramTokenFailure.UNSUPPORTED_VERSION
            !hasPermission -> MoristagramTokenFailure.NO_PERMISSION
            !rateLimiter.tryAcquire(playerUuid) -> MoristagramTokenFailure.RATE_LIMITED
            else -> return issue(request.captureId, playerUuid, capture)
        }
        return MoristagramProtocol.encodeFailure(request.captureId, failure)
    }

    /**
     * 撮影トークンを発行して応答にする (失敗しても mod を待たせないよう、エラーの応答を返す)
     */
    @Suppress("TooGenericExceptionCaught")
    private fun issue(captureId: UUID, playerUuid: UUID, capture: () -> MoristagramCapture): ByteArray = try {
        val token = issuer.issue(capture())
        MoristagramProtocol.encodeSuccess(captureId, config.tokenLifetimeSeconds, config.moripathOrigin, token)
    } catch (e: Exception) {
        logger.log(Level.SEVERE, "Failed to issue a moristagram token for $playerUuid", e)
        MoristagramProtocol.encodeFailure(captureId, MoristagramTokenFailure.INTERNAL_ERROR)
    }
}
