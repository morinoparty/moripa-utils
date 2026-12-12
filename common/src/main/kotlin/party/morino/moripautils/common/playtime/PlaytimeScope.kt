/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.playtime

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * playtime 機能の記録と公開 API の処理を実行するコルーチンスコープ
 *
 * データベースへのアクセスが中心のため I/O スレッドで実行し、1 件の失敗が他の処理を巻き込まないよう SupervisorJob を使う。
 * データベースより先に閉じて、閉じた接続へ書き込み続けないようにする。
 */
class PlaytimeScope : AutoCloseable {
    /** 処理を実行するスコープ */
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * 実行中の処理を取り消す (プラグインの無効化時や再読み込み時に呼ぶ)
     */
    override fun close() {
        scope.cancel()
    }
}
