package com.lumen.tv.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** Client de l'API Xtream Codes (player_api.php). */
class XtreamApi(private val acc: Account) {

    companion object {
        val client: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun normalize(server: String): String {
            var s = server.trim().trimEnd('/')
            if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
            return s
        }
    }

    val base: String = normalize(acc.server)

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun get(action: String?, extra: String = ""): String {
        val url = buildString {
            append(base).append("/player_api.php?username=").append(enc(acc.user))
            append("&password=").append(enc(acc.pass))
            if (action != null) append("&action=").append(action)
            append(extra)
        }
        val req = Request.Builder().url(url).header("User-Agent", "LumenTV/1.0").build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Le serveur a répondu avec l’erreur ${r.code}")
            return r.body?.string() ?: throw IOException("Réponse vide du serveur")
        }
    }

    private fun arr(txt: String): JSONArray = try {
        JSONArray(txt)
    } catch (e: Exception) {
        JSONArray()
    }

    private fun JSONObject.str(k: String): String? {
        val v = optString(k, "")
        return if (v.isBlank() || v == "null") null else v
    }

    private fun JSONArray.objects(): List<JSONObject> {
        val out = ArrayList<JSONObject>(length())
        for (i in 0 until length()) optJSONObject(i)?.let { out.add(it) }
        return out
    }

    suspend fun login(): JSONObject = withContext(Dispatchers.IO) {
        val txt = get(null)
        val o = try {
            JSONObject(txt)
        } catch (e: Exception) {
            throw IOException("Ce serveur ne répond pas comme un serveur Xtream Codes")
        }
        val ui = o.optJSONObject("user_info") ?: throw IOException("Identifiant ou mot de passe incorrect")
        if (ui.optString("auth") != "1") throw IOException("Identifiant ou mot de passe incorrect")
        if (ui.optString("status").equals("Expired", ignoreCase = true)) throw IOException("Ton abonnement a expiré")
        ui
    }

    private fun categories(action: String): List<Category> =
        arr(get(action)).objects().map { Category(it.optString("category_id"), it.optString("category_name").trim()) }

    private fun channels(): List<Channel> = arr(get("get_live_streams")).objects().map {
        Channel(
            id = it.optInt("stream_id"),
            num = it.optInt("num", 0),
            name = it.optString("name").trim(),
            logo = it.str("stream_icon"),
            categoryId = it.optString("category_id"),
            epgId = it.str("epg_channel_id"),
            archive = it.optString("tv_archive") == "1",
        )
    }

    private fun movies(): List<Movie> = arr(get("get_vod_streams")).objects().map {
        Movie(
            id = it.optInt("stream_id"),
            name = it.optString("name").trim(),
            poster = it.str("stream_icon"),
            categoryId = it.optString("category_id"),
            rating = it.str("rating"),
            added = it.optString("added").toLongOrNull() ?: 0L,
            ext = it.str("container_extension") ?: "mp4",
        )
    }

    private fun series(): List<Series> = arr(get("get_series")).objects().map {
        Series(
            id = it.optInt("series_id"),
            name = it.optString("name").trim(),
            cover = it.str("cover"),
            categoryId = it.optString("category_id"),
            rating = it.str("rating"),
            plot = it.str("plot"),
            genre = it.str("genre"),
            year = (it.str("releaseDate") ?: it.str("release_date") ?: it.str("year"))?.take(4),
            lastModified = it.optString("last_modified").toLongOrNull() ?: 0L,
        )
    }

    suspend fun catalog(): Catalog = withContext(Dispatchers.IO) {
        coroutineScope {
            val lc = async { categories("get_live_categories") }
            val ch = async { channels() }
            val vc = async { categories("get_vod_categories") }
            val mv = async { movies() }
            val sc = async { categories("get_series_categories") }
            val se = async { series() }
            Catalog(lc.await(), ch.await(), vc.await(), mv.await(), sc.await(), se.await(), System.currentTimeMillis())
        }
    }

    private fun backdrop(i: JSONObject): String? = when (val b = i.opt("backdrop_path")) {
        is JSONArray -> if (b.length() > 0) b.optString(0).takeIf { it.isNotBlank() } else null
        is String -> b.takeIf { it.isNotBlank() }
        else -> null
    }

    suspend fun vodInfo(id: Int): MovieInfo = withContext(Dispatchers.IO) {
        val o = JSONObject(get("get_vod_info", "&vod_id=$id"))
        val i = o.optJSONObject("info") ?: JSONObject()
        MovieInfo(
            plot = i.str("plot") ?: i.str("description"),
            genre = i.str("genre"),
            year = (i.str("releasedate") ?: i.str("release_date"))?.take(4),
            durationSec = i.optInt("duration_secs", 0),
            backdrop = backdrop(i) ?: i.str("cover_big"),
            cast = i.str("cast"),
        )
    }

    suspend fun seriesInfo(s: Series): SeriesInfo = withContext(Dispatchers.IO) {
        val o = JSONObject(get("get_series_info", "&series_id=${s.id}"))
        val i = o.optJSONObject("info") ?: JSONObject()
        val seasons = java.util.TreeMap<Int, MutableList<Episode>>()

        fun parse(list: JSONArray, seasonKey: Int?) {
            for (e in list.objects()) {
                val season = e.optInt("season", seasonKey ?: 1)
                val info = e.optJSONObject("info") ?: JSONObject()
                val num = e.optInt("episode_num", 0)
                val ep = Episode(
                    id = e.optString("id"),
                    season = season,
                    num = num,
                    title = e.str("title") ?: "Épisode $num",
                    ext = e.str("container_extension") ?: "mp4",
                    durationSec = info.optInt("duration_secs", 0),
                    image = info.str("movie_image"),
                    plot = info.str("plot"),
                )
                seasons.getOrPut(season) { mutableListOf() }.add(ep)
            }
        }

        when (val eps = o.opt("episodes")) {
            is JSONObject -> {
                val keys = eps.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    eps.optJSONArray(k)?.let { parse(it, k.toIntOrNull()) }
                }
            }
            is JSONArray -> for (idx in 0 until eps.length()) eps.optJSONArray(idx)?.let { parse(it, null) }
        }
        val sorted = LinkedHashMap<Int, List<Episode>>()
        for ((k, v) in seasons) sorted[k] = v.sortedBy { it.num }
        SeriesInfo(plot = i.str("plot") ?: s.plot, backdrop = backdrop(i), seasons = sorted)
    }

    suspend fun shortEpg(id: Int, limit: Int = 10): List<Program> = withContext(Dispatchers.IO) {
        val o = JSONObject(get("get_short_epg", "&stream_id=$id&limit=$limit"))
        val out = ArrayList<Program>()
        val list = o.optJSONArray("epg_listings") ?: JSONArray()
        for (e in list.objects()) {
            val st = e.optString("start_timestamp").toLongOrNull()
            val en = e.optString("stop_timestamp").toLongOrNull()
            if (st != null && en != null && en > st) {
                out.add(Program(b64(e.optString("title")), st * 1000, en * 1000, b64(e.optString("description")).takeIf { it.isNotBlank() }))
            }
        }
        out.sortedBy { it.start }
    }

    private fun b64(s: String): String = try {
        String(Base64.decode(s, Base64.DEFAULT), Charsets.UTF_8).trim()
    } catch (e: Exception) {
        s
    }

    fun liveUrl(id: Int, hls: Boolean) = "$base/live/${acc.user}/${acc.pass}/$id.${if (hls) "m3u8" else "ts"}"
    fun movieUrl(id: Int, ext: String) = "$base/movie/${acc.user}/${acc.pass}/$id.$ext"
    fun episodeUrl(id: String, ext: String) = "$base/series/${acc.user}/${acc.pass}/$id.$ext"
}
