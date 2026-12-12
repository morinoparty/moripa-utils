/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime.di

import org.koin.core.module.Module
import org.koin.dsl.module
import party.morino.moripautils.common.playtime.PlaytimeRecorder
import party.morino.moripautils.common.playtime.PlaytimeRepository
import party.morino.moripautils.common.playtime.PlaytimeScope
import party.morino.moripautils.common.playtime.PlaytimeService
import party.morino.moripautils.common.playtime.database.ExposedPlaytimeRepository
import party.morino.moripautils.common.playtime.database.PlaytimeDatabaseSchema
import java.util.logging.Logger

/**
 * playtime 機能の Koin モジュールを生成するファクトリ
 *
 * Paper で playtime 機能が有効な場合に読み込む。
 * プレイ時間は共有データベースに保存するため、[party.morino.moripautils.common.database.di.DatabaseModule] と一緒に読み込む。
 */
object PlaytimeModule {
    /**
     * playtime 機能のモジュールを生成する
     *
     * @param logger 書き込みの失敗などを記録するロガー
     * @return リポジトリ / サービス / 記録 / スコープをシングルトンとして提供する Koin モジュール
     */
    fun create(logger: Logger): Module = module {
        single { PlaytimeDatabaseSchema() }
        single<PlaytimeRepository> { ExposedPlaytimeRepository() }
        single { PlaytimeService() }
        single { PlaytimeScope() }
        single { PlaytimeRecorder(logger) }
    }
}
