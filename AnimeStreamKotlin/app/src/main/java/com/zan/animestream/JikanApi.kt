package com.zan.animestream

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Jikan REST API v4 client.
 * All functions return the complete Jikan response so UI layers can choose fields.
 * Jikan is metadata only; it does not provide full episode video files.
 */
object JikanApi {
    private const val BASE_URL = "https://api.jikan.moe/v4"
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private var lastRequestAt = 0L

    private suspend fun get(path: String): JSONObject = withContext(Dispatchers.IO) {
        synchronized(this@JikanApi) {
            val wait = 350L - (System.currentTimeMillis() - lastRequestAt)
            if (wait > 0) Thread.sleep(wait)
            lastRequestAt = System.currentTimeMillis()
        }
        val request = Request.Builder()
            .url("$BASE_URL$path")
            .get()
            .header("Accept", "application/json")
            .header("User-Agent", "Zenime-Android/1.0")
            .build()

        client.newCall(request).execute().use { response ->
            if (response.code == 429) error("Jikan membatasi request (429). Tunggu sebentar lalu coba lagi.")
            if (response.code == 404) error("Data anime tidak ditemukan (404).")
            if (!response.isSuccessful) error("Jikan API error: HTTP ${response.code}")
            JSONObject(response.body?.string() ?: "{}")
        }
    }

    private fun q(value: String) = URLEncoder.encode(value, "UTF-8")

    // GET /anime
    suspend fun anime(
        page: Int = 1,
        limit: Int = 25,
        query: String? = null,
        type: String? = null,
        status: String? = null,
        rating: String? = null,
        sfw: Boolean = true,
        orderBy: String? = null,
        sort: String? = null
    ): JSONObject {
        val params = mutableListOf("page=$page", "limit=$limit", "sfw=$sfw")
        query?.takeIf { it.isNotBlank() }?.let { params += "q=${q(it)}" }
        type?.let { params += "type=${q(it)}" }
        status?.let { params += "status=${q(it)}" }
        rating?.let { params += "rating=${q(it)}" }
        orderBy?.let { params += "order_by=${q(it)}" }
        sort?.let { params += "sort=${q(it)}" }
        return get("/anime?${params.joinToString("&")}")
    }

    // GET /anime/{id}
    suspend fun animeById(id: Int) = get("/anime/$id")

    // GET /anime/{id}/full
    suspend fun animeFull(id: Int) = get("/anime/$id/full")

    // GET /anime/{id}/characters
    suspend fun characters(id: Int) = get("/anime/$id/characters")

    // GET /anime/{id}/staff
    suspend fun staff(id: Int) = get("/anime/$id/staff")

    // GET /anime/{id}/episodes
    suspend fun episodes(id: Int, page: Int = 1) = get("/anime/$id/episodes?page=$page")

    // GET /anime/{id}/episodes/{episode}
    suspend fun episode(id: Int, episode: Int) = get("/anime/$id/episodes/$episode")

    // GET /anime/{id}/news
    suspend fun news(id: Int, page: Int = 1) = get("/anime/$id/news?page=$page")

    // GET /anime/{id}/forum
    suspend fun forum(id: Int, page: Int = 1) = get("/anime/$id/forum?page=$page")

    // GET /anime/{id}/videos
    suspend fun videos(id: Int) = get("/anime/$id/videos")

    // GET /anime/{id}/videos/episodes
    suspend fun videoEpisodes(id: Int, page: Int = 1) = get("/anime/$id/videos/episodes?page=$page")

    // GET /anime/{id}/pictures
    suspend fun pictures(id: Int) = get("/anime/$id/pictures")

    // GET /anime/{id}/statistics
    suspend fun statistics(id: Int) = get("/anime/$id/statistics")

    // GET /anime/{id}/moreinfo
    suspend fun moreInfo(id: Int) = get("/anime/$id/moreinfo")

    // GET /anime/{id}/recommendations
    suspend fun recommendations(id: Int) = get("/anime/$id/recommendations")

    // GET /anime/{id}/userupdates
    suspend fun userUpdates(id: Int, page: Int = 1) = get("/anime/$id/userupdates?page=$page")

    // GET /anime/{id}/reviews
    suspend fun reviews(id: Int, page: Int = 1) = get("/anime/$id/reviews?page=$page")

    // GET /anime/{id}/relations
    suspend fun relations(id: Int) = get("/anime/$id/relations")

    // GET /anime/{id}/themes
    suspend fun themes(id: Int) = get("/anime/$id/themes")

    // GET /anime/{id}/external
    suspend fun external(id: Int) = get("/anime/$id/external")

    // GET /anime/{id}/streaming
    suspend fun streaming(id: Int) = get("/anime/$id/streaming")
}
