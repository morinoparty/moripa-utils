/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import org.koin.core.component.inject
import party.morino.moripautils.api.model.playtime.DailyPlaytime
import party.morino.moripautils.api.model.playtime.PlaytimeBlock
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.common.model.config.MoripaUtilsConfig
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * プレイ時間の記録と集計の窓口 (Facade)
 *
 * 記録は 5 分の窓の番号で受け取り、このサーバー (config.conf の server) の行として保存する。
 * 集計はブロックごと / 日本時間の日ごとに行う。
 */
class PlaytimeService : MoripaUtilsKoinComponent {
    private val repository: PlaytimeRepository by inject()
    private val config: MoripaUtilsConfig by inject()

    /**
     * プレイヤーが窓の間に接続していたことを記録する
     *
     * @param playerUuid プレイヤーの UUID
     * @param windowIndex 窓の番号 ([PlaytimeSlots.windowIndex])
     */
    suspend fun record(playerUuid: UUID, windowIndex: Long) {
        repository.markOnline(
            playerUuid = playerUuid,
            serverId = config.server,
            blockStart = PlaytimeSlots.blockStartOf(windowIndex),
            windows = 1 shl PlaytimeSlots.bitOf(windowIndex),
        )
    }

    /**
     * ブロックごとのプレイ時間を取得する
     *
     * @param playerUuid プレイヤーの UUID
     * @param from この時刻以降に始まるブロックを返す (含む)
     * @param to この時刻より前に始まるブロックを返す (含まない)
     * @param serverId 絞り込むサーバー。null の場合はすべてのサーバーを合わせる
     * @return ブロックの開始時刻の昇順に並んだ、プレイ時間が 0 でないブロック
     * @throws IllegalArgumentException to が from より前の場合
     */
    suspend fun blocks(playerUuid: UUID, from: Instant, to: Instant, serverId: String?): List<PlaytimeBlock> {
        require(!to.isBefore(from)) { "to ($to) must not be before from ($from)" }
        return PlaytimeAggregator.blocks(repository.findBlocks(playerUuid, from.epochSecond, to.epochSecond, serverId))
    }

    /**
     * 日本時間の日ごとのプレイ時間を取得する
     *
     * @param playerUuid プレイヤーの UUID
     * @param from 最初の日 (含む)
     * @param to 最後の日 (含む)
     * @param serverId 絞り込むサーバー。null の場合はすべてのサーバーを合わせる
     * @return 日付の昇順に並んだ、プレイ時間が 0 でない日
     * @throws IllegalArgumentException to が from より前の場合
     */
    suspend fun daily(playerUuid: UUID, from: LocalDate, to: LocalDate, serverId: String?): List<DailyPlaytime> {
        require(!to.isBefore(from)) { "to ($to) must not be before from ($from)" }
        // 最後の日の翌日 0:00 (日本時間) より前に始まるブロックまでを対象にする
        val records = repository.findBlocks(
            playerUuid,
            PlaytimeSlots.startOfDay(from).epochSecond,
            PlaytimeSlots.startOfDay(to.plusDays(1)).epochSecond,
            serverId,
        )
        return PlaytimeAggregator.daily(records)
    }
}
