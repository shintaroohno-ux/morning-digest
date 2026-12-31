package com.morningdigest.app.data

import android.content.Context
import com.morningdigest.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class DigestRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val cacheFile: File
        get() = File(context.filesDir, CACHE_FILE_NAME)

    fun getFeedUrl(): String {
        val saved = prefs.getString(KEY_FEED_URL, null)?.trim()
        return if (!saved.isNullOrEmpty()) saved else BuildConfig.DEFAULT_DIGEST_URL
    }

    fun setFeedUrl(url: String) {
        prefs.edit().putString(KEY_FEED_URL, url.trim()).apply()
    }

    fun getNotifyHour(): Int = prefs.getInt(KEY_NOTIFY_HOUR, DEFAULT_NOTIFY_HOUR)
    fun getNotifyMinute(): Int = prefs.getInt(KEY_NOTIFY_MINUTE, DEFAULT_NOTIFY_MINUTE)

    fun setNotifyTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_NOTIFY_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_NOTIFY_MINUTE, minute.coerceIn(0, 59))
            .apply()
    }

    fun getBookmarkedUrls(): Set<String> {
        return prefs.getStringSet(KEY_BOOKMARKS, emptySet())?.toSet() ?: emptySet()
    }

    fun toggleBookmark(url: String): Set<String> {
        val current = getBookmarkedUrls().toMutableSet()
        if (!current.add(url)) {
            current.remove(url)
        }
        prefs.edit().putStringSet(KEY_BOOKMARKS, current).apply()
        return current
    }

    fun getReadUrls(): Set<String> {
        return prefs.getStringSet(KEY_READ_URLS, emptySet())?.toSet() ?: emptySet()
    }

    fun markAsRead(url: String): Set<String> {
        if (url.isBlank()) return getReadUrls()
        val current = getReadUrls().toMutableSet()
        if (current.add(url)) {
            prefs.edit().putStringSet(KEY_READ_URLS, current).apply()
        }
        return current
    }

    fun toggleRead(url: String): Set<String> {
        if (url.isBlank()) return getReadUrls()
        val current = getReadUrls().toMutableSet()
        if (!current.add(url)) {
            current.remove(url)
        }
        prefs.edit().putStringSet(KEY_READ_URLS, current).apply()
        return current
    }

    suspend fun loadDigest(forceRemote: Boolean = false): DigestLoadResult = withContext(Dispatchers.IO) {
        val feedUrl = getFeedUrl()

        if (feedUrl.isNotBlank()) {
            try {
                val request = Request.Builder()
                    .url(feedUrl)
                    .header("Cache-Control", if (forceRemote) "no-cache" else "max-age=300")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string()
                        if (!body.isNullOrBlank()) {
                            val parsed = json.decodeFromString<DailyDigest>(body)
                            cacheFile.writeText(body)
                            return@withContext DigestLoadResult(
                                digest = parsed,
                                source = DigestSource.REMOTE
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (cacheFile.exists()) {
                    val cached = runCatching {
                        json.decodeFromString<DailyDigest>(cacheFile.readText())
                    }.getOrNull()
                    if (cached != null) {
                        return@withContext DigestLoadResult(
                            digest = cached,
                            source = DigestSource.CACHE,
                            warning = "最新データの取得に失敗したため、保存済みのダイジェストを表示しています。"
                        )
                    }
                }
                return@withContext DigestLoadResult(
                    digest = loadSampleDigest(),
                    source = DigestSource.SAMPLE,
                    warning = "配信URLへの接続に失敗しました（サンプル表示中）: ${e.message}"
                )
            }
        }

        if (cacheFile.exists()) {
            val cached = runCatching {
                json.decodeFromString<DailyDigest>(cacheFile.readText())
            }.getOrNull()
            if (cached != null) {
                return@withContext DigestLoadResult(digest = cached, source = DigestSource.CACHE)
            }
        }

        DigestLoadResult(
            digest = loadSampleDigest(),
            source = DigestSource.SAMPLE,
            warning = if (feedUrl.isBlank()) {
                "サンプルデータを表示中です。右上の設定アイコンから GitHub Pages の JSON URL を登録すると毎朝自動更新されます。"
            } else null
        )
    }

    private fun loadSampleDigest(): DailyDigest {
        val raw = context.assets.open(SAMPLE_ASSET_NAME).bufferedReader().use { it.readText() }
        return json.decodeFromString(raw)
    }

    companion object {
        private const val PREFS_NAME = "morning_digest_prefs"
        private const val KEY_FEED_URL = "feed_url"
        private const val KEY_NOTIFY_HOUR = "notify_hour"
        private const val KEY_NOTIFY_MINUTE = "notify_minute"
        private const val KEY_BOOKMARKS = "bookmarks"
        private const val KEY_READ_URLS = "read_urls"
        private const val CACHE_FILE_NAME = "cached_digest.json"
        private const val SAMPLE_ASSET_NAME = "sample_digest.json"
        const val DEFAULT_NOTIFY_HOUR = 6
        const val DEFAULT_NOTIFY_MINUTE = 0
    }
}

enum class DigestSource {
    REMOTE,
    CACHE,
    SAMPLE
}

data class DigestLoadResult(
    val digest: DailyDigest,
    val source: DigestSource,
    val warning: String? = null
)
