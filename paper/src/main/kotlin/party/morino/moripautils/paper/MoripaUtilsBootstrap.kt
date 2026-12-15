/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper

import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.plugin.bootstrap.BootstrapContext
import io.papermc.paper.plugin.bootstrap.PluginBootstrap
import io.papermc.paper.plugin.bootstrap.PluginProviderContext
import org.bukkit.plugin.java.JavaPlugin
import org.incendo.cloud.CommandManager
import org.incendo.cloud.execution.ExecutionCoordinator
import org.incendo.cloud.paper.PaperCommandManager
import party.morino.moripautils.common.config.MoripaUtilsConfigLoader
import party.morino.moripautils.common.model.config.MoripaUtilsConfig
import party.morino.moripautils.paper.command.MoripaUtilsCommands
import java.io.IOException

/**
 * Paper のブートストラッパー
 *
 * Cloud のコマンドマネージャーはブートストラップ段階で生成する必要があるため、ここで生成してプラグイン本体へ渡す。
 * Cloud はブートストラップで登録したハンドラーの COMMANDS イベント (プラグインの有効化より前に発火する) で
 * コマンドの登録を締め切るため、各機能のコマンドもここで登録する。
 * どの機能を有効にするかは config.conf で決まるため、ここでも設定を読み込む。
 *
 * Cloud の Brigadier 連携を使えないサーバー (Minecraft 26.4 以降) では、ここではコマンドを登録せず、
 * プラグインの有効化時に Bukkit のコマンドマップへ登録する ([MoripaUtilsCommands] を参照)。
 */
@Suppress("unused", "UnstableApiUsage")
class MoripaUtilsBootstrap : PluginBootstrap {

    /** ブートストラップ段階で生成したコマンドマネージャー (createPlugin でプラグイン本体へ渡す) */
    private var commandManager: CommandManager<CommandSourceStack>? = null

    /** /ticket を登録したかどうか (再読み込みで ticket 機能を有効にした場合に再起動が必要か判定するためプラグイン本体へ渡す) */
    private var ticketCommandRegistered: Boolean = false

    /** プラグインの有効化時に Bukkit のコマンドマップへコマンドを登録するかどうか (Brigadier 連携を使えない場合) */
    private var registerCommandsOnEnable: Boolean = false

    override fun bootstrap(context: BootstrapContext) {
        if (!MoripaUtilsCommands.isBrigadierSupported()) {
            context.logger.warn(
                "Cloud does not support the Brigadier argument types of this server. " +
                    "Registering commands through the Bukkit command map when the plugin is enabled instead.",
            )
            registerCommandsOnEnable = true
            return
        }
        val manager =
            PaperCommandManager
                .builder()
                .executionCoordinator(ExecutionCoordinator.asyncCoordinator())
                .buildBootstrapped(context)
        MoripaUtilsCommands.configure(manager)
        commandManager = manager

        val config = loadConfigOrNull(context)
        // 設定が読み込めない場合は、機能ごとのコマンド (/ticket) を登録しない
        ticketCommandRegistered = MoripaUtilsCommands.registerAll(manager, ticketEnabled = config?.ticket?.enabled == true)
    }

    /**
     * コマンドの登録可否を決めるために config.conf を読み込む
     *
     * 設定が壊れている場合はコマンドを登録せずに続行する (エラーの詳細はプラグインの有効化時に改めて出し、そこで起動を止める)。
     *
     * @param context ブートストラップのコンテキスト (データフォルダとロガーを使う)
     * @return 読み込んだ設定、読み込めなかった場合は null
     */
    private fun loadConfigOrNull(context: BootstrapContext): MoripaUtilsConfig? = try {
        MoripaUtilsConfigLoader(context.dataDirectory, MoripaUtilsConfig()).load()
    } catch (e: IllegalStateException) {
        // 構文や値の誤り
        context.logger.warn("Skipping command registration because config.conf is invalid: {}", e.message)
        null
    } catch (e: IOException) {
        // データフォルダの作成や読み書きの失敗
        context.logger.warn("Skipping command registration because config.conf could not be read: {}", e.message)
        null
    }

    override fun createPlugin(context: PluginProviderContext): JavaPlugin {
        return MoripaUtils(commandManager, ticketCommandRegistered, registerCommandsOnEnable)
    }
}
