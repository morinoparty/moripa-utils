/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram.di

import org.koin.core.module.Module
import org.koin.dsl.module
import party.morino.moripautils.common.moristagram.MoristagramSigningKey
import party.morino.moripautils.common.moristagram.MoristagramTokenIssuer
import party.morino.moripautils.common.moristagram.MoristagramTokenService
import java.util.logging.Logger

/**
 * moristagram 機能の Koin モジュールを生成するファクトリ
 *
 * Paper で moristagram 機能が有効で、署名鍵を読み込めた場合だけ読み込む。
 */
object MoristagramModule {
    /**
     * moristagram 機能のモジュールを生成する
     *
     * @param signingKey 撮影トークンに署名する鍵
     * @param logger 発行の失敗を記録するロガー
     * @return 撮影トークンを発行するサービスをシングルトンとして提供する Koin モジュール
     */
    fun create(signingKey: MoristagramSigningKey, logger: Logger): Module = module {
        single { MoristagramTokenIssuer(get(), signingKey) }
        single { MoristagramTokenService(get(), get(), logger) }
    }
}
