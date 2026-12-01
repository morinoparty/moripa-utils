/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.model.config

import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

class OtlpConfigTest {

    @Test
    @DisplayName("Rejects an enabled config without an http(s) endpoint")
    fun rejectsEnabledWithoutEndpoint() {
        assertThrows(IllegalArgumentException::class.java) { OtlpConfig(enabled = true) }
        assertThrows(IllegalArgumentException::class.java) { OtlpConfig(enabled = true, endpoint = "otel.example.com") }
        // 無効なら endpoint は空でよい (既定の config.conf をそのまま読める)
        OtlpConfig(enabled = false, endpoint = "")
    }

    @Test
    @DisplayName("Rejects an unsupported protocol and non-positive intervals")
    fun rejectsInvalidValues() {
        assertThrows(IllegalArgumentException::class.java) { OtlpConfig(protocol = "http/json") }
        assertThrows(IllegalArgumentException::class.java) { OtlpConfig(intervalSeconds = 0) }
        assertThrows(IllegalArgumentException::class.java) { OtlpConfig(timeoutSeconds = 0) }
    }
}
