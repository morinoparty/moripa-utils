/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.playtime

import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.koin.core.component.inject
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.common.playtime.PlaytimeRecorder

/**
 * プレイヤーの参加を、その時点の 5 分の窓として記録するリスナー
 *
 * 接続を続けている間の窓は [PlaytimeRecorder] のタイマーが記録する。退出時には何も書き込まない。
 */
class PlaytimeListener :
    Listener,
    MoripaUtilsKoinComponent {
    private val recorder: PlaytimeRecorder by inject()

    /**
     * 参加した窓を記録する (書き込みは I/O スレッドで行う)
     *
     * @param event 参加イベント
     */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerJoin(event: PlayerJoinEvent) {
        recorder.recordNow(event.player.uniqueId)
    }

    /**
     * 退出したプレイヤーの書き込み済みの記録を忘れる (データベースには書き込まない)
     *
     * @param event 退出イベント
     */
    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerQuit(event: PlayerQuitEvent) {
        recorder.forget(event.player.uniqueId)
    }
}
