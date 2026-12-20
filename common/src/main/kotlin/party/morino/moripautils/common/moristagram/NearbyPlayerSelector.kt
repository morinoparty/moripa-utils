/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import party.morino.moripautils.common.model.moristagram.NearbyCandidate
import java.util.UUID

/**
 * 撮影トークンに入れる「近くのプレイヤー」を選ぶ
 */
object NearbyPlayerSelector {
    /** 「近く」とみなす、撮影者からの直線距離 (ブロック) */
    private const val MAX_DISTANCE = 64.0

    /** トークンに入れる最大の人数 */
    private const val MAX_PLAYERS = 20

    /**
     * 候補から、近い順に最大 [MAX_PLAYERS] 人を選ぶ
     *
     * トークンの中身は誰でも読めるため、隠れているプレイヤーは必ずここ (署名の前) で除く。
     *
     * @param photographer 撮影者の UUID (結果には含めない)
     * @param candidates 撮影者と同じワールドにいるプレイヤー
     * @return 近くのプレイヤーの UUID (近い順)
     */
    fun select(photographer: UUID, candidates: Collection<NearbyCandidate>): List<UUID> =
        candidates
            .filter { it.uuid != photographer }
            .filter { it.visibleToPhotographer && !it.vanished && !it.spectator && !it.invisible }
            .filter { it.distanceSquared <= MAX_DISTANCE * MAX_DISTANCE }
            .sortedBy { it.distanceSquared }
            .take(MAX_PLAYERS)
            .map { it.uuid }
}
