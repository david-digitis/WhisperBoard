// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.update

import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.common.Links
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Only release builds are offered: debug APKs use another package name and signing key. */
private val RELEASE_APK_NAME = Regex("""^WhisperBoard_.+-release\.apk$""")

/**
 * Asks GitHub for the latest published release of WhisperBoard.
 *
 * The source is fixed to [Links.WHISPERBOARD_LATEST_RELEASE_API] on purpose: an updater that
 * installs code must never let anything else choose where that code comes from.
 * Unauthenticated calls are limited to 60 per hour per IP, we make at most one per day.
 */
class UpdateChecker(private val client: OkHttpClient = defaultClient) {

    /** Latest release carrying a release APK, or null if none was published yet. */
    fun fetchLatest(): ReleaseInfo? {
        val request = Request.Builder()
            .url(Links.WHISPERBOARD_LATEST_RELEASE_API)
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw UpdateException("GitHub answered HTTP ${response.code}")
            val body = response.body?.string() ?: throw UpdateException("Empty answer from GitHub")
            return parse(JSONObject(body))
        }
    }

    internal fun parse(release: JSONObject): ReleaseInfo? {
        val assets = release.optJSONArray("assets") ?: return null
        val byName = HashMap<String, JSONObject>()
        for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            byName[asset.optString("name")] = asset
        }
        val apkName = byName.keys.filter { RELEASE_APK_NAME.matches(it) }.minOrNull() ?: return null
        val apk = byName.getValue(apkName)
        val tag = release.getString("tag_name")
        return ReleaseInfo(
            tag = tag,
            version = tag.removePrefix("v"),
            notes = release.optString("body"),
            pageUrl = release.optString("html_url", Links.WHISPERBOARD_RELEASES),
            apkName = apkName,
            apkUrl = apk.getString("browser_download_url"),
            apkSize = apk.optLong("size"),
            checksumUrl = byName["$apkName.sha256"]?.optString("browser_download_url"),
        )
    }

    companion object {
        const val USER_AGENT = "WhisperBoard/${BuildConfig.VERSION_NAME}"

        val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .build()
        }
    }
}
