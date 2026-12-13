package com.hyperliquid.module

import android.net.Uri
import androidx.core.net.toUri
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray

internal object UpdateChecker {
    private const val repo = "wectazz/HyperLiquid"

    fun releasePage(tag: String): Uri =
        "https://github.com/$repo/releases/tag".toUri().buildUpon().appendPath(tag).build()

    suspend fun fetch(): List<GithubRelease> = withContext(Dispatchers.IO) {
        val releases = mutableListOf<GithubRelease>()
        var page = 1
        do {
            ensureActive()
            val connection = URL("https://api.github.com/repos/$repo/releases?per_page=100&page=$page")
                .openConnection() as HttpsURLConnection
            val more = try {
                connection.connectTimeout = 5000
                connection.readTimeout = 8000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "HyperLiquid-Android")
                check(connection.responseCode == 200)
                val items = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    releases += GithubRelease(item.getString("tag_name"), item.getBoolean("prerelease"), item.getBoolean("draft"))
                }
                connection.getHeaderField("Link")?.contains("rel=\"next\"") == true
            } finally {
                connection.disconnect()
            }
            page++
        } while (more)
        releases
    }
}
