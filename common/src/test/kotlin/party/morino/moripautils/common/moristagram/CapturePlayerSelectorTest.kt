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
import party.morino.moripautils.common.model.moristagram.PlayerCandidate
import java.util.UUID

class CapturePlayerSelectorTest {
    private val photographer = UUID.randomUUID()

    /** ほかのワールドのプレイヤーが並ぶ順 (UUID の文字列順) */
    private fun List<PlayerCandidate>.inOtherWorldOrder(): List<UUID> = map { it.uuid }.sortedBy { it.toString() }

    @Test
    @DisplayName("Excludes the photographer, hidden players and players out of range from nearby")
    fun excludesHiddenPlayers() {
        val atLimit = PlayerCandidate(UUID.randomUUID(), distanceSquared = 64.0 * 64.0)
        val near = PlayerCandidate(UUID.randomUUID(), distanceSquared = 1.0)
        val candidates = listOf(
            atLimit,
            PlayerCandidate(photographer, distanceSquared = 0.0),
            PlayerCandidate(UUID.randomUUID(), distanceSquared = 64.01 * 64.01),
            PlayerCandidate(UUID.randomUUID(), distanceSquared = 1.0, vanished = true),
            PlayerCandidate(UUID.randomUUID(), distanceSquared = 1.0, visibleToPhotographer = false),
            PlayerCandidate(UUID.randomUUID(), distanceSquared = 1.0, spectator = true),
            PlayerCandidate(UUID.randomUUID(), distanceSquared = 1.0, invisible = true),
            // 別のワールドにいるプレイヤー
            PlayerCandidate(UUID.randomUUID(), distanceSquared = null),
            near,
        )

        // ちょうど 64 ブロックは含み、近い順に並ぶ
        assertEquals(listOf(near.uuid, atLimit.uuid), CapturePlayerSelector.select(photographer, candidates).nearby)
    }

    @Test
    @DisplayName("Keeps the 20 nearest players in nearby")
    fun keepsNearestPlayers() {
        val candidates = (1..25).map { PlayerCandidate(UUID.randomUUID(), distanceSquared = it.toDouble()) }

        assertEquals(candidates.take(20).map { it.uuid }, CapturePlayerSelector.select(photographer, candidates.reversed()).nearby)
    }

    @Test
    @DisplayName("Lists players in every world with nearby first and without the photographer or hidden players")
    fun listsOnlinePlayers() {
        // スペクテイターと透明化しているプレイヤーは、近くのプレイヤーより近くても後ろに並ぶ
        val spectator = PlayerCandidate(UUID.randomUUID(), distanceSquared = 1.0, spectator = true)
        val invisible = PlayerCandidate(UUID.randomUUID(), distanceSquared = 4.0, invisible = true)
        val near = PlayerCandidate(UUID.randomUUID(), distanceSquared = 9.0)
        val far = PlayerCandidate(UUID.randomUUID(), distanceSquared = 100.0 * 100.0)
        val otherWorlds = List(3) { PlayerCandidate(UUID.randomUUID(), distanceSquared = null) }
        val candidates = listOf(
            far,
            otherWorlds[0],
            PlayerCandidate(photographer, distanceSquared = 0.0),
            near,
            PlayerCandidate(UUID.randomUUID(), distanceSquared = 1.0, vanished = true),
            PlayerCandidate(UUID.randomUUID(), distanceSquared = null, vanished = true),
            invisible,
            PlayerCandidate(UUID.randomUUID(), distanceSquared = 1.0, visibleToPhotographer = false),
            PlayerCandidate(UUID.randomUUID(), distanceSquared = null, visibleToPhotographer = false),
            otherWorlds[1],
            spectator,
            otherWorlds[2],
        )

        val players = CapturePlayerSelector.select(photographer, candidates)

        assertEquals(listOf(near.uuid), players.nearby)
        assertEquals(listOf(near, spectator, invisible, far).map { it.uuid } + otherWorlds.inOtherWorldOrder(), players.online)
    }

    @Test
    @DisplayName("Caps online at 100 players and always keeps every nearby player")
    fun capsOnlinePlayers() {
        // 近くにいるが写らない 30 人と、近くのプレイヤーの候補 25 人と、ほかのワールドの 100 人
        val spectators = (1..30).map { PlayerCandidate(UUID.randomUUID(), distanceSquared = it.toDouble(), spectator = true) }
        val visible = (1..25).map { PlayerCandidate(UUID.randomUUID(), distanceSquared = 1000.0 + it) }
        val otherWorlds = List(100) { PlayerCandidate(UUID.randomUUID(), distanceSquared = null) }

        val players = CapturePlayerSelector.select(photographer, (otherWorlds + spectators + visible).reversed())

        assertEquals(visible.take(20).map { it.uuid }, players.nearby)
        // 近くのプレイヤー 20 人、同じワールドの残り 35 人 (近い順)、ほかのワールドから 45 人
        assertEquals(
            players.nearby + spectators.map { it.uuid } + visible.drop(20).map { it.uuid } + otherWorlds.inOtherWorldOrder().take(45),
            players.online,
        )
        assertEquals(100, players.online.size)
    }
}
