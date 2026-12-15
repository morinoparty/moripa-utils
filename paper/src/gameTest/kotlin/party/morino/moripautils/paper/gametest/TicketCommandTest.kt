/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.paper.gametest

import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import party.morino.fukurou.player.KeySym
import party.morino.fukurou.pause
import kotlin.time.Duration.Companion.seconds

/**
 * `/ticket` のコマンドを、実際のクライアントから送って確かめる
 *
 * メソッド名がそのまま fukurou のテスト id になる。
 */
@Tag("ticket")
@ExtendWith(MoripaUtilsServer::class)
class TicketCommandTest {
    /**
     * `/ticket help` が案内を表示することを確かめる
     */
    @Test
    @Tag("help")
    @DisplayName("/ticket help shows a short guide and the docs link")
    suspend fun `ticket-help`(env: MoripaUtilsServer) {
        val alice = env.alice
        val aliceMark = alice.mark()
        val serverMark = env.server.mark()

        alice.sendCommand("ticket help")

        // 案内の 1 行目がチャットに届いたことを確かめる
        alice.awaitChat(Regex("\\[Ticket\\] 運営へのお問い合わせ機能です"), timeout = 10.seconds, after = aliceMark)
        env.server.assertNoLog(MoripaUtilsServer.COMMAND_ERRORS, after = serverMark)
        alice.assertNoChat(Regex("Unknown or incomplete command|permission"), after = aliceMark)
        // チャット欄を開いて、時間が経っても案内の全行とリンクが見える状態でスクリーンショットを撮る
        alice.pressKey(KeySym.T)
        pause(1.seconds)
        alice.screenshot("ticket-help")
        alice.pressKey(KeySym.ESCAPE)
    }

    /**
     * `/ticket` がチケットの Dialog を開くことを確かめる
     */
    @Test
    @Tag("dialog")
    @DisplayName("/ticket opens the ticket dialog")
    suspend fun `ticket-dialog-opens`(env: MoripaUtilsServer) {
        val alice = env.alice
        val aliceMark = alice.mark()
        val serverMark = env.server.mark()

        alice.sendCommand("ticket")
        pause(3.seconds)

        // コマンドの実行中や Dialog の組み立てで例外が出ていない
        env.server.assertNoLog(MoripaUtilsServer.COMMAND_ERRORS, after = serverMark)
        // コマンドが未登録 / プラグインの有効化に失敗 / 権限が無い、のいずれでもない
        alice.assertNoChat(
            Regex("Unknown or incomplete command|現在お問い合わせを受け付けていません|permission"),
            after = aliceMark,
        )
        // fukurou には Dialog の表示を直接確かめる手段が無いため、スクリーンショットで目視できるようにする
        alice.screenshot("ticket-dialog")
        // Escape では Dialog が閉じきらず次のテストの入力を奪うことがあるため、サーバーから確実に閉じる
        // (fukurou のテスト間のリセットはサーバーが開いた Dialog までは閉じない)
        env.server.command("dialog clear Alice")
    }

    /**
     * 存在しないチケットへの `/ticket view` と `/ticket comment` が、見つからないことを伝えることを確かめる
     *
     * fukurou では Dialog の送信ボタンを押せずチケットを作れないため、空のデータベースで存在しないチケットを指定する
     * (コマンドの登録 / 引数の解析 / tickets・ticket_comments テーブルの作成と検索までを通す)。
     */
    @Test
    @Tag("comment")
    @DisplayName("/ticket view and /ticket comment report a missing ticket")
    suspend fun `ticket-comment-commands`(env: MoripaUtilsServer) {
        val alice = env.alice
        val aliceMark = alice.mark()
        val serverMark = env.server.mark()

        alice.sendCommand("ticket view 1")
        alice.awaitChat(Regex("お問い合わせが見つかりません。"), timeout = 10.seconds, after = aliceMark)

        alice.sendCommand("ticket comment 1")
        pause(3.seconds)
        // /ticket comment の結果メッセージは 1 回目と同じ文言で区別できないため、例外が無いことで確かめる
        env.server.assertNoLog(MoripaUtilsServer.COMMAND_ERRORS, after = serverMark)
        alice.assertNoChat(
            Regex("Unknown or incomplete command|現在お問い合わせを利用できません|permission"),
            after = aliceMark,
        )
        alice.screenshot("ticket-comment-not-found")
    }
}
