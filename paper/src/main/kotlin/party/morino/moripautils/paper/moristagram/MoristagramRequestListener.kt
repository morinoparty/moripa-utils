/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.moristagram

import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.entity.Player
import org.bukkit.plugin.messaging.PluginMessageListener
import org.koin.core.component.inject
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.common.model.moristagram.MoristagramCapture
import party.morino.moripautils.common.model.moristagram.PlayerCandidate
import party.morino.moripautils.common.moristagram.CapturePlayerSelector
import party.morino.moripautils.common.moristagram.MoristagramProtocol
import party.morino.moripautils.common.moristagram.MoristagramTokenService
import party.morino.moripautils.paper.MoripaUtils

/**
 * mod からの撮影トークンの要求を受け取り、同じプレイヤーに応答を返すリスナー
 *
 * Paper はプラグインメッセージをメインスレッドで渡すため、Bukkit の API をそのまま読み取る。
 */
class MoristagramRequestListener :
    PluginMessageListener,
    MoripaUtilsKoinComponent {
    private val plugin: MoripaUtils by inject()
    private val service: MoristagramTokenService by inject()

    override fun onPluginMessageReceived(channel: String, player: Player, message: ByteArray) {
        val response = service.respond(
            message = message,
            playerUuid = player.uniqueId,
            hasPermission = player.hasPermission(MoristagramPermissions.USE),
            capture = { captureOf(player) },
        ) ?: return
        player.sendPluginMessage(plugin, MoristagramProtocol.RESPONSE_CHANNEL, response)
    }

    /**
     * 現在のプレイヤーの位置と、近くのプレイヤー・同じサーバーにいるプレイヤーを読み取る
     *
     * @param player 撮影者
     * @return 撮影の状況
     */
    private fun captureOf(player: Player): MoristagramCapture {
        val location = player.location
        // 近くのプレイヤーが同じサーバーにいるプレイヤーに必ず含まれるよう、両方をこの 1 回の一覧から選ぶ
        // (Velocity でつながったほかのサーバーのプレイヤーは、この Paper の一覧に入らない)
        val candidates = player.server.onlinePlayers.map { candidateOf(it, player, location) }
        val players = CapturePlayerSelector.select(player.uniqueId, candidates)
        return MoristagramCapture(
            playerUuid = player.uniqueId,
            world = player.world.name,
            x = location.blockX,
            y = location.blockY,
            z = location.blockZ,
            nearby = players.nearby,
            online = players.online,
        )
    }

    /**
     * 同じサーバーにいるプレイヤーを、撮影トークンに入れるプレイヤーの候補にする
     *
     * @param other 候補のプレイヤー
     * @param photographer 撮影者
     * @param location 撮影者の位置
     */
    private fun candidateOf(other: Player, photographer: Player, location: Location): PlayerCandidate = PlayerCandidate(
        uuid = other.uniqueId,
        // 別のワールドとの距離は distanceSquared が例外を投げるため、測らずに null にする (同じワールドかは distanceSquared と同じく参照で比べる)
        distanceSquared = other.location.takeIf { it.world === location.world }?.distanceSquared(location),
        // MineAuth の isVanished と同じ判定 (EssentialsX や SuperVanish などは共通で "vanished" メタデータを設定する)
        vanished = other.getMetadata("vanished").any { it.asBoolean() },
        visibleToPhotographer = photographer.canSee(other),
        spectator = other.gameMode == GameMode.SPECTATOR,
        invisible = other.isInvisible,
    )
}
