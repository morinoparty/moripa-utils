/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.mineauth

import org.koin.core.component.inject
import party.morino.mineauth.api.EndpointRegistrationException
import party.morino.mineauth.api.MineAuthApi
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.paper.MoripaUtils
import party.morino.moripautils.paper.playtime.mineauth.PlaytimeApiHandler
import party.morino.moripautils.paper.ticket.mineauth.TicketApiHandler

/**
 * 有効な機能 (ticket / playtime) の HTTP API を MineAuth に登録する連携処理
 *
 * MineAuth は任意依存のため、MineAuth の API クラスに触れるコードはこのクラスと各機能の *ApiHandler に閉じ込める。
 * 呼び出し側は `server.pluginManager.getPlugin("MineAuth") != null` を確認してからこのクラスを使うこと
 * (確認前に MineAuthApi を参照すると、MineAuth が無い環境で NoClassDefFoundError になる)。
 * 同じ名前空間には 1 回しか登録できないため、有効な機能のハンドラーをまとめて 1 回で登録する。
 */
class MineAuthIntegration : MoripaUtilsKoinComponent {
    private val plugin: MoripaUtils by inject()

    /**
     * MineAuth にエンドポイントを登録する
     *
     * プラグインの無効化時は MineAuth が自動で登録を解除するが、再読み込み (/mu reload) では
     * 戻り値を close して解除する (古い Koin コンテナを参照するハンドラーを残さず、同じ名前空間で登録し直すため)。
     * 登録に失敗しても各機能の他の部分は動かしたいため、例外は投げずにログへ残す。
     *
     * @param ticket ticket 機能のエンドポイントを登録するかどうか
     * @param playtime playtime 機能のエンドポイントを登録するかどうか
     * @return 登録の解除に使うハンドル。登録できなかった場合は null
     *   (呼び出し側が MineAuth の型に依存しないよう AutoCloseable として返す)
     */
    fun register(ticket: Boolean, playtime: Boolean): AutoCloseable? {
        // ハンドラーは MineAuth の型を参照するため、MineAuth があると分かってから生成する
        val handlers = buildList<Any> {
            if (ticket) add(TicketApiHandler())
            if (playtime) add(PlaytimeApiHandler())
        }
        if (handlers.isEmpty()) return null
        // MineAuth はロード済みだがサービス登録がまだ、という狭いタイミングでは null になる
        val api = MineAuthApi.get(plugin.server)
        if (api == null) {
            plugin.logger.warning("MineAuth API is not available yet; HTTP endpoints are disabled")
            return null
        }
        return try {
            val registration = api.register(plugin, NAMESPACE, *handlers.toTypedArray())
            plugin.logger.info("HTTP endpoints are mounted at ${registration.basePath}")
            registration
        } catch (e: EndpointRegistrationException) {
            plugin.logger.severe("Failed to register HTTP endpoints to MineAuth: ${e.message}")
            null
        }
    }

    companion object {
        /**
         * MineAuth 上の URL 名前空間 (/api/v1/plugins/moripautils)
         *
         * MineAuth 同梱の PureTickets アドオンが "tickets" を使用しており、同名だと後から登録した側が失敗するため、
         * このプラグイン固有の名前にする。
         */
        const val NAMESPACE: String = "moripautils"
    }
}
