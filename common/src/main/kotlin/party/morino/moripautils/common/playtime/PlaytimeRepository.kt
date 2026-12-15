/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import party.morino.moripautils.common.model.playtime.PlaytimeRecord
import java.util.UUID

/**
 * プレイ時間 (5 分の窓のビットマップ) を保存するリポジトリ
 */
interface PlaytimeRepository {
    /**
     * 窓のビットを、保存済みのビットマップに論理和で加える (行が無ければ作る)
     *
     * 読み出してから書き込むのではなく 1 つの upsert で行うため、同じ値を何度書き込んでも結果は変わらない。
     *
     * @param playerUuid プレイヤーの UUID
     * @param serverId サーバーの識別子 (config.conf の server)
     * @param blockStart ブロックの開始時刻 (UTC のエポック秒)
     * @param windows 加える窓のビット
     */
    suspend fun markOnline(playerUuid: UUID, serverId: String, blockStart: Long, windows: Int)

    /**
     * プレイヤーのブロックを期間で取得する
     *
     * @param playerUuid プレイヤーの UUID
     * @param fromBlockStart この時刻 (エポック秒) 以降に始まるブロックを返す (含む)
     * @param toBlockStart この時刻 (エポック秒) より前に始まるブロックを返す (含まない)
     * @param serverId 絞り込むサーバー。null の場合はすべてのサーバーの行を返す
     * @return 該当する行 (順序は問わない)
     */
    suspend fun findBlocks(playerUuid: UUID, fromBlockStart: Long, toBlockStart: Long, serverId: String?): List<PlaytimeRecord>
}
