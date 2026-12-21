/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.model.moristagram

import java.util.UUID

/**
 * 撮影者と同じサーバーにいる、撮影トークンに入れるプレイヤーの候補
 *
 * @property uuid 候補の UUID
 * @property distanceSquared 撮影者からの直線距離の 2 乗。撮影者と別のワールドにいる場合は null (距離を測れないため)
 * @property vanished vanish 中かどうか
 * @property visibleToPhotographer 撮影者から見えるか (Bukkit の canSee)
 * @property spectator スペクテイターモードかどうか
 * @property invisible 透明化しているかどうか
 */
data class PlayerCandidate(
    val uuid: UUID,
    val distanceSquared: Double?,
    val vanished: Boolean = false,
    val visibleToPhotographer: Boolean = true,
    val spectator: Boolean = false,
    val invisible: Boolean = false,
)
