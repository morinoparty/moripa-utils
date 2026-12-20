/*
 * Written in 2026 by Nikomaru <nikomaru@nikomaru.dev>
 *
 * To the extent possible under law, the author(s) have dedicated all copyright and related and neighboring rights to this software to the public domain worldwide.This software is distributed without any warranty.
 *
 * You should have received a copy of the CC0 Public Domain Dedication along with this software.
 * If not, see <http://creativecommons.org/publicdomain/zero/1.0/>.
 */

package party.morino.moripautils.common.moristagram

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileAttribute
import java.nio.file.attribute.PosixFilePermissions
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.ECPrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/**
 * 撮影トークンの署名鍵のファイルを管理する
 *
 * 秘密鍵は無いときだけ作り、既にあるファイルは内容が壊れていても書き換えない
 * (ほかのサーバーからコピーした鍵や、moripath に登録済みの鍵を失わないため)。
 *
 * @property directory 鍵のファイルを置くフォルダ
 */
class MoristagramKeyStore(
    private val directory: Path,
) {
    /**
     * 署名鍵を読み込み、公開鍵の JWKS を書き出す (秘密鍵のファイルが無ければ先に作る)
     *
     * @return 読み込んだ署名鍵
     * @throws IOException ファイルを読み書きできない場合、または秘密鍵のファイルが P-256 の鍵でない場合
     */
    fun loadOrCreate(): MoristagramSigningKey {
        val privateKeyFile = directory.resolve(PRIVATE_KEY_FILE_NAME)
        if (Files.notExists(privateKeyFile)) {
            createPrivateKey(privateKeyFile)
        }
        val signingKey = loadPrivateKey(privateKeyFile)
        // 秘密鍵を差し替えたときに古い公開鍵が残らないよう、毎回作り直す
        Files.writeString(directory.resolve(JWKS_FILE_NAME), "${signingKey.jwks}\n")
        return signingKey
    }

    /**
     * 新しい秘密鍵を作って保存する
     *
     * 書きかけのファイルが秘密鍵として残らないよう、一時ファイルに書き終えてから名前を変える。
     * 名前を変えるまでの間に [file] が置かれていた場合は、上書きせずに失敗する。
     *
     * @param file 保存先
     */
    private fun createPrivateKey(file: Path) {
        val privateKey = KeyPairGenerator.getInstance("EC").run {
            initialize(ECGenParameterSpec("secp256r1"))
            generateKeyPair().private
        }
        val body = Base64.getMimeEncoder(PEM_LINE_LENGTH, "\n".toByteArray()).encodeToString(privateKey.encoded)

        Files.createDirectories(directory)
        val temporaryFile = Files.createTempFile(directory, PRIVATE_KEY_FILE_NAME, ".tmp", *ownerOnlyAttributes())
        try {
            Files.writeString(temporaryFile, "$PEM_HEADER\n$body\n$PEM_FOOTER\n")
            Files.move(temporaryFile, file)
        } finally {
            // 成功した場合は名前を変えた後なので何も消えない
            Files.deleteIfExists(temporaryFile)
        }
    }

    /**
     * 所有者だけが読み書きできるファイルを作るための属性を返す
     *
     * @return POSIX の権限。対応していないファイルシステム (Windows など) では空
     */
    private fun ownerOnlyAttributes(): Array<FileAttribute<*>> =
        if ("posix" in directory.fileSystem.supportedFileAttributeViews()) {
            arrayOf(PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        } else {
            emptyArray()
        }

    /**
     * 秘密鍵のファイルを読み込む
     *
     * @param file 秘密鍵のファイル (PKCS#8 の PEM)
     * @return 読み込んだ署名鍵
     */
    private fun loadPrivateKey(file: Path): MoristagramSigningKey {
        val text = Files.readString(file)
        return try {
            val body = requireNotNull(PEM_PATTERN.find(text)) { "No PKCS#8 private key was found" }.groupValues[1]
            val keySpec = PKCS8EncodedKeySpec(Base64.getMimeDecoder().decode(body))
            MoristagramSigningKey(KeyFactory.getInstance("EC").generatePrivate(keySpec) as ECPrivateKey)
        } catch (e: GeneralSecurityException) {
            throw invalidKeyFile(file, e)
        } catch (e: IllegalArgumentException) {
            // PEM や base64 の形式の誤りと、P-256 以外の鍵
            throw invalidKeyFile(file, e)
        }
    }

    /**
     * 秘密鍵のファイルの内容が正しくないことを表す例外を作る (鍵の内容はメッセージに含めない)
     */
    private fun invalidKeyFile(file: Path, cause: Exception): IOException =
        IOException("${file.toAbsolutePath()} is not a P-256 private key in PKCS#8 PEM format", cause)

    companion object {
        /** 秘密鍵のファイルの名前 */
        const val PRIVATE_KEY_FILE_NAME = "moristagram-private.pem"

        /** 公開鍵の JWKS のファイルの名前 */
        const val JWKS_FILE_NAME = "moristagram-jwks.json"

        private const val PEM_HEADER = "-----BEGIN PRIVATE KEY-----"
        private const val PEM_FOOTER = "-----END PRIVATE KEY-----"

        /** PEM の 1 行の文字数 */
        private const val PEM_LINE_LENGTH = 64

        /** PEM から base64 の部分を取り出すパターン */
        private val PEM_PATTERN = Regex("$PEM_HEADER([A-Za-z0-9+/=\\s]+)$PEM_FOOTER")
    }
}
