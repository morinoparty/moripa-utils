/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * 撮影トークンの発行回数をプレイヤーごとに制限する
 *
 * 直近 [WINDOW_NANOS] の間に発行した時刻を覚えておき、[MAX_ISSUES] 回に達していたら断る。断った要求は数えない。
 * 退出時には記録を消さない (サーバーを移動するだけで制限を回避できてしまうため)。メインスレッドからだけ呼ぶこと。
 *
 * @param nanoTime 経過時間の計測に使う時計 (PC の時刻の変更に影響されないものを使う。テストで差し替える)
 */
class MoristagramRateLimiter(
    private val nanoTime: () -> Long = System::nanoTime,
) {
    /** プレイヤーごとの、直近に発行した時刻 (古い順) */
    private val issuedAt = mutableMapOf<UUID, ArrayDeque<Long>>()

    /**
     * 発行の枠を 1 回分使う
     *
     * @param playerUuid 発行を要求したプレイヤーの UUID
     * @return 発行してよい場合は true、回数の上限に達している場合は false
     */
    fun tryAcquire(playerUuid: UUID): Boolean {
        val now = nanoTime()
        // 期限を過ぎた記録は全員分ここで捨て、退出したプレイヤーの記録が残り続けないようにする
        issuedAt.values.removeIf { times ->
            while (times.isNotEmpty() && now - times.first() >= WINDOW_NANOS) {
                times.removeFirst()
            }
            times.isEmpty()
        }
        val times = issuedAt.getOrPut(playerUuid) { ArrayDeque() }
        if (times.size >= MAX_ISSUES) return false
        times.addLast(now)
        return true
    }

    companion object {
        /** 期間内に発行できる回数 */
        private const val MAX_ISSUES = 10

        /** 回数を数える期間 (60 秒) */
        private val WINDOW_NANOS = TimeUnit.SECONDS.toNanos(60)
    }
}
