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
 * mod から届いた撮影トークンの要求
 *
 * @property version mod が使うプロトコルのバージョン
 * @property captureId mod が撮影ごとに付けた ID (応答にそのまま入れて返す)
 */
data class MoristagramTokenRequest(
    val version: Int,
    val captureId: UUID,
)
