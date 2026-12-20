/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import party.morino.moripautils.common.model.moristagram.MoristagramTokenFailure
import party.morino.moripautils.common.model.moristagram.MoristagramTokenRequest
import java.util.UUID

/**
 * [MoristagramProtocol] の byte 列のテスト (mod 側の実装と合わせるため、16 進数の値そのものを比べる)
 */
class MoristagramProtocolTest {
    private val captureId = UUID.fromString("00112233-4455-6677-8899-aabbccddeeff")
    private val captureIdHex = "00112233445566778899aabbccddeeff"

    @Test
    @DisplayName("Decodes a request and ignores malformed ones")
    fun decodesRequest() {
        assertEquals(MoristagramTokenRequest(1, captureId), MoristagramProtocol.decodeRequest("01$captureIdHex".hexToByteArray()))

        // 短すぎる要求と、バージョン 1 なのに余分な byte がある要求は壊れている
        assertNull(MoristagramProtocol.decodeRequest(ByteArray(0)))
        assertNull(MoristagramProtocol.decodeRequest("01$captureIdHex".hexToByteArray().copyOf(16)))
        assertNull(MoristagramProtocol.decodeRequest("01${captureIdHex}00".hexToByteArray()))

        // 知らないバージョンは、後ろに項目が増えていても captureId まで読める
        assertEquals(MoristagramTokenRequest(255, captureId), MoristagramProtocol.decodeRequest("ff${captureIdHex}00".hexToByteArray()))
    }

    @Test
    @DisplayName("Encodes success with ttl, origin and token, and failures without them")
    fun encodesResponses() {
        // 文字列の長さは文字数ではなく UTF-8 の byte 数 ("é" は 2 byte)
        assertEquals(
            "01" + captureIdHex + "00" + "00000384" + "0003" + "61c3a9" + "0002" + "742e",
            MoristagramProtocol.encodeSuccess(captureId, 900, "aé", "t.").toHexString(),
        )
        assertEquals(
            listOf("01", "02", "03", "04").map { "01$captureIdHex$it" },
            MoristagramTokenFailure.entries.map { MoristagramProtocol.encodeFailure(captureId, it).toHexString() },
        )
    }
}
