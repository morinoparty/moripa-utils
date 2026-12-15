/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.command

import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.plugin.bootstrap.PluginBootstrap
import org.bukkit.command.CommandSender
import org.bukkit.plugin.Plugin
import org.incendo.cloud.CommandManager
import org.incendo.cloud.SenderMapper
import org.incendo.cloud.execution.ExecutionCoordinator
import org.incendo.cloud.paper.LegacyPaperCommandManager
import org.incendo.cloud.setting.ManagerSetting
import party.morino.moripautils.paper.advancement.command.AdvancementCommandRegistrar
import party.morino.moripautils.paper.reload.command.ReloadCommandRegistrar
import party.morino.moripautils.paper.schematic.command.SchematicCommandRegistrar
import party.morino.moripautils.paper.ticket.command.TicketCommandRegistrar
import party.morino.moripautils.paper.worldtree.command.WorldTreeCommandRegistrar

/**
 * MoripaUtils のコマンドを Cloud のコマンドマネージャーへ登録する
 *
 * 通常は [party.morino.moripautils.paper.MoripaUtilsBootstrap] がブートストラップ段階で Paper のコマンド API
 * (Brigadier) を使う `PaperCommandManager` を作って登録する。
 * cloud-paper 2.0.1 は Minecraft 26.4 で削除された NMS クラス (ArgumentTypeInfos) を初期化時に参照するため、
 * そのクラスが無いサーバーでは、プラグインの有効化時に Bukkit のコマンドマップへ登録する
 * [LegacyPaperCommandManager] を使う (送信者は [BukkitCommandSourceStack] で包むので、コマンドの実装は変わらない)。
 */
@Suppress("UnstableApiUsage")
object MoripaUtilsCommands {
    /** cloud-paper の Brigadier 連携が参照する NMS クラス */
    private const val NMS_ARGUMENT_TYPE_REGISTRY = "net.minecraft.commands.synchronization.ArgumentTypeInfos"

    /**
     * cloud-paper の Brigadier 連携 (`PaperCommandManager`) をこのサーバーで使えるかを調べる
     *
     * TODO(https://github.com/Incendo/cloud-minecraft/pull/175): cloud-minecraft が 26.4 に対応したら、
     *   この判定と [createLegacyManager] / [BukkitCommandSourceStack] による代替の登録を削除する。
     *
     * @return NMS クラスがあり、ブートストラップ段階で `PaperCommandManager` を作れる場合は true
     */
    fun isBrigadierSupported(): Boolean = runCatching {
        // Paper の API と NMS は同じクラスローダーから読み込まれる
        Class.forName(NMS_ARGUMENT_TYPE_REGISTRY, false, PluginBootstrap::class.java.classLoader)
    }.isSuccess

    /**
     * Bukkit のコマンドマップへ登録する代替のコマンドマネージャーを作る
     *
     * プラグインが必要なため、ブートストラップではなくプラグインの有効化時 (メインスレッド) に呼ぶこと。
     *
     * @param plugin 有効化中のプラグイン
     * @return 送信者を [BukkitCommandSourceStack] で包むコマンドマネージャー
     */
    fun createLegacyManager(plugin: Plugin): CommandManager<CommandSourceStack> = LegacyPaperCommandManager(
        plugin,
        ExecutionCoordinator.asyncCoordinator(),
        SenderMapper.create<CommandSender, CommandSourceStack>(
            { sender -> BukkitCommandSourceStack(sender) },
            { stack -> stack.sender },
        ),
    ).also(::configure)

    /**
     * どのコマンドマネージャーにも共通の設定を行う
     *
     * @param manager 設定するコマンドマネージャー
     */
    fun configure(manager: CommandManager<CommandSourceStack>) {
        // 省略できる引数より前にフラグを書けるようにする (無効だと /ticket list --status open の --status がページ番号として解釈される)
        manager.settings().set(ManagerSetting.LIBERAL_FLAG_PARSING, true)
    }

    /**
     * MoripaUtils のコマンドをすべて登録する
     *
     * @param manager 登録先のコマンドマネージャー
     * @param ticketEnabled config.conf で ticket 機能が有効かどうか (無効な機能のコマンドは登録しない)
     * @return /ticket を登録したかどうか
     */
    fun registerAll(manager: CommandManager<CommandSourceStack>, ticketEnabled: Boolean): Boolean {
        // /mu reload はどの機能にも属さないため、config.conf の内容に関係なく登録する
        ReloadCommandRegistrar.register(manager)
        // /mu schematic upload は WorldEdit やストレージの有無が実行時に変わりうるため、常に登録して実行時に判定する
        SchematicCommandRegistrar.register(manager)
        // /mu worldtree は再読み込みで機能の有効 / 無効が変わりうるため、常に登録して実行時に判定する
        WorldTreeCommandRegistrar.register(manager)
        // /mu advancement restore は HuskSync の有無が実行時に変わりうるため、常に登録して実行時に判定する
        AdvancementCommandRegistrar.register(manager)
        if (ticketEnabled) {
            TicketCommandRegistrar.register(manager)
        }
        return ticketEnabled
    }
}
