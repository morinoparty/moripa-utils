/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.moristagram

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.metadata.FixedMetadataValue
import org.bukkit.plugin.Plugin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.mockbukkit.mockbukkit.entity.PlayerMock
import party.morino.moripautils.common.config.MoripaUtilsConfigLoader
import party.morino.moripautils.common.model.reload.ReloadResult
import party.morino.moripautils.common.moristagram.MoristagramKeyStore
import party.morino.moripautils.common.moristagram.MoristagramProtocol
import party.morino.moripautils.paper.MoripaUtilsTest
import java.io.File
import java.nio.ByteBuffer
import java.util.Base64
import java.util.UUID
import kotlin.test.assertIs

/**
 * 設定の有効 / 無効に合わせたチャンネルの登録と、Bukkit から読み取った値がトークンに入ることを検証する
 */
@ExtendWith(MoripaUtilsTest::class)
class MoristagramFeatureTest {
    private val plugin get() = MoripaUtilsTest.plugin
    private val server get() = MoripaUtilsTest.server
    private val privateKeyFile: File get() = plugin.dataFolder.resolve("generated/${MoristagramKeyStore.PRIVATE_KEY_FILE_NAME}")

    /** 要求と応答のチャンネルが両方とも登録されているかどうか (片方だけの状態は許さない) */
    private val registered: Boolean
        get() {
            val incoming = server.messenger.isIncomingChannelRegistered(plugin, MoristagramProtocol.REQUEST_CHANNEL)
            assertEquals(incoming, server.messenger.isOutgoingChannelRegistered(plugin, MoristagramProtocol.RESPONSE_CHANNEL))
            return incoming
        }

    /** config.conf を書き換えて再読み込みする */
    private fun reloadWith(enabled: Boolean) {
        plugin.dataFolder.resolve(MoripaUtilsConfigLoader.CONFIG_FILE_NAME).writeText(
            """
            server = res
            moristagram { enabled = $enabled, moripathOrigin = "https://moripath.example.com" }
            """.trimIndent(),
        )
        assertIs<ReloadResult.Success>(runBlocking { plugin.reload() })
    }

    @Test
    @DisplayName("Registers the channels only while enabled with a usable key")
    fun followsConfigAndKey() {
        // サーバーはテスト間で共有されるため、ほかのテストが作った鍵を消してから始める
        privateKeyFile.delete()
        // 無効なら鍵も作らない
        reloadWith(enabled = false)
        assertFalse(registered)
        assertFalse(privateKeyFile.exists())

        reloadWith(enabled = true)
        assertTrue(registered)
        val key = privateKeyFile.readText()

        // 有効なまま再読み込みしても、登録が重複せず鍵も変わらない
        reloadWith(enabled = true)
        assertEquals(1, server.messenger.getIncomingChannelRegistrations(plugin, MoristagramProtocol.REQUEST_CHANNEL).size)
        assertEquals(key, privateKeyFile.readText())

        // 壊れた鍵ではこの機能だけが止まり、鍵は書き換えない
        privateKeyFile.writeText("broken")
        reloadWith(enabled = true)
        assertFalse(registered)
        assertTrue(plugin.isEnabled)
        assertEquals("broken", privateKeyFile.readText())

        privateKeyFile.writeText(key)
        reloadWith(enabled = true)
        assertTrue(registered)
        reloadWith(enabled = false)
        assertFalse(registered)
    }

    @Test
    @DisplayName("Signs the server-side position and only the players that may be disclosed")
    fun signsServerSideState() {
        reloadWith(enabled = true)
        val world = server.addSimpleWorld("world_nether")
        val photographer = ReceivingPlayer()
        server.addPlayer(photographer)
        photographer.teleport(Location(world, -12.5, 64.9, 200.0))
        // 撮影者から dx ブロック離れた場所にいるプレイヤー
        fun playerAt(dx: Double): PlayerMock = server.addPlayer().apply { teleport(photographer.location.add(dx, 0.0, 0.0)) }
        val far = playerAt(60.0)
        val near = playerAt(5.0)
        val beyond = playerAt(65.0)
        val spectator = playerAt(2.0).apply { gameMode = GameMode.SPECTATOR }
        val invisible = playerAt(3.0).apply { isInvisible = true }
        val vanished = playerAt(1.0).apply { setMetadata("vanished", FixedMetadataValue(plugin, true)) }
        val hidden = playerAt(1.0).also { photographer.hidePlayer(plugin, it) }
        // 別のワールドの同じ座標にいるプレイヤー
        val elsewhere = server.addPlayer().apply { teleport(Location(server.addSimpleWorld("world_the_end"), -12.5, 64.9, 200.0)) }

        val claims = requestToken(photographer)

        assertEquals("res", claims.getValue("server").jsonPrimitive.content)
        assertEquals(photographer.uniqueId.toString(), claims.getValue("sub").jsonPrimitive.content)
        assertEquals("world_nether", claims.getValue("world").jsonPrimitive.content)
        // 負の座標も切り捨てる
        assertEquals(Json.parseToJsonElement("""{"x":-13,"y":64,"z":200}"""), claims.getValue("pos"))
        assertEquals(
            listOf(near, far).map { it.uniqueId.toString() },
            claims.getValue("nearby").jsonArray.map { it.jsonPrimitive.content },
        )
        // 近くのプレイヤーを先頭に、同じワールドのほかのプレイヤーが近い順に続き、別のワールドのプレイヤーも入る
        val online = claims.getValue("online").jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf(near, far, spectator, invisible, beyond).map { it.uniqueId.toString() }, online.take(5))
        assertTrue(elsewhere.uniqueId.toString() in online.drop(5))
        // 撮影者本人と、Tab のプレイヤー一覧でも撮影者に見えないプレイヤーは入らない
        assertTrue(listOf(photographer, vanished, hidden).none { it.uniqueId.toString() in online })
    }

    /** 要求を送り、返ってきた撮影トークンのクレームを読む */
    private fun requestToken(player: ReceivingPlayer): JsonObject {
        val captureId = UUID.randomUUID()
        val request = ByteBuffer.allocate(17).put(1).putLong(captureId.mostSignificantBits).putLong(captureId.leastSignificantBits)
        server.messenger.dispatchIncomingMessage(player, MoristagramProtocol.REQUEST_CHANNEL, request.array())

        val (channel, response) = player.received.single()
        assertEquals(MoristagramProtocol.RESPONSE_CHANNEL, channel)
        assertEquals(0, response[17].toInt())
        // 応答の最後の項目がトークンで、ドットで区切った 2 番目がクレームになる (オリジンにもドットがあるため後ろから数える)
        val claims = response.decodeToString().split(".").let { it[it.size - 2] }
        return Json.parseToJsonElement(Base64.getUrlDecoder().decode(claims).decodeToString()).jsonObject
    }

    /** 受け取ったプラグインメッセージを覚えておくプレイヤー (PlayerMock は捨ててしまうため) */
    private class ReceivingPlayer : PlayerMock(MoripaUtilsTest.server, "photographer") {
        val received = mutableListOf<Pair<String, ByteArray>>()

        override fun sendPluginMessage(source: Plugin, channel: String, message: ByteArray) {
            super.sendPluginMessage(source, channel, message)
            received.add(channel to message)
        }
    }
}
