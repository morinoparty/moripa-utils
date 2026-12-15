/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime.database

import org.jetbrains.exposed.v1.core.Table

/**
 * プレイ時間を保存する playtime_blocks テーブルの定義
 *
 * プレイヤー・サーバー・2 時間のブロックごとに 1 行で、プレイしなかったブロックの行は作らない。
 * 主キーの順 (プレイヤー, 時刻, サーバー) は「このプレイヤーのこの期間」という主な検索にそのまま使える。
 * 列名を変更すると既存のデータベースと互換性がなくなるため、変更する場合は移行処理を用意すること。
 */
object PlaytimeBlocksTable : Table("playtime_blocks") {
    /** プレイヤーの UUID (TicketsTable と同じく文字列で保存する) */
    val playerUuid = varchar("player_uuid", UUID_LENGTH)

    /** サーバーの識別子 (config.conf の server) */
    val serverId = varchar("server_id", SERVER_ID_LENGTH)

    /** ブロックの開始時刻 (UTC のエポック秒)。どのデータベースでも範囲の比較が同じように動くよう、timestamp ではなく整数にする */
    val blockStart = long("block_start")

    /** 接続していた 5 分の窓のビットマップ (24 ビット。ビット 0 がブロックの最初の 5 分) */
    val windows = integer("windows")

    override val primaryKey = PrimaryKey(playerUuid, blockStart, serverId)

    /** UUID 文字列の長さ (ハイフン込み) */
    private const val UUID_LENGTH = 36

    /** server_id の最大長 */
    private const val SERVER_ID_LENGTH = 64
}
