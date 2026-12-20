/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper

import com.github.shynixn.mccoroutine.bukkit.SuspendingJavaPlugin
import com.github.shynixn.mccoroutine.bukkit.minecraftDispatcher
import io.papermc.paper.command.brigadier.CommandSourceStack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.incendo.cloud.CommandManager
import org.koin.core.component.get
import party.morino.moripautils.common.MoripaUtilsCommon
import party.morino.moripautils.common.config.MoripaUtilsConfigLoader
import party.morino.moripautils.common.database.MoripaUtilsDatabase
import party.morino.moripautils.common.database.di.DatabaseModule
import party.morino.moripautils.common.di.CommonModule
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.common.di.MoripaUtilsKoinContext
import party.morino.moripautils.common.model.config.MoripaUtilsConfig
import party.morino.moripautils.common.model.config.ObservabilityConfig
import party.morino.moripautils.common.model.config.StorageConfig
import party.morino.moripautils.common.model.reload.ReloadResult
import party.morino.moripautils.common.moristagram.MoristagramKeyStore
import party.morino.moripautils.common.moristagram.MoristagramProtocol
import party.morino.moripautils.common.moristagram.di.MoristagramModule
import party.morino.moripautils.common.observability.http.MetricsHttpServer
import party.morino.moripautils.common.playtime.PlaytimeRecorder
import party.morino.moripautils.common.playtime.PlaytimeScope
import party.morino.moripautils.common.playtime.di.PlaytimeModule
import party.morino.moripautils.common.observability.metrics.JvmMetricsCollector
import party.morino.moripautils.common.observability.metrics.MetricsCollector
import party.morino.moripautils.common.observability.metrics.MetricsExporter
import party.morino.moripautils.common.observability.metrics.SampledMetricsCollector
import party.morino.moripautils.common.observability.otlp.OtlpMetricsPusher
import party.morino.moripautils.common.schematic.di.SchematicModule
import party.morino.moripautils.common.storage.ObjectStorage
import party.morino.moripautils.common.storage.di.StorageModule
import party.morino.moripautils.common.ticket.TicketService
import party.morino.moripautils.common.ticket.api.TicketApiScope
import party.morino.moripautils.common.ticket.di.TicketModule
import party.morino.moripautils.api.MoripaUtilsAPI
import party.morino.moripautils.paper.api.PaperMoripaUtilsAPI
import party.morino.moripautils.paper.command.MoripaUtilsCommands
import party.morino.moripautils.paper.di.PaperModule
import party.morino.moripautils.paper.mineauth.MineAuthIntegration
import party.morino.moripautils.paper.moristagram.MoristagramRequestListener
import party.morino.moripautils.paper.observability.metrics.ChunkEventListener
import party.morino.moripautils.paper.observability.metrics.MetricsSampler
import party.morino.moripautils.paper.observability.metrics.PlayerEventListener
import party.morino.moripautils.paper.observability.metrics.PlayerMetricsCollector
import party.morino.moripautils.paper.observability.metrics.ServerInfoCollector
import party.morino.moripautils.paper.observability.metrics.TickDurationListener
import party.morino.moripautils.paper.observability.metrics.TickMetricsCollector
import party.morino.moripautils.paper.observability.metrics.WorldMetricsCollector
import party.morino.moripautils.paper.playtime.PlaytimeListener
import party.morino.moripautils.paper.ticket.TicketJoinListener
import party.morino.moripautils.paper.ticket.di.PaperTicketModule
import party.morino.moripautils.paper.worldtree.WorldTreeService
import party.morino.moripautils.paper.worldtree.di.PaperWorldTreeModule
import java.io.IOException
import java.util.logging.Level

/**
 * MoripaUtils の Paper 向けプラグイン本体
 *
 * 有効化時に設定を読み込み、このプラグイン専用の Koin コンテナを起動して各機能を初期化する。
 * observability 機能が有効な場合は、メトリクスコレクターを登録して Prometheus 用の HTTP サーバーと
 * メインスレッドのサンプラーを起動する。
 * ticket 機能が有効な場合は、/ticket が使うサービスと参加時の案内を読み込む。
 * playtime 機能が有効な場合は、プレイヤーの接続を 5 分の窓ごとに記録する。
 * ticket / playtime のどちらかが有効で MineAuth があれば、有効な機能の HTTP API を登録する。
 * storage が設定されている場合は、schematic のアップロード (/mu schematic upload と公開 API) が使うストレージを読み込む。
 * world tree 機能が有効な場合は、/mu worldtree が使うサービスを読み込み、サーバーの起動時だけ世界樹を現在の月の季節にする。
 * moristagram 機能が有効な場合は、撮影トークンの署名鍵を用意し、mod と通信するチャンネルを登録する。
 * /mu reload ([reload]) では、各機能を停止してから新しい設定で Koin コンテナごと作り直す。
 *
 * @param commandManager ブートストラップ段階で生成した Cloud のコマンドマネージャー。
 *   MockBukkit のテストなどブートストラッパーを経由せずに生成された場合や、[registerCommandsOnEnable] の場合は null
 * @param ticketCommandRegistered ブートストラップ段階で /ticket を登録したかどうか
 * @property registerCommandsOnEnable 有効化時に Bukkit のコマンドマップへコマンドを登録するかどうか
 *   (Cloud の Brigadier 連携を使えないサーバーでブートストラッパーが true にする。[MoripaUtilsCommands] を参照)
 */
open class MoripaUtils(
    commandManager: CommandManager<CommandSourceStack>? = null,
    ticketCommandRegistered: Boolean = false,
    private val registerCommandsOnEnable: Boolean = false,
) : SuspendingJavaPlugin(),
    MoripaUtilsKoinComponent {

    /**
     * Cloud のコマンドマネージャー
     *
     * ブートストラップ段階で生成したもの、または [registerCommandsOnEnable] のときに有効化時に生成したもの。
     * どちらでもない場合 (MockBukkit のテストなど) は null。
     */
    var commandManager: CommandManager<CommandSourceStack>? = commandManager
        private set

    /** /ticket を登録したかどうか (再読み込みで ticket 機能を有効にしてもコマンドは増えないため、再起動が必要かの判定に使う) */
    private var ticketCommandRegistered: Boolean = ticketCommandRegistered

    /** 再読み込みの同時実行を防ぐロック (/mu reload が連打されても 1 回ずつ処理する) */
    private val reloadMutex = Mutex()

    /**
     * 自分で登録した Bukkit のイベントリスナー
     *
     * プラグインの無効化時は Bukkit が自動で解除するが、再読み込み時は自前で解除しないと二重に登録される。
     * Cloud などがこのプラグイン名義で登録したリスナーまで消さないよう、HandlerList.unregisterAll(plugin) は使わない。
     */
    private val registeredListeners = mutableListOf<Listener>()

    /**
     * MineAuth に登録した HTTP API (ticket / playtime。未登録なら null)
     *
     * MineAuth の型を参照すると MineAuth が無い環境でクラス解決に失敗するため、AutoCloseable として保持する。
     */
    private var mineAuthRegistration: AutoCloseable? = null

    override suspend fun onEnableAsync() {
        val config = loadConfig()
        if (registerCommandsOnEnable) {
            // Bukkit のコマンドマップへの登録はメインスレッドで行う (onEnableAsync は最初の中断までメインスレッドで動く)
            val manager = MoripaUtilsCommands.createLegacyManager(this)
            commandManager = manager
            ticketCommandRegistered = MoripaUtilsCommands.registerAll(manager, ticketEnabled = config.ticket.enabled)
        }
        setupKoin(config)
        MoripaUtilsCommon.init()
        startFeatures(config)
        // 世界樹の自動切り替えは起動時だけ行う (/mu reload では行わず、コマンドで手動で切り替えた季節を保つ)
        if (config.worldTree.enabled) {
            scheduleWorldTreeStartup()
        }
        // 公開 API は呼び出し時に Koin から依存を取り出すため、再読み込みしても設定し直す必要はない
        MoripaUtilsAPI.setInstance(PaperMoripaUtilsAPI())

        logger.info("${pluginMeta.name} v${pluginMeta.version} has been enabled!")
    }

    override suspend fun onDisableAsync() {
        stopFeatures()
        // 専用コンテナを閉じる (他プラグインの Koin には影響しない)
        MoripaUtilsKoinContext.stop()
        logger.info("${pluginMeta.name} has been disabled!")
    }

    /**
     * config.conf を読み込み直し、すべての機能を新しい設定で起動し直す (/mu reload)
     *
     * 先に新しい設定を検証し、不正な場合は稼働中の機能に触れずに失敗を返す。
     * 検証に成功した場合だけ、各機能の停止 → Koin コンテナの作り直し → 各機能の起動 をメインスレッドで行う。
     * Cloud の非同期コーディネーターなど、どのスレッドから呼んでもよい。
     *
     * @return 再読み込みの結果
     */
    suspend fun reload(): ReloadResult {
        // 実行中の再読み込みを待たせるより、重複した要求だと伝える方が分かりやすい
        if (!reloadMutex.tryLock()) {
            return ReloadResult.InProgress
        }
        try {
            // ファイルの読み込みはメインスレッドを止めないよう I/O スレッドで行う
            val config = try {
                withContext(Dispatchers.IO) { createConfigLoader().load() }
            } catch (e: IllegalStateException) {
                // 構文や値の誤り
                logger.warning("Reload aborted because ${MoripaUtilsConfigLoader.CONFIG_FILE_NAME} is invalid: ${e.message}")
                return ReloadResult.InvalidConfig(e.message ?: e.toString())
            } catch (e: IOException) {
                // ファイルの読み書きの失敗
                logger.warning("Reload aborted because ${MoripaUtilsConfigLoader.CONFIG_FILE_NAME} could not be read: ${e.message}")
                return ReloadResult.InvalidConfig(e.message ?: e.toString())
            }

            // リスナーの登録 / 解除やサンプラーの初回サンプリングはメインスレッドで行う必要がある
            withContext(minecraftDispatcher) {
                stopFeatures()
                // start() は古いコンテナを閉じてから作り直す
                setupKoin(config)
                startFeatures(config)
            }
            logger.info("Reloaded ${MoripaUtilsConfigLoader.CONFIG_FILE_NAME}")

            // /ticket は起動時 (ブートストラップ段階、または代替の登録では有効化時) にしか登録できない
            val restartRequired = config.ticket.enabled && !ticketCommandRegistered
            if (restartRequired) {
                logger.warning("Ticket was enabled by reload, but /ticket is not registered until the server restarts")
            }
            return ReloadResult.Success(restartRequiredForCommands = restartRequired)
        } finally {
            reloadMutex.unlock()
        }
    }

    /**
     * 設定で有効化されている機能を起動する
     *
     * @param config 読み込み済みの設定
     */
    private fun startFeatures(config: MoripaUtilsConfig) {
        // 機能ごとに設定で有効化されている場合だけ起動する
        if (config.observability.enabled) {
            startObservability(config.observability)
        } else {
            logger.info("Observability is disabled in config.conf")
        }
        // ticket と playtime は同じ共有データベースを使うため、どちらかが有効なら 1 回だけ読み込む
        if (config.ticket.enabled || config.playtime.enabled) {
            MoripaUtilsKoinContext.loadModules(listOf(DatabaseModule.create(dataFolder.toPath(), config.database)))
        }
        if (config.ticket.enabled) {
            startTicket()
        } else {
            logger.info("Ticket is disabled in config.conf")
        }
        if (config.playtime.enabled) {
            startPlaytime()
        } else {
            logger.info("Playtime is disabled in config.conf")
        }
        startMineAuth(ticket = config.ticket.enabled, playtime = config.playtime.enabled)
        if (config.storage.isConfigured) {
            startStorage(config.storage)
        } else {
            logger.info("Storage is not configured in config.conf; schematic upload is disabled")
        }
        if (config.worldTree.enabled) {
            // コマンドが再読み込み後も使えるよう、サービスは再読み込みのたびに読み込み直す
            MoripaUtilsKoinContext.loadModules(listOf(PaperWorldTreeModule.create()))
        } else {
            logger.info("World tree is disabled in config.conf")
        }
        if (config.moristagram.enabled) {
            startMoristagram(config.server)
        } else {
            logger.info("Moristagram is disabled in config.conf")
        }
    }

    /**
     * 世界樹を現在の月の季節にする処理を、最初のティックに予約する
     *
     * onEnable の時点ではワールドが読み込まれていない場合があるため、スケジューラーで最初のティックまで遅らせる。
     * 置き換えはブロックを書き換えるためメインスレッドで行う。
     */
    private fun scheduleWorldTreeStartup() {
        server.scheduler.runTask(this, Runnable { runWorldTreeStartup() })
    }

    /**
     * 世界樹を現在の月の季節にする (失敗してもプラグインは止めない)
     *
     * 結果のログはサービスが出力するため、ここでは想定外の例外だけを記録する。
     */
    @Suppress("TooGenericExceptionCaught")
    private fun runWorldTreeStartup() {
        // 予約から実行までの間に再読み込みで無効になった場合はサービスが存在しない
        val service = MoripaUtilsKoinContext.getOrNull()?.getOrNull<WorldTreeService>() ?: return
        try {
            service.applyCurrentSeason()
        } catch (e: LinkageError) {
            logger.warning("World tree: WorldEdit integration failed at startup: $e")
        } catch (e: Exception) {
            logger.log(Level.WARNING, "World tree: failed to apply the season at startup", e)
        }
    }

    /**
     * 起動中の機能をすべて停止する (Koin コンテナ自体は閉じない)
     *
     * 起動していない機能や、有効化に失敗して Koin が存在しない場合は何もしない。
     */
    private fun stopFeatures() {
        // 有効化に失敗して Koin やモジュールが存在しない場合もあるため、定義があるときだけ停止処理を行う
        val koin = MoripaUtilsKoinContext.getOrNull()
        koin?.getOrNull<MetricsSampler>()?.stop()
        // 古いレジストリへ書き込み続けないよう、エクスポーターより先にイベントの購読をやめる
        registeredListeners.forEach { listener -> HandlerList.unregisterAll(listener) }
        registeredListeners.clear()
        // 登録していないチャンネルを解除しても何も起きない
        server.messenger.unregisterIncomingPluginChannel(this, MoristagramProtocol.REQUEST_CHANNEL)
        server.messenger.unregisterOutgoingPluginChannel(this, MoristagramProtocol.RESPONSE_CHANNEL)
        koin?.getOrNull<MetricsExporter>()?.stop()
        // 古いコンテナを参照する API ハンドラーが残らないよう、MineAuth の登録を解除する
        closeMineAuthRegistration()
        // ticket 機能が無効な場合はサービスもデータベースも定義されていない
        // 公開 API や記録の処理を先に止め、閉じたデータベースへアクセスし続けないようにする
        koin?.getOrNull<TicketApiScope>()?.close()
        koin?.getOrNull<PlaytimeScope>()?.close()
        koin?.getOrNull<TicketService>()?.close()
        koin?.getOrNull<MoripaUtilsDatabase>()?.close()
        // ストレージが設定されていない場合は定義されていない
        koin?.getOrNull<ObjectStorage>()?.close()
    }

    /**
     * データフォルダの config.conf を読み込む (存在しなければ既定値を書き出す)
     *
     * @return 読み込んだ設定
     * @throws IllegalStateException config.conf の内容が不正な場合 (プラグインの有効化を失敗させる)
     */
    private fun loadConfig(): MoripaUtilsConfig {
        val loader = createConfigLoader()
        return try {
            loader.load()
        } catch (e: IllegalStateException) {
            // 壊れた設定で黙って既定値を使うより、起動を止めて気付いてもらう
            logger.severe("Failed to load ${MoripaUtilsConfigLoader.CONFIG_FILE_NAME}: ${e.message}")
            throw e
        }
    }

    /**
     * データフォルダの config.conf を扱うローダーを生成する
     *
     * @return Paper 向けの既定値を持つローダー
     */
    private fun createConfigLoader(): MoripaUtilsConfigLoader = MoripaUtilsConfigLoader(dataFolder.toPath(), MoripaUtilsConfig())

    /**
     * このプラグイン専用の Koin コンテナを起動する
     *
     * 他プラグインと GlobalContext を共有しないよう、[MoripaUtilsKoinContext] に独立したコンテナを作る。
     *
     * @param config 読み込み済みの設定
     */
    private fun setupKoin(config: MoripaUtilsConfig) {
        MoripaUtilsKoinContext.start(
            listOf(
                CommonModule.create(config),
                PaperModule.create(this),
            ),
        )
    }

    /**
     * ticket 機能 (/ticket によるお問い合わせ) を起動する
     *
     * /ticket コマンド自体はブートストラップ段階で登録済み ([MoripaUtilsBootstrap])。ここではコマンドが使う
     * サービスなどを Koin に読み込む (共有データベースは [startFeatures] が先に読み込む)。
     * チケットは共有データベースの tickets テーブルに保存し、接続は最初のチケット操作時に I/O スレッドで行う。
     */
    private fun startTicket() {
        MoripaUtilsKoinContext.loadModules(
            listOf(
                TicketModule.create(logger),
                PaperTicketModule.create(),
            ),
        )
        // 運営の参加時に未対応のチケットの件数を知らせる (再読み込み時に解除できるよう覚えておく)
        val joinListener = TicketJoinListener()
        server.pluginManager.registerEvents(joinListener, this)
        registeredListeners.add(joinListener)
    }

    /**
     * playtime 機能 (プレイヤーごとのプレイ時間の記録) を起動する
     *
     * 参加時と 5 分の窓の境界ごとに、オンラインのプレイヤーを共有データベースの playtime_blocks テーブルへ記録する。
     * 境界ごとの記録は実時間のタイマーで行い、オンラインのプレイヤーの一覧だけをメインスレッドで読み取る。
     */
    private fun startPlaytime() {
        MoripaUtilsKoinContext.loadModules(listOf(PlaytimeModule.create(logger)))
        // 参加した窓を記録する (再読み込み時に解除できるよう覚えておく)
        val listener = PlaytimeListener()
        server.pluginManager.registerEvents(listener, this)
        registeredListeners.add(listener)
        get<PlaytimeRecorder>().start {
            withContext(minecraftDispatcher) { server.onlinePlayers.map { it.uniqueId } }
        }
        logger.info("Playtime is recorded as server '${get<MoripaUtilsConfig>().server}'")
    }

    /**
     * moristagram 機能 (撮影トークンの発行) を起動する
     *
     * 署名鍵を用意できない場合は、ほかの機能に影響しないよう、この機能だけを無効のままにする
     * (チャンネルを登録しなければ、mod 側でも無効になる)。
     *
     * @param serverName 撮影トークンに入れるサーバー名 (ログ出力用)
     */
    private fun startMoristagram(serverName: String) {
        val signingKey = try {
            MoristagramKeyStore(dataFolder.toPath().resolve(GENERATED_DIRECTORY_NAME)).loadOrCreate()
        } catch (e: IOException) {
            logger.severe("Moristagram is disabled because its signing key is not usable: $e")
            return
        }
        MoripaUtilsKoinContext.loadModules(listOf(MoristagramModule.create(signingKey, logger)))
        server.messenger.registerOutgoingPluginChannel(this, MoristagramProtocol.RESPONSE_CHANNEL)
        server.messenger.registerIncomingPluginChannel(this, MoristagramProtocol.REQUEST_CHANNEL, MoristagramRequestListener())
        // server の変え忘れや、サーバーごとの鍵の違いに気付けるようにする
        logger.info("Moristagram signs tokens as server '$serverName' with key '${signingKey.keyId}'")
        // moripath は決まったサーバー名しか受け付けず、それ以外のトークンはすべて 401 になる
        if (serverName !in MoristagramProtocol.ACCEPTED_SERVERS) {
            logger.warning(
                "MoriPath rejects Moristagram tokens from server '$serverName'. " +
                    "Set 'server' to one of ${MoristagramProtocol.ACCEPTED_SERVERS}",
            )
        }
    }

    /**
     * 有効な機能の HTTP API を MineAuth に登録する
     *
     * @param ticket ticket 機能が有効かどうか
     * @param playtime playtime 機能が有効かどうか
     */
    private fun startMineAuth(ticket: Boolean, playtime: Boolean) {
        // HTTP API を持つ機能がどれも無効なら何もしない
        if (!ticket && !playtime) return
        // MineAuth は任意依存。API クラスに触れる前に Bukkit の API だけで存在を確認する
        if (server.pluginManager.getPlugin(MINEAUTH_PLUGIN_NAME) != null) {
            mineAuthRegistration = registerMineAuthSafely(ticket, playtime)
        } else {
            logger.info("MineAuth is not installed; HTTP endpoints are disabled")
        }
    }

    /**
     * 共有オブジェクトストレージと、それを使う schematic のアップロードを読み込む
     *
     * S3 クライアントは最初のアップロード時に生成するため、ここでは接続しない。
     * AWS SDK は MoripaUtilsLoader が実行時に解決したものを使う。
     *
     * @param storageConfig ストレージの設定 (bucket と認証情報が設定済みであること)
     */
    private fun startStorage(storageConfig: StorageConfig) {
        MoripaUtilsKoinContext.loadModules(
            listOf(
                StorageModule.create(storageConfig),
                SchematicModule.create(),
            ),
        )
        logger.info("Storage is configured (bucket: ${storageConfig.bucket}); schematic upload is enabled")
    }

    /**
     * MineAuth 連携を登録する (失敗してもプラグイン全体は止めない)
     *
     * 導入済みの MineAuth が compileOnly の mineauth-api と互換でない場合、クラス解決時に
     * LinkageError (NoClassDefFoundError / NoSuchMethodError など) が発生する。
     * これが onEnableAsync の外へ漏れると、起動済みの observability ごとプラグインが無効化されるため、ここで握りつぶす。
     *
     * @param ticket ticket 機能のエンドポイントを登録するかどうか
     * @param playtime playtime 機能のエンドポイントを登録するかどうか
     * @return 登録の解除に使うハンドル。登録できなかった場合は null
     */
    @Suppress("TooGenericExceptionCaught")
    private fun registerMineAuthSafely(ticket: Boolean, playtime: Boolean): AutoCloseable? {
        return try {
            MineAuthIntegration().register(ticket, playtime)
        } catch (e: CancellationException) {
            // コルーチンのキャンセルは握りつぶさず伝播させる
            throw e
        } catch (e: LinkageError) {
            // API の互換性が無い MineAuth が導入されている
            logger.warning("MineAuth integration failed (incompatible MineAuth API?); HTTP endpoints are disabled: $e")
            null
        } catch (e: Exception) {
            // その他の予期しない失敗も HTTP API だけを諦める
            logger.warning("MineAuth integration failed; HTTP endpoints are disabled: $e")
            null
        }
    }

    /**
     * MineAuth に登録した HTTP API を解除する
     *
     * 登録していない場合は何もしない。解除に失敗しても他の機能の停止は続けたいため、例外はログに残すだけにする。
     */
    @Suppress("TooGenericExceptionCaught")
    private fun closeMineAuthRegistration() {
        val registration = mineAuthRegistration ?: return
        mineAuthRegistration = null
        try {
            registration.close()
        } catch (e: Exception) {
            logger.warning("Failed to unregister HTTP endpoints from MineAuth: $e")
        }
    }

    /**
     * observability 機能 (Prometheus メトリクスの公開) を起動する
     *
     * @param config observability 機能の設定
     */
    private fun startObservability(config: ObservabilityConfig) {
        val collectors = createCollectors(config)
        // Bukkit のイベントを購読するコレクターはリスナーとして登録する
        collectors.filterIsInstance<Listener>().forEach { listener ->
            server.pluginManager.registerEvents(listener, this)
            // 再読み込み時に解除できるよう覚えておく
            registeredListeners.add(listener)
        }

        startExporter(config, collectors)
        // メインスレッドでしか読めない値は定期的にサンプリングする
        get<MetricsSampler>().start(collectors.filterIsInstance<SampledMetricsCollector>())
    }

    /**
     * 登録するコレクターの一覧を組み立てる
     *
     * @param config observability 機能の設定 (JVM メトリクスの有効 / 無効に使う)
     * @return 登録順に並んだコレクターの一覧
     */
    private fun createCollectors(config: ObservabilityConfig): List<MetricsCollector> = buildList {
        // JVM メトリクスは設定で無効化できる
        if (config.metrics.jvm) {
            add(JvmMetricsCollector())
        }
        add(ServerInfoCollector())
        add(PlayerMetricsCollector())
        add(TickMetricsCollector())
        add(TickDurationListener())
        add(WorldMetricsCollector())
        add(PlayerEventListener())
        add(ChunkEventListener())
    }

    /**
     * コレクターを登録して HTTP サーバーと OTLP の送信 (設定で有効な場合) を起動する
     *
     * ポートのバインドに失敗しても、他のプラグインに影響しないようプラグイン自体は無効化しない。
     *
     * @param config observability 機能の設定 (ログ出力用)
     * @param collectors 登録するコレクターの一覧
     */
    private fun startExporter(config: ObservabilityConfig, collectors: List<MetricsCollector>) {
        val httpConfig = config.http
        try {
            get<MetricsExporter>().start(collectors)
        } catch (e: IOException) {
            logger.severe(
                "Failed to bind metrics HTTP server on ${httpConfig.host}:${httpConfig.port} - is the port in use? (${e.message})",
            )
            return
        } finally {
            // OTLP の送信は HTTP サーバーのバインドに失敗しても動いているので、どちらの場合も知らせる
            if (get<OtlpMetricsPusher>().isRunning) {
                logger.info("Metrics are pushed via OTLP to ${config.otlp.endpoint} every ${config.otlp.intervalSeconds}s")
            }
        }
        // ポートに 0 を指定した場合は自動選択された実際のポートを表示する
        val port = get<MetricsHttpServer>().port ?: httpConfig.port
        logger.info("Metrics are available at http://${httpConfig.host}:$port${httpConfig.path}")
    }

    companion object {
        /** 連携する MineAuth のプラグイン名 */
        private const val MINEAUTH_PLUGIN_NAME = "MineAuth"

        /** プラグインが作るファイル (署名鍵など) を置く、データフォルダの中のフォルダ名 */
        private const val GENERATED_DIRECTORY_NAME = "generated"
    }
}
