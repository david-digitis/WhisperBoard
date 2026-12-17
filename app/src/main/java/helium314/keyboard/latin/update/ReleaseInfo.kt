// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.update

/** One published GitHub release of WhisperBoard, reduced to what the updater needs. */
data class ReleaseInfo(
    /** Git tag, e.g. "v3.9". */
    val tag: String,
    /** Tag without its "v" prefix, e.g. "3.9". Compared with BuildConfig.VERSION_NAME. */
    val version: String,
    /** Release notes (GitHub markdown, shown as plain text). */
    val notes: String,
    /** Release page, opened in the browser for full notes. */
    val pageUrl: String,
    val apkName: String,
    val apkUrl: String,
    val apkSize: Long,
    /** Download URL of the "<apkName>.sha256" asset. Without it the updater refuses to install. */
    val checksumUrl: String?,
)

/** Compares dotted version strings such as "3.8", "v3.9.1", "3.10-beta". */
object ReleaseVersion {

    fun parse(version: String): List<Int> =
        version.trim()
            .removePrefix("v").removePrefix("V")
            .split('.', '-', '_', ' ')
            .takeWhile { it.isNotEmpty() && it.all(Char::isDigit) }
            .map { it.toInt() }

    /** True when [remote] is strictly newer than [local]. Unparseable remote is never newer. */
    fun isNewer(remote: String, local: String): Boolean {
        val r = parse(remote)
        val l = parse(local)
        if (r.isEmpty()) return false
        for (i in 0 until maxOf(r.size, l.size)) {
            val a = r.getOrElse(i) { 0 }
            val b = l.getOrElse(i) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}

class UpdateException(message: String) : Exception(message)
