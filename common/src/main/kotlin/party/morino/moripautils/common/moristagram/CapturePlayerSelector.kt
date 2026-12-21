/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import party.morino.moripautils.common.model.moristagram.CapturedPlayers
import party.morino.moripautils.common.model.moristagram.PlayerCandidate
import java.util.UUID

/**
 * 撮影トークンに入れる「近くのプレイヤー」と「同じサーバーにいるプレイヤー」を選ぶ
 *
 * トークンの中身は誰でも読めるため、隠れているプレイヤーは必ずここ (署名の前) で除く。
 */
object CapturePlayerSelector {
    /** 「近く」とみなす、撮影者からの直線距離 (ブロック) */
    private const val MAX_DISTANCE = 64.0

    /** 「近くのプレイヤー」に入れる最大の人数 */
    private const val MAX_NEARBY_PLAYERS = 20

    /** 「同じサーバーにいるプレイヤー」に入れる最大の人数 (トークンを小さく保つため) */
    private const val MAX_ONLINE_PLAYERS = 100

    /**
     * 同じ候補の一覧から、近くのプレイヤーと同じサーバーにいるプレイヤーを選ぶ
     *
     * - 近くのプレイヤー: 同じワールドで [MAX_DISTANCE] ブロック以内にいるプレイヤーを、近い順に最大 [MAX_NEARBY_PLAYERS] 人
     * - 同じサーバーにいるプレイヤー: 先頭に近くのプレイヤーの全員を同じ順で入れ、同じワールドのほかのプレイヤー (近い順)、
     *   ほかのワールドのプレイヤー (UUID の文字列順) を続けて、最大 [MAX_ONLINE_PLAYERS] 人
     *
     * @param photographer 撮影者の UUID (結果には含めない)
     * @param candidates 撮影者と同じサーバーにいるプレイヤー (ワールドは問わない)
     * @return 撮影トークンに入れるプレイヤー
     */
    fun select(photographer: UUID, candidates: Collection<PlayerCandidate>): CapturedPlayers {
        // 撮影者本人と、Tab のプレイヤー一覧でも撮影者に見えないプレイヤーは、どちらにも入れない
        val listed = candidates.filter { it.uuid != photographer && it.isListedFor() }
        // 同じワールドのプレイヤーを近い順に並べる (sortedBy は安定なので、同じ距離なら候補の順のまま)
        val sameWorld = listed.filter { it.distanceSquared != null }.sortedBy { it.distanceSquared }
        // ほかのワールドのプレイヤーは、Bukkit の一覧の順に左右されないよう UUID の文字列順にする
        val otherWorlds = listed.filter { it.distanceSquared == null }.sortedBy { it.uuid.toString() }

        val nearby = sameWorld
            // スペクテイターと透明化しているプレイヤーは写っていないため、近くのプレイヤーには入れない
            .filter { !it.spectator && !it.invisible }
            .filter { it.isNear() }
            .take(MAX_NEARBY_PLAYERS)
            .map { it.uuid }
        // 近くのプレイヤーを先頭に置いてから切り詰めるため、近くのプレイヤーは必ずすべて含まれる (20 人 < 100 人)
        val online = (nearby + (sameWorld + otherWorlds).map { it.uuid })
            .distinct()
            .take(MAX_ONLINE_PLAYERS)
        return CapturedPlayers(nearby, online)
    }

    /**
     * Tab のプレイヤー一覧で撮影者に見えるかどうか
     *
     * スペクテイターと透明化しているプレイヤーは一覧に出るため、ここでは除かない。
     */
    private fun PlayerCandidate.isListedFor(): Boolean = visibleToPhotographer && !vanished

    /**
     * 撮影者と同じワールドで、[MAX_DISTANCE] ブロック以内にいるかどうか
     */
    private fun PlayerCandidate.isNear(): Boolean {
        val distanceSquared = distanceSquared ?: return false
        return distanceSquared <= MAX_DISTANCE * MAX_DISTANCE
    }
}
