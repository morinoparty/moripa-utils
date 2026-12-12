/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime.database

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.koin.core.component.inject
import party.morino.moripautils.common.database.MoripaUtilsDatabase
import party.morino.moripautils.common.di.MoripaUtilsKoinComponent

/**
 * playtime 機能のテーブル (playtime_blocks) を 1 回だけ作成する
 *
 * TicketDatabaseSchema と同じく、本来の処理とは別のトランザクションで作成し、コミットに成功してからフラグを立てる。
 */
class PlaytimeDatabaseSchema : MoripaUtilsKoinComponent {
    private val database: MoripaUtilsDatabase by inject()

    /** テーブルを作成済みかどうか (複数スレッドから読まれるため volatile にする) */
    @Volatile
    private var ready = false

    /** 初回の操作が並行しても、テーブル作成を 1 回だけ行うためのロック */
    private val mutex = Mutex()

    /**
     * テーブルが無ければ作成する
     */
    suspend fun ensureCreated() {
        // 作成済みならロックを取らずに抜ける
        if (ready) return
        mutex.withLock {
            // ロック待ちの間に他のコルーチンが作成を終えている場合がある
            if (!ready) {
                database.query { SchemaUtils.create(PlaytimeBlocksTable) }
                ready = true
            }
        }
    }
}
