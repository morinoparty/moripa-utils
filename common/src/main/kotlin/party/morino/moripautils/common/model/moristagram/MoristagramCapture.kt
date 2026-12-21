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
 * 要求を受け取った時点の、サーバー側から見た撮影の状況
 *
 * @property playerUuid 撮影者の UUID
 * @property world Bukkit のワールド名
 * @property x ブロックの x 座標
 * @property y ブロックの y 座標
 * @property z ブロックの z 座標
 * @property nearby 近くのプレイヤーの UUID (近い順。公開してよいプレイヤーだけを含む)
 * @property online 同じサーバーにいるプレイヤーの UUID (先頭に [nearby] の全員を同じ順で含む。公開してよいプレイヤーだけを含む)
 */
data class MoristagramCapture(
    val playerUuid: UUID,
    val world: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val nearby: List<UUID>,
    val online: List<UUID>,
)
