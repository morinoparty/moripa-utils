/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.koin.core.component.inject
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import java.time.Clock
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.logging.Level
import java.util.logging.Logger

/**
 * オンラインのプレイヤーを 5 分の窓ごとに記録する
 *
 * 参加時 ([recordNow]) と、窓の境界ごとのタイマー ([start]) で、その時点の窓のビットを立てる。
 * 退出時には何も書き込まないため、サーバーが落ちても失うのは記録中の窓だけで、修復が必要なセッションも残らない。
 * プレイヤーごとに最後に書き込んだ窓を覚えておき、データベースへの書き込みは 1 人あたり 5 分に 1 回までにする。
 *
 * @param logger 書き込みの失敗を記録するロガー
 * @param clock 現在時刻 (テストで差し替える)
 */
class PlaytimeRecorder(
    private val logger: Logger,
    private val clock: Clock = Clock.systemUTC(),
) : MoripaUtilsKoinComponent {
    private val service: PlaytimeService by inject()
    private val playtimeScope: PlaytimeScope by inject()

    /** プレイヤーごとに最後に書き込んだ窓の番号 */
    private val lastWritten = ConcurrentHashMap<UUID, Long>()

    /**
     * 窓の境界ごとにオンラインのプレイヤーを記録するタイマーを開始する
     *
     * Minecraft のティックではなく実時間で次の境界まで待つため、サーバーが重くても窓がずれない。
     * 開始時 (起動時や再読み込み時) にも、既に接続しているプレイヤーを記録する。
     * [PlaytimeScope] を閉じると止まる。
     *
     * @param onlinePlayers オンラインのプレイヤーの UUID を返す関数 (Paper ではメインスレッドで読み取る)
     */
    fun start(onlinePlayers: suspend () -> Collection<UUID>) {
        playtimeScope.scope.launch {
            while (isActive) {
                recordOnlinePlayers(onlinePlayers)
                // 次の窓の始まりを少し過ぎるまで待つ (境界ちょうどに起きて前の窓と判定されないようにする)
                val now = clock.instant()
                val next = PlaytimeSlots.windowStart(PlaytimeSlots.windowIndex(now) + 1)
                delay(Duration.between(now, next).plus(BOUNDARY_MARGIN).toMillis())
            }
        }
    }

    /**
     * プレイヤーの参加を、現在の窓として記録する (書き込みは I/O スレッドで行う)
     *
     * @param playerUuid 参加したプレイヤーの UUID
     */
    fun recordNow(playerUuid: UUID) {
        val windowIndex = PlaytimeSlots.windowIndex(clock.instant())
        playtimeScope.scope.launch { record(playerUuid, windowIndex) }
    }

    /**
     * 退出したプレイヤーの書き込み済みの記録を忘れる (記録自体は何も書き込まない)
     *
     * @param playerUuid 退出したプレイヤーの UUID
     */
    fun forget(playerUuid: UUID) {
        lastWritten.remove(playerUuid)
    }

    /**
     * 窓のビットを書き込む (同じ窓を書き込み済みなら何もしない)
     *
     * 書き込みに失敗しても記録済みにはしないため、同じ窓の間にもう一度記録されれば書き込み直す。
     *
     * @param playerUuid プレイヤーの UUID
     * @param windowIndex 窓の番号
     */
    @Suppress("TooGenericExceptionCaught")
    suspend fun record(playerUuid: UUID, windowIndex: Long) {
        if (lastWritten[playerUuid] == windowIndex) return
        try {
            service.record(playerUuid, windowIndex)
            lastWritten[playerUuid] = windowIndex
        } catch (e: CancellationException) {
            // 無効化や再読み込みによるキャンセルは握りつぶさない
            throw e
        } catch (e: Exception) {
            // 無効化や再読み込みでスコープを閉じた直後に、データベースが先に閉じられて失敗したものは記録しない
            if (currentCoroutineContext().isActive) {
                logger.log(Level.WARNING, "Failed to record playtime for $playerUuid", e)
            }
        }
    }

    /**
     * オンラインのプレイヤーを現在の窓として記録する
     *
     * @param onlinePlayers オンラインのプレイヤーの UUID を返す関数
     */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun recordOnlinePlayers(onlinePlayers: suspend () -> Collection<UUID>) {
        val players = try {
            onlinePlayers()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 一覧を取れなかった窓は諦め、次の窓で記録し直す
            logger.log(Level.WARNING, "Failed to list online players for playtime", e)
            return
        }
        val windowIndex = PlaytimeSlots.windowIndex(clock.instant())
        players.forEach { record(it, windowIndex) }
    }

    companion object {
        /** 窓の境界から実際に記録するまでの余裕 */
        private val BOUNDARY_MARGIN: Duration = Duration.ofSeconds(1)
    }
}
