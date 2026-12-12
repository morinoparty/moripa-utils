/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime.api

import kotlinx.coroutines.future.future
import party.morino.moripautils.api.model.playtime.DailyPlaytime
import party.morino.moripautils.api.model.playtime.PlaytimeBlock
import party.morino.moripautils.api.playtime.PlaytimeAPI
import party.morino.moripautils.common.di.MoripaUtilsKoinContext
import party.morino.moripautils.common.playtime.PlaytimeScope
import party.morino.moripautils.common.playtime.PlaytimeService
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.CompletableFuture

/**
 * [PlaytimeAPI] の実装 (Adapter)
 *
 * 集計は [PlaytimeService] にそのまま任せ、ここでは Future への変換と引数の検証だけを行う。
 * 再読み込みのたびに Koin コンテナが作り直されるため、サービスは呼び出しのたびにコンテナから取り出す。
 */
class PlaytimeAPIAdapter : PlaytimeAPI {
    override fun getBlocks(playerUuid: UUID, from: Instant, to: Instant, serverId: String?): CompletableFuture<List<PlaytimeBlock>> {
        // 呼び出し側のバグは早めに気付けるよう、サービスに渡す前に失敗させる
        if (to.isBefore(from)) {
            return CompletableFuture.failedFuture(IllegalArgumentException("to ($to) must not be before from ($from)"))
        }
        return runWithService { service -> service.blocks(playerUuid, from, to, serverId) }
    }

    override fun getDailyTotals(
        playerUuid: UUID,
        from: LocalDate,
        to: LocalDate,
        serverId: String?,
    ): CompletableFuture<List<DailyPlaytime>> {
        if (to.isBefore(from)) {
            return CompletableFuture.failedFuture(IllegalArgumentException("to ($to) must not be before from ($from)"))
        }
        return runWithService { service -> service.daily(playerUuid, from, to, serverId) }
    }

    /**
     * playtime 機能のスコープで処理を行い、結果を Future に変換する
     *
     * @param block サービスを受け取って結果を返す処理
     * @return 処理結果で完了する Future。playtime 機能が無効な場合は [IllegalStateException] で完了する
     */
    private fun <T> runWithService(block: suspend (PlaytimeService) -> T): CompletableFuture<T> {
        // プラグインが有効になっていない場合はコンテナが存在しない
        val koin = MoripaUtilsKoinContext.getOrNull()
            ?: return CompletableFuture.failedFuture(IllegalStateException("MoripaUtils is not enabled"))
        // PlaytimeService は playtime 機能が有効な場合だけ読み込まれる
        val service = koin.getOrNull<PlaytimeService>()
            ?: return CompletableFuture.failedFuture(IllegalStateException("Playtime feature is disabled"))
        return koin.get<PlaytimeScope>().scope.future { block(service) }
    }
}
