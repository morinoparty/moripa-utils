/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.playtime.mineauth

import org.koin.core.component.inject
import party.morino.mineauth.api.CallerType
import party.morino.mineauth.api.annotations.Authenticated
import party.morino.mineauth.api.annotations.Caller
import party.morino.mineauth.api.annotations.Get
import party.morino.mineauth.api.annotations.Path
import party.morino.mineauth.api.annotations.Query
import party.morino.mineauth.api.auth.Principal
import party.morino.mineauth.api.http.HttpError
import party.morino.mineauth.api.http.HttpStatus
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent
import party.morino.moripautils.common.playtime.PlaytimeService
import party.morino.moripautils.common.playtime.PlaytimeSlots
import party.morino.moripautils.paper.model.playtime.PlaytimeEntryResponse
import party.morino.moripautils.paper.model.playtime.PlaytimeGranularity
import party.morino.moripautils.paper.model.playtime.PlaytimeQuery
import party.morino.moripautils.paper.model.playtime.PlaytimeResponse
import party.morino.moripautils.paper.playtime.PlaytimePermissions
import party.morino.moripautils.paper.playtime.PlaytimeQueryParser
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

/**
 * MineAuth に登録するプレイ時間の HTTP API ハンドラー
 *
 * /api/v1/plugins/moripautils 配下にエンドポイントを提供する。
 * MineAuth の API クラスを参照するため、MineAuth が存在することを確認した後にだけ生成すること。
 * 1 回のリクエストで取得できるのは [PlaytimeQueryParser.MAX_DAYS] 日までで、それより長い期間は 400 にする。
 */
class PlaytimeApiHandler : MoripaUtilsKoinComponent {
    private val service: PlaytimeService by inject()

    /** 今日の日付 (日本時間) を求める時計 */
    private val clock: Clock = Clock.system(PlaytimeSlots.ZONE)

    /**
     * 認証したプレイヤー自身のプレイ時間を取得する
     * GET /me/playtime?from={yyyy-MM-dd}&to={yyyy-MM-dd}&server={server}&granularity={block|day}
     *
     * 本人のプレイ時間しか返さないため、権限は不要 (ユーザートークンのみ)。
     *
     * @param principal 認証したプレイヤー
     * @param from 最初の日 (日本時間、含む。省略時は to の 364 日前)
     * @param to 最後の日 (日本時間、含む。省略時は今日)
     * @param server 絞り込むサーバー (省略時はすべてのサーバーを合わせる)
     * @param granularity 単位 (block / day。省略時は block)
     * @return プレイ時間
     * @throws HttpError クエリが不正な場合や期間が長すぎる場合 (400)
     */
    @Get("/me/playtime")
    @Authenticated(callers = [CallerType.USER])
    suspend fun getMyPlaytime(
        @Caller principal: Principal.User,
        @Query("from") from: String?,
        @Query("to") to: String?,
        @Query("server") server: String?,
        @Query("granularity") granularity: String?,
    ): PlaytimeResponse = respond(principal.uuid, parseQuery(from, to, server, granularity))

    /**
     * 任意のプレイヤーのプレイ時間を取得する (スタッフ向け)
     * GET /players/{uuid}/playtime?from={yyyy-MM-dd}&to={yyyy-MM-dd}&server={server}&granularity={block|day}
     *
     * ユーザートークンは moripautils.playtime.staff 権限が必要。サービストークンは権限チェックの対象外。
     *
     * @param uuid プレイヤーの UUID
     * @param from 最初の日 (日本時間、含む。省略時は to の 364 日前)
     * @param to 最後の日 (日本時間、含む。省略時は今日)
     * @param server 絞り込むサーバー (省略時はすべてのサーバーを合わせる)
     * @param granularity 単位 (block / day。省略時は block)
     * @return プレイ時間
     * @throws HttpError UUID やクエリが不正な場合、期間が長すぎる場合 (400)
     */
    @Get("/players/{uuid}/playtime")
    @Authenticated(permission = PlaytimePermissions.STAFF, callers = [CallerType.USER, CallerType.SERVICE])
    suspend fun getPlayerPlaytime(
        @Path("uuid") uuid: String,
        @Query("from") from: String?,
        @Query("to") to: String?,
        @Query("server") server: String?,
        @Query("granularity") granularity: String?,
    ): PlaytimeResponse {
        val playerUuid = try {
            UUID.fromString(uuid)
        } catch (e: IllegalArgumentException) {
            throw HttpError(HttpStatus.BAD_REQUEST, "Invalid player UUID: $uuid", code = "invalid_uuid")
        }
        return respond(playerUuid, parseQuery(from, to, server, granularity))
    }

    /**
     * クエリを検証し、不正な場合は 400 にする
     *
     * @return 検証済みの取得条件
     * @throws HttpError クエリが不正な場合 (400)
     */
    private fun parseQuery(from: String?, to: String?, server: String?, granularity: String?): PlaytimeQuery = try {
        PlaytimeQueryParser.parse(from, to, server, granularity, LocalDate.now(clock))
    } catch (e: IllegalArgumentException) {
        throw HttpError(HttpStatus.BAD_REQUEST, e.message ?: "Invalid query", code = "invalid_playtime_query")
    }

    /**
     * 取得条件に従ってプレイ時間を集計し、レスポンスにする
     *
     * @param playerUuid プレイヤーの UUID
     * @param query 検証済みの取得条件
     * @return プレイ時間のレスポンス
     */
    private suspend fun respond(playerUuid: UUID, query: PlaytimeQuery): PlaytimeResponse {
        val entries = when (query.granularity) {
            PlaytimeGranularity.BLOCK -> service
                .blocks(playerUuid, PlaytimeSlots.startOfDay(query.from), PlaytimeSlots.startOfDay(query.to.plusDays(1)), query.serverId)
                .map { PlaytimeEntryResponse(start = it.blockStart.toString(), minutes = it.minutes) }
            PlaytimeGranularity.DAY -> service
                .daily(playerUuid, query.from, query.to, query.serverId)
                .map { PlaytimeEntryResponse(start = it.date.toString(), minutes = it.minutes) }
        }
        return PlaytimeResponse(
            playerUuid = playerUuid.toString(),
            server = query.serverId,
            from = query.from.toString(),
            to = query.to.toString(),
            granularity = query.granularity.id,
            totalMinutes = entries.sumOf { it.minutes },
            entries = entries,
        )
    }
}
