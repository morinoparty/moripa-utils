/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import party.morino.moripautils.common.model.moristagram.NearbyCandidate
import java.util.UUID

/**
 * [NearbyPlayerSelector] の選び方のテスト
 */
class NearbyPlayerSelectorTest {
    private val photographer = UUID.randomUUID()

    @Test
    @DisplayName("Excludes the photographer, hidden players and players out of range")
    fun excludesHiddenPlayers() {
        val atLimit = NearbyCandidate(UUID.randomUUID(), distanceSquared = 64.0 * 64.0)
        val near = NearbyCandidate(UUID.randomUUID(), distanceSquared = 1.0)
        val candidates = listOf(
            atLimit,
            NearbyCandidate(photographer, distanceSquared = 0.0),
            NearbyCandidate(UUID.randomUUID(), distanceSquared = 64.01 * 64.01),
            NearbyCandidate(UUID.randomUUID(), distanceSquared = 1.0, vanished = true),
            NearbyCandidate(UUID.randomUUID(), distanceSquared = 1.0, visibleToPhotographer = false),
            NearbyCandidate(UUID.randomUUID(), distanceSquared = 1.0, spectator = true),
            NearbyCandidate(UUID.randomUUID(), distanceSquared = 1.0, invisible = true),
            near,
        )

        // ちょうど 64 ブロックは含み、近い順に並ぶ
        assertEquals(listOf(near.uuid, atLimit.uuid), NearbyPlayerSelector.select(photographer, candidates))
    }

    @Test
    @DisplayName("Keeps the 20 nearest players")
    fun keepsNearestPlayers() {
        val candidates = (1..25).map { NearbyCandidate(UUID.randomUUID(), distanceSquared = it.toDouble()) }

        assertEquals(candidates.take(20).map { it.uuid }, NearbyPlayerSelector.select(photographer, candidates.reversed()))
    }
}
