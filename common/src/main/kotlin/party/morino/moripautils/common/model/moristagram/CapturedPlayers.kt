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
 * 撮影トークンに入れるプレイヤー (どちらも公開してよいプレイヤーだけを含み、撮影者本人は含まない)
 *
 * @property nearby 近くのプレイヤーの UUID (近い順)
 * @property online 同じサーバーにいるプレイヤーの UUID (先頭に [nearby] の全員を同じ順で含む)
 */
data class CapturedPlayers(
    val nearby: List<UUID>,
    val online: List<UUID>,
)
