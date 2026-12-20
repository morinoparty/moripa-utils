/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * [MoristagramRateLimiter] の回数の数え方のテスト
 */
class MoristagramRateLimiterTest {
    private var seconds = 0L
    private val limiter = MoristagramRateLimiter { TimeUnit.SECONDS.toNanos(seconds) }

    @Test
    @DisplayName("Allows 10 issues per player in any 60 seconds")
    fun limitsPerPlayer() {
        val player = UUID.randomUUID()
        assertTrue(limiter.tryAcquire(player))
        seconds = 30
        repeat(9) { assertTrue(limiter.tryAcquire(player)) }
        assertFalse(limiter.tryAcquire(player))
        // ほかのプレイヤーには影響しない
        assertTrue(limiter.tryAcquire(UUID.randomUUID()))

        // 最初の 1 回から 60 秒経つと 1 回分だけ空き、断られた要求は枠を使わない
        seconds = 59
        assertFalse(limiter.tryAcquire(player))
        seconds = 60
        assertTrue(limiter.tryAcquire(player))
        assertFalse(limiter.tryAcquire(player))
    }
}
