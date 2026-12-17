// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.update

import android.content.Context
import helium314.keyboard.latin.R
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

private val SHA256_HEX = Regex("[0-9a-fA-F]{64}")
private const val BUFFER_SIZE = 64 * 1024

/**
 * Downloads a release APK into the app cache and verifies it against the SHA-256 published
 * next to it on GitHub. Anything that does not verify is deleted, never handed to the installer.
 */
class UpdateDownloader(
    private val context: Context,
    private val client: OkHttpClient = UpdateChecker.defaultClient,
) {

    fun downloadDir(): File = File(context.cacheDir, "updates").apply { mkdirs() }

    /** Removes every previously downloaded APK (stale after an install or a newer release). */
    fun clear() {
        downloadDir().listFiles()?.forEach { it.delete() }
    }

    /** Throws [UpdateException] with a user-readable message on any failure. */
    fun download(release: ReleaseInfo, onProgress: (Float) -> Unit): File {
        val checksumUrl = release.checksumUrl
            ?: throw UpdateException(context.getString(R.string.update_error_no_checksum))
        val expected = fetchChecksum(checksumUrl)

        clear()
        val target = File(downloadDir(), release.apkName)
        val part = File(downloadDir(), release.apkName + ".part")
        try {
            streamTo(release.apkUrl, part, release.apkSize, onProgress)
            if (release.apkSize > 0 && part.length() != release.apkSize)
                throw UpdateException(context.getString(R.string.update_error_checksum))
            if (!sha256(part).equals(expected, ignoreCase = true))
                throw UpdateException(context.getString(R.string.update_error_checksum))
            if (!part.renameTo(target))
                throw UpdateException("Could not finalize ${release.apkName}")
        } catch (e: Exception) {
            part.delete()
            target.delete()
            throw e
        }
        return target
    }

    private fun fetchChecksum(url: String): String {
        get(url).use { response ->
            if (!response.isSuccessful)
                throw UpdateException("Checksum download failed (HTTP ${response.code})")
            val text = response.body?.string().orEmpty()
            return SHA256_HEX.find(text)?.value
                ?: throw UpdateException("Checksum file is malformed")
        }
    }

    private fun streamTo(url: String, file: File, expectedSize: Long, onProgress: (Float) -> Unit) {
        get(url).use { response ->
            if (!response.isSuccessful)
                throw UpdateException("APK download failed (HTTP ${response.code})")
            val body = response.body ?: throw UpdateException("Empty APK response")
            val total = if (expectedSize > 0) expectedSize else body.contentLength()
            body.byteStream().use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n == -1) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) onProgress((done.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        }
    }

    private fun get(url: String) = client.newCall(
        Request.Builder().url(url).header("User-Agent", UpdateChecker.USER_AGENT).build()
    ).execute()

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val n = input.read(buffer)
                if (n == -1) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
