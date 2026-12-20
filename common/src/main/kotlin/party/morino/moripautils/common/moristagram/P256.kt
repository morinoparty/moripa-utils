/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.spec.ECFieldFp
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint

/**
 * 楕円曲線 P-256 (secp256r1) の定義と、秘密鍵から公開鍵を求める計算
 *
 * JDK が書き出す PKCS#8 の秘密鍵には公開鍵が含まれず、秘密鍵から公開鍵を求める公開 API も JDK に無いため、自前で計算する。
 */
internal object P256 {
    /** P-256 のパラメーター */
    val PARAMETERS: ECParameterSpec = AlgorithmParameters.getInstance("EC").run {
        init(ECGenParameterSpec("secp256r1"))
        getParameterSpec(ECParameterSpec::class.java)
    }

    /** 曲線が定義されている素体の位数 */
    private val prime: BigInteger = (PARAMETERS.curve.field as ECFieldFp).p

    /**
     * 鍵のパラメーターが P-256 かどうかを判定する (ECParameterSpec は equals を実装していないため、値ごとに比べる)
     *
     * @param parameters 調べる鍵のパラメーター
     * @return P-256 の場合は true
     */
    fun matches(parameters: ECParameterSpec): Boolean =
        parameters.curve == PARAMETERS.curve &&
            parameters.generator == PARAMETERS.generator &&
            parameters.order == PARAMETERS.order &&
            parameters.cofactor == PARAMETERS.cofactor

    /**
     * 秘密鍵の値から公開鍵の点を求める (生成元を [scalar] 倍する)
     *
     * 処理時間は秘密鍵の値によって変わるが、起動時に 1 回計算するだけで外部から計測できないため問題にならない。
     *
     * @param scalar 秘密鍵の値 (1 以上、位数未満)
     * @return 公開鍵の点
     * @throws IllegalArgumentException 秘密鍵の値が範囲外の場合
     */
    fun publicPointOf(scalar: BigInteger): ECPoint {
        require(scalar.signum() > 0 && scalar < PARAMETERS.order) { "The private key value is out of range" }
        // 上の桁から順に、2 倍しながら、ビットが立っている桁で生成元を足す
        return (scalar.bitLength() - 1 downTo 0).fold(ECPoint.POINT_INFINITY) { point, bit ->
            val doubled = add(point, point)
            if (scalar.testBit(bit)) add(doubled, PARAMETERS.generator) else doubled
        }
    }

    /**
     * 曲線上の 2 点を足す
     *
     * [publicPointOf] の範囲内では、足して無限遠点になる組み合わせは現れないため扱わない。
     */
    private fun add(left: ECPoint, right: ECPoint): ECPoint {
        if (left == ECPoint.POINT_INFINITY) return right
        if (right == ECPoint.POINT_INFINITY) return left
        // 同じ点なら接線、違う点なら 2 点を通る直線の傾き
        val slope = if (left == right) {
            val numerator = left.affineX.pow(2) * 3.toBigInteger() + PARAMETERS.curve.a
            numerator * (left.affineY * 2.toBigInteger()).modInverse(prime)
        } else {
            (right.affineY - left.affineY) * (right.affineX - left.affineX).modInverse(prime)
        }
        val x = (slope.pow(2) - left.affineX - right.affineX).mod(prime)
        val y = (slope * (left.affineX - x) - left.affineY).mod(prime)
        return ECPoint(x, y)
    }
}
