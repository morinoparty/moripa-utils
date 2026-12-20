/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.model.moristagram

/**
 * 撮影トークンを発行しなかった理由
 *
 * @property code 応答に入れる結果の番号 (0 は成功を表すため使わない)
 */
enum class MoristagramTokenFailure(
    val code: Int,
) {
    /** 要求が多すぎる */
    RATE_LIMITED(1),

    /** 権限が無い */
    NO_PERMISSION(2),

    /** プロトコルのバージョンが合わない */
    UNSUPPORTED_VERSION(3),

    /** サーバー内部のエラー */
    INTERNAL_ERROR(4),
}
